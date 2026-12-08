package com.crateo.architecture;

import static org.assertj.core.api.Assertions.assertThat;

import com.crateo.platform.contracts.security.Permission;
import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.prepost.PreAuthorize;

/**
 * Checks that every permission named in a {@code @PreAuthorize} call to the {@code authz} bean, such as
 * {@code @authz.can('STOCK_ADJUST', #cmd.locationId())}, is a real {@code Permission}. Spring only resolves the name
 * when the method is called, so without this check a misspelt name ships and fails its first request in production.
 */
class PermissionExpressionTest {

    private static final String ROOT_PACKAGE = "com.crateo";
    /** The quoted first argument of any {@code @authz} call. */
    private static final Pattern AUTHZ_PERMISSION = Pattern.compile("@authz\\.\\w+\\(\\s*'([^']*)'");
    private static final int PERMISSION_GROUP = 1;
    private static final String VALID_EXPRESSION = "@authz.can('STOCK_ADJUST', #cmd.locationId())";
    private static final String MISSPELT_EXPRESSION =
            "@authz.can('PRODUCT_VIEW') and @authz.locations('STOCK_ADJUSTT')";
    private static final String MISSPELT_PERMISSION = "STOCK_ADJUSTT";
    private static final Set<String> PERMISSIONS =
            Arrays.stream(Permission.values()).map(Permission::name).collect(Collectors.toUnmodifiableSet());

    private static JavaClasses productionClasses;

    /**
     * Imports every production class under {@code com.crateo} once.
     */
    @BeforeAll
    static void importClasses() {
        productionClasses = new ClassFileImporter()
                .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
                .importPackages(ROOT_PACKAGE);
    }

    /**
     * Verifies every {@code @PreAuthorize} on a production class or method names only real permissions.
     */
    @Test
    void everyPermissionInPreAuthorizeExists() {
        List<String> unknown = preAuthorizeExpressions().flatMap(PermissionExpressionTest::unknownPermissions)
                .toList();

        assertThat(unknown).isEmpty();
    }

    /**
     * Verifies the check finds a misspelt permission in any {@code @authz} call, and passes a valid one, so it can't
     * pass by matching nothing.
     */
    @Test
    void checkFindsMisspeltPermission() {
        assertThat(unknownPermissions(MISSPELT_EXPRESSION)).containsExactly(MISSPELT_PERMISSION);
        assertThat(unknownPermissions(VALID_EXPRESSION)).isEmpty();
    }

    /**
     * Returns the value of every {@code @PreAuthorize} on a production class or method.
     *
     * @return the expressions
     */
    private static Stream<String> preAuthorizeExpressions() {
        return productionClasses.stream()
                .flatMap(javaClass -> Stream.concat(
                        Stream.of(javaClass.tryGetAnnotationOfType(PreAuthorize.class)),
                        javaClass.getMethods().stream()
                                .map(method -> method.tryGetAnnotationOfType(PreAuthorize.class))))
                .flatMap(Optional::stream)
                .map(PreAuthorize::value);
    }

    /**
     * Returns the permission names in {@code expression}'s {@code @authz} calls that are not a {@code Permission}.
     *
     * @param expression the {@code @PreAuthorize} expression
     * @return the unknown names
     */
    private static Stream<String> unknownPermissions(String expression) {
        Matcher matcher = AUTHZ_PERMISSION.matcher(expression);
        return matcher.results().map(result -> result.group(PERMISSION_GROUP))
                .filter(name -> !PERMISSIONS.contains(name));
    }
}
