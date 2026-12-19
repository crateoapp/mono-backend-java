package com.crateo.customer.core.adapter;

import static com.crateo.customer.core.CustomerTestFixtures.CLOCK;
import static com.crateo.customer.core.CustomerTestFixtures.VERSION;
import static com.crateo.customer.core.constant.CustomerConstants.CUSTOMER_MODE_PROPERTY;
import static com.crateo.platform.contracts.Constants.FIELD_NAME;
import static com.crateo.platform.core.CoreConstants.MODE_LOCAL;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;

import com.crateo.customer.api.CustomerApi;
import com.crateo.customer.api.dto.command.CreateBusinessCommand;
import com.crateo.customer.core.model.BusinessLogoEdit;
import com.crateo.customer.core.repo.BusinessRepo;
import com.crateo.customer.core.repo.SupplierRepo;
import com.crateo.customer.core.service.BusinessLogoService;
import com.crateo.customer.core.service.BusinessService;
import com.crateo.customer.core.service.SupplierService;
import com.crateo.customer.core.service.impl.BusinessLogoServiceImpl;
import com.crateo.customer.core.service.impl.BusinessServiceImpl;
import com.crateo.customer.core.service.impl.SupplierServiceImpl;
import com.crateo.platform.contracts.id.Ids;
import com.crateo.platform.core.idempotency.CommandIdempotency;
import com.crateo.platform.core.outbox.OutboxWriter;
import com.crateo.storage.api.StorageApi;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.Validator;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.aop.support.AopUtils;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.boot.validation.autoconfigure.ValidationAutoConfiguration;

/**
 * Tests {@code LocalCustomerApi}, {@code BusinessServiceImpl}, {@code BusinessLogoServiceImpl} and
 * {@code SupplierServiceImpl} as Spring builds
 * them: the adapter is registered only in {@code local} mode, every bean checks its arguments through method
 * validation, and the Jakarta constraints on
 * {@code CreateBusinessCommand.name} agree with its constructor checks.
 */
class LocalCustomerApiContextTest {

