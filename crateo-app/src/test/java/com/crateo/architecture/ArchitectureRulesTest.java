package com.crateo.architecture;

import static com.tngtech.archunit.core.domain.JavaCall.Predicates.target;
import static com.tngtech.archunit.core.domain.JavaClass.Predicates.assignableTo;
import static com.tngtech.archunit.core.domain.properties.HasName.Predicates.name;
import static com.tngtech.archunit.core.domain.properties.HasOwner.Predicates.With.owner;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noMethods;
import static java.util.function.Predicate.not;

import com.crateo.persistence.ModuleWiring;
import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import java.util.List;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.FieldSource;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.security.web.SecurityFilterChain;

/**
 * Architecture rules from AGENTS.md, checked against every production class under {@code com.crateo} (test classes
 * are excluded): module cores stay private to their module, module APIs stay framework-free, module code uses only
 * its own {@code @<Module>Transactional}, events leave only through the outbox, and only {@code platform-security}
 * builds a security filter chain.
 */
class ArchitectureRulesTest {

    private static final String ROOT_PACKAGE = "com.crateo";
    private static final String ALL_CRATEO = "com.crateo..";
    private static final String PLATFORM = "com.crateo.platform..";
    private static final String MODULE_CORES = "com.crateo.*.core..";
    private static final String ALL_MODULE_FORMAT = "com.crateo.%s..";
    private static final String MODULE_CORE_FORMAT = "com.crateo.%s.core..";
    private static final String MODULE_API_FORMAT = "com.crateo.%s.api..";
    private static final String PLATFORM_CONTRACTS = "com.crateo.platform.contracts..";
    private static final String PLATFORM_SECURITY = "com.crateo.platform.security..";
    private static final String JDK = "java..";
    private static final String JAKARTA_VALIDATION = "jakarta.validation..";
    private static final String JSPECIFY = "org.jspecify..";
    private static final String SPRING_TRANSACTIONAL = "org.springframework.transaction.annotation.Transactional";
    private static final String JAKARTA_TRANSACTIONAL = "jakarta.transaction.Transactional";
    private static final String SEND = "send";
    private static final List<ModuleWiring> MODULES = ModuleWiring.ALL;

    private static JavaClasses productionClasses;

    /**
     * Imports every production class under {@code com.crateo} once, from the reactor's class folders or the module
     * jars, whichever is on the test classpath.
     */
    @BeforeAll
    static void importClasses() {
        productionClasses = new ClassFileImporter()
                .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
                .importPackages(ROOT_PACKAGE);
    }

    /**
     * Rule 1: a module's code never reaches into another module's {@code core}; cross-module calls go through the
     * other module's {@code api} only.
     *
     * @param module the module whose code is checked
     */
    @ParameterizedTest
    @FieldSource("MODULES")
    void moduleDoesNotDependOnOtherModuleCores(ModuleWiring module) {
        noClasses().that().resideInAPackage(modulePackages(module))
                .should().dependOnClassesThat().resideInAnyPackage(otherModuleCores(module))
                .check(productionClasses);
    }

    /**
     * A module's {@code api} is a framework-free contract: it depends only on the JDK, {@code platform-contracts},
     * validation and nullness annotations, and itself, never on Spring, JPA or another module. Allowed to be empty
     * until the module publishes its first port.
     *
     * @param module the module whose {@code api} is checked
     */
    @ParameterizedTest
    @FieldSource("MODULES")
    void moduleApiDependsOnlyOnContracts(ModuleWiring module) {
        String api = String.format(MODULE_API_FORMAT, module.module());
        classes().that().resideInAPackage(api)
                .should().onlyDependOnClassesThat()
                .resideInAnyPackage(api, PLATFORM_CONTRACTS, JDK, JAKARTA_VALIDATION, JSPECIFY)
                .allowEmptyShould(true)
                .check(productionClasses);
    }

    /**
     * The platform is shared by every module, so it must never depend on any module's code.
     */
    @Test
    void platformDoesNotDependOnModules() {
        noClasses().that().resideInAPackage(PLATFORM)
                .should().dependOnClassesThat().resideInAnyPackage(allModulePackages())
                .check(productionClasses);
    }

    /**
     * Module classes never carry a plain {@code @Transactional} (Spring's or Jakarta's): with one transaction manager
     * per module and none primary, it would fail at runtime. The {@code @<Module>Transactional} annotations
     * themselves are exempt, since they are built on it.
     */
    @Test
    void moduleClassesDoNotUsePlainTransactional() {
        noClasses().that().resideInAPackage(MODULE_CORES).and().resideOutsideOfPackage(PLATFORM)
                .and().areNotAnnotations()
                .should().beAnnotatedWith(SPRING_TRANSACTIONAL)
                .orShould().beAnnotatedWith(JAKARTA_TRANSACTIONAL)
                .check(productionClasses);
    }

    /**
     * Module methods never carry a plain {@code @Transactional} (Spring's or Jakarta's); they use
     * {@code @<Module>Transactional}, which names the module's own transaction manager.
     */
    @Test
    void moduleMethodsDoNotUsePlainTransactional() {
        noMethods().that().areDeclaredInClassesThat().resideInAPackage(MODULE_CORES)
                .and().areDeclaredInClassesThat().resideOutsideOfPackage(PLATFORM)
                .should().beAnnotatedWith(SPRING_TRANSACTIONAL)
                .orShould().beAnnotatedWith(JAKARTA_TRANSACTIONAL)
                .allowEmptyShould(true)
                .check(productionClasses);
    }

    /**
     * Rule 6: domain events leave only through the outbox (written in the business transaction, published by
     * Debezium). No Crateo code calls {@code KafkaTemplate.send} directly.
     */
    @Test
    void noCodePublishesToKafkaDirectly() {
        noClasses().that().resideInAPackage(ALL_CRATEO)
                .should().callMethodWhere(target(name(SEND)).and(target(owner(assignableTo(KafkaTemplate.class)))))
                .check(productionClasses);
    }

    /**
     * Rule 10: one security configuration. Only {@code platform-security} builds a {@code SecurityFilterChain}; a
     * module that declared its own could open or close routes behind everyone's back.
     */
    @Test
    void onlyPlatformSecurityBuildsFilterChain() {
        noMethods().that().haveRawReturnType(SecurityFilterChain.class)
                .should().beDeclaredInClassesThat().resideOutsideOfPackage(PLATFORM_SECURITY)
                .check(productionClasses);
    }

    /**
     * Returns the package pattern covering all of {@code module}'s code, {@code api} and {@code core}.
     *
     * @param module the module
     * @return the pattern, e.g. {@code com.crateo.inventory..}
     */
    private static String modulePackages(ModuleWiring module) {
        return String.format(ALL_MODULE_FORMAT, module.module());
    }

    /**
     * Returns the {@code core} package patterns of every module except {@code module}.
     *
     * @param module the module to leave out
     * @return the other modules' {@code core} patterns
     */
    private static String[] otherModuleCores(ModuleWiring module) {
        return MODULES.stream()
                .filter(not(module::equals))
                .map(other -> String.format(MODULE_CORE_FORMAT, other.module()))
                .toArray(String[]::new);
    }

    /**
     * Returns the package patterns covering every module's code.
     *
     * @return one pattern per module, e.g. {@code com.crateo.inventory..}
     */
    private static String[] allModulePackages() {
        return MODULES.stream().map(ArchitectureRulesTest::modulePackages).toArray(String[]::new);
    }

}