    private static final String MODE_REMOTE = "remote";
    private static final String PROPERTY_FORMAT = "%s=%s";
    private static final byte[] CONTENT = {1};
    private static final BusinessLogoEdit LOGO_EDIT = new BusinessLogoEdit(Ids.newId(), VERSION, Ids.newId());

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(ValidationAutoConfiguration.class))
            .withUserConfiguration(LocalCustomerApi.class)
            .withBean(BusinessService.class, () -> mock(BusinessService.class))
            .withBean(SupplierService.class, () -> mock(SupplierService.class));

    /**
     * Verifies the adapter is the {@code CustomerApi} when no mode is set, and is a CGLIB proxy, which
     * {@code @Validated} needs.
     */
    @Test
    void registeredByDefault() {
        runner.run(context -> assertThat(AopUtils.isCglibProxy(context.getBean(CustomerApi.class))).isTrue());
    }

    /**
     * Verifies the adapter is registered in {@code local} mode.
     */
    @Test
    void registeredInLocalMode() {
        runner.withPropertyValues(String.format(PROPERTY_FORMAT, CUSTOMER_MODE_PROPERTY, MODE_LOCAL))
                .run(context -> assertThat(context).hasSingleBean(CustomerApi.class));
    }

    /**
     * Verifies the adapter stays out of the context in any other mode, where a remote client takes its place.
     */
    @Test
    void absentInOtherModes() {
        runner.withPropertyValues(String.format(PROPERTY_FORMAT, CUSTOMER_MODE_PROPERTY, MODE_REMOTE))
                .run(context -> assertThat(context).doesNotHaveBean(CustomerApi.class));
    }

    /**
     * Verifies {@code createBusiness} rejects a {@code null} command through method validation.
     */
    @Test
    @SuppressWarnings("DataFlowIssue")
    void createBusinessRejectsNullCommand() {
        runner.run(context -> {
            CustomerApi customerApi = context.getBean(CustomerApi.class);
            assertThatThrownBy(() -> customerApi.createBusiness(null)).isInstanceOf(ConstraintViolationException.class);
        });
    }

    /**
     * Verifies {@code getBusiness} rejects a {@code null} query through method validation.
     */
    @Test
    @SuppressWarnings("DataFlowIssue")
    void getBusinessRejectsNullQuery() {
        runner.run(context -> {
            CustomerApi customerApi = context.getBean(CustomerApi.class);
            assertThatThrownBy(() -> customerApi.getBusiness(null)).isInstanceOf(ConstraintViolationException.class);
        });
    }

    /**
     * Verifies {@code BusinessServiceImpl.create} rejects a {@code null} command through method validation.
     */
    @Test
    @SuppressWarnings("DataFlowIssue")
    void serviceRejectsNullCommand() {
        serviceRunner().run(context -> {
            BusinessService businessService = context.getBean(BusinessService.class);
            assertThatThrownBy(() -> businessService.create(null)).isInstanceOf(ConstraintViolationException.class);
        });
    }

    /**
     * Verifies {@code BusinessServiceImpl.get} rejects a {@code null} query through method validation.
     */
    @Test
    @SuppressWarnings("DataFlowIssue")
    void serviceRejectsNullQuery() {
        serviceRunner().run(context -> {
            BusinessService businessService = context.getBean(BusinessService.class);
            assertThatThrownBy(() -> businessService.get(null)).isInstanceOf(ConstraintViolationException.class);
        });
    }

    /**
     * Builds a context holding only a validated {@code BusinessServiceImpl} over mocks.
     *
     * @return the runner
     */
    private static ApplicationContextRunner serviceRunner() {
        return new ApplicationContextRunner()
                .withConfiguration(AutoConfigurations.of(ValidationAutoConfiguration.class))
                .withBean(BusinessServiceImpl.class, () -> new BusinessServiceImpl(CLOCK, mock(BusinessRepo.class),
                        mock(CommandIdempotency.class), mock(OutboxWriter.class)));
    }

    /**
     * Verifies {@code BusinessServiceImpl.getSettings} rejects a {@code null} business through method validation.
     */
    @Test
    @SuppressWarnings("DataFlowIssue")
    void serviceRejectsNullSettingsBusiness() {
        serviceRunner().run(context -> {
            BusinessService businessService = context.getBean(BusinessService.class);
            assertThatThrownBy(() -> businessService.getSettings(null))
                    .isInstanceOf(ConstraintViolationException.class);
        });
    }

    /**
     * Verifies {@code BusinessServiceImpl.updateSettings} rejects a {@code null} change through method validation.
     */
    @Test
    @SuppressWarnings("DataFlowIssue")
    void serviceRejectsNullSettingsChange() {
        serviceRunner().run(context -> {
            BusinessService businessService = context.getBean(BusinessService.class);
            assertThatThrownBy(() -> businessService.updateSettings(null))
                    .isInstanceOf(ConstraintViolationException.class);
        });
    }

    /**
     * Verifies {@code BusinessServiceImpl.updateLogo} rejects a {@code null} edit through method validation.
     */
    @Test
    @SuppressWarnings("DataFlowIssue")
    void serviceRejectsNullLogoEdit() {
        serviceRunner().run(context -> {
            BusinessService businessService = context.getBean(BusinessService.class);
            assertThatThrownBy(() -> businessService.updateLogo(null, null))
                    .isInstanceOf(ConstraintViolationException.class);
        });
    }

    /**
     * Verifies {@code BusinessLogoServiceImpl.replaceLogo} rejects a {@code null} edit or content through method
     * validation.
     */
    @Test
    @SuppressWarnings("DataFlowIssue")
    void logoServiceRejectsNullReplaceArguments() {
        logoServiceRunner().run(context -> {
            BusinessLogoService businessLogoService = context.getBean(BusinessLogoService.class);
            assertThatThrownBy(() -> businessLogoService.replaceLogo(null, CONTENT))
                    .isInstanceOf(ConstraintViolationException.class);
            assertThatThrownBy(() -> businessLogoService.replaceLogo(LOGO_EDIT, null))
                    .isInstanceOf(ConstraintViolationException.class);
        });
    }

    /**
     * Verifies {@code BusinessLogoServiceImpl.removeLogo} and {@code logoUrl} reject {@code null} through method
     * validation.
     */
    @Test
    @SuppressWarnings("DataFlowIssue")
    void logoServiceRejectsNullRemoveAndUrlArguments() {
        logoServiceRunner().run(context -> {
            BusinessLogoService businessLogoService = context.getBean(BusinessLogoService.class);
            assertThatThrownBy(() -> businessLogoService.removeLogo(null))
                    .isInstanceOf(ConstraintViolationException.class);
            assertThatThrownBy(() -> businessLogoService.logoUrl(null))
                    .isInstanceOf(ConstraintViolationException.class);
        });
    }

    /**
     * Builds a context holding only a validated {@code BusinessLogoServiceImpl} over mocks.
     *
     * @return the runner
     */
    private static ApplicationContextRunner logoServiceRunner() {
        return new ApplicationContextRunner()
                .withConfiguration(AutoConfigurations.of(ValidationAutoConfiguration.class))
                .withBean(BusinessLogoServiceImpl.class, () -> new BusinessLogoServiceImpl(mock(StorageApi.class),
                        mock(BusinessService.class)));
    }

    /**
     * Verifies {@code findSuppliers} rejects a {@code null} query through method validation.
     */
    @Test
    @SuppressWarnings("DataFlowIssue")
    void findSuppliersRejectsNullQuery() {
        runner.run(context -> {
            CustomerApi customerApi = context.getBean(CustomerApi.class);
            assertThatThrownBy(() -> customerApi.findSuppliers(null)).isInstanceOf(ConstraintViolationException.class);
        });
    }

    /**
     * Verifies every {@code SupplierServiceImpl} method rejects a {@code null} argument through method validation.
     */
    @Test
    @SuppressWarnings("DataFlowIssue")
    void supplierServiceRejectsNullArguments() {
        supplierServiceRunner().run(context -> {
            SupplierService supplierService = context.getBean(SupplierService.class);
            assertThatThrownBy(() -> supplierService.create(null)).isInstanceOf(ConstraintViolationException.class);
            assertThatThrownBy(() -> supplierService.get(null)).isInstanceOf(ConstraintViolationException.class);
            assertThatThrownBy(() -> supplierService.list(null)).isInstanceOf(ConstraintViolationException.class);
            assertThatThrownBy(() -> supplierService.update(null)).isInstanceOf(ConstraintViolationException.class);
            assertThatThrownBy(() -> supplierService.changeStatus(null))
                    .isInstanceOf(ConstraintViolationException.class);
            assertThatThrownBy(() -> supplierService.find(null)).isInstanceOf(ConstraintViolationException.class);
        });
    }

    /**
     * Builds a context holding only a validated {@code SupplierServiceImpl} over a mock.
     *
     * @return the runner
     */
    private static ApplicationContextRunner supplierServiceRunner() {
        return new ApplicationContextRunner()
                .withConfiguration(AutoConfigurations.of(ValidationAutoConfiguration.class))
                .withBean(SupplierServiceImpl.class, () -> new SupplierServiceImpl(CLOCK, mock(SupplierRepo.class)));
    }

    /**
     * Verifies the Jakarta constraints accept the names the constructor accepts.
     *
     * @param name a valid name
     */
    @ParameterizedTest
    @ValueSource(strings = {"Okafor Distribution", "  Bisi & Sons  ", "A B", "Acme  Big   Ltd"})
    void nameConstraintsAcceptTwoWords(String name) {
        runner.run(context -> assertThat(context.getBean(Validator.class)
                .validateValue(CreateBusinessCommand.class, FIELD_NAME, name)).isEmpty());
    }

    /**
     * Verifies the Jakarta constraints refuse the names the constructor refuses, so a request validated with them
     * fails with a {@code 400} before a command is built.
     *
     * @param name an invalid name
     */
    @ParameterizedTest
    @ValueSource(strings = {"Okafor", "  Okafor  ", "Acme\tLtd", "Acme\nLtd", " "})
    void nameConstraintsRefuseFewerThanTwoWords(String name) {
        runner.run(context -> assertThat(context.getBean(Validator.class)
                .validateValue(CreateBusinessCommand.class, FIELD_NAME, name)).isNotEmpty());
    }
}
