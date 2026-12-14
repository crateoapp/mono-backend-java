package com.crateo.inventory.core.adapter;

import static com.crateo.inventory.core.InventoryTestFixtures.CLOCK;
import static com.crateo.inventory.core.constant.InventoryConstants.INVENTORY_MODE_PROPERTY;
import static com.crateo.platform.core.CoreConstants.MODE_LOCAL;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;

import com.crateo.inventory.api.InventoryCommandApi;
import com.crateo.inventory.core.repo.LocationRepo;
import com.crateo.inventory.core.service.impl.location.LocationServiceImpl;
import com.crateo.inventory.core.service.location.LocationService;
import com.crateo.platform.core.idempotency.CommandIdempotency;
import jakarta.validation.ConstraintViolationException;
import org.junit.jupiter.api.Test;
import org.springframework.aop.support.AopUtils;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.boot.validation.autoconfigure.ValidationAutoConfiguration;

/**
 * Tests {@code LocalInventoryCommandApi} and {@code LocationServiceImpl} as Spring builds them: the adapter is
 * registered only in {@code local} mode, and both beans check their arguments through method validation.
 */
class LocalInventoryCommandApiContextTest {

    private static final String MODE_REMOTE = "remote";
    private static final String PROPERTY_FORMAT = "%s=%s";

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(ValidationAutoConfiguration.class))
            .withUserConfiguration(LocalInventoryCommandApi.class)
            .withBean(LocationService.class, () -> mock(LocationService.class));

    /**
     * Verifies the adapter is the {@code InventoryCommandApi} when no mode is set, and is a CGLIB proxy, which
     * {@code @Validated} needs.
     */
    @Test
    void registeredByDefault() {
        runner.run(context -> assertThat(AopUtils.isCglibProxy(context.getBean(InventoryCommandApi.class))).isTrue());
    }

    /**
     * Verifies the adapter is registered in {@code local} mode.
     */
    @Test
    void registeredInLocalMode() {
        runner.withPropertyValues(String.format(PROPERTY_FORMAT, INVENTORY_MODE_PROPERTY, MODE_LOCAL))
                .run(context -> assertThat(context).hasSingleBean(InventoryCommandApi.class));
    }

    /**
     * Verifies the adapter stays out of the context in any other mode, where a remote client takes its place.
     */
    @Test
    void absentInOtherModes() {
        runner.withPropertyValues(String.format(PROPERTY_FORMAT, INVENTORY_MODE_PROPERTY, MODE_REMOTE))
                .run(context -> assertThat(context).doesNotHaveBean(InventoryCommandApi.class));
    }

    /**
     * Verifies {@code createDefaultLocation} rejects a {@code null} command through method validation.
     */
    @Test
    @SuppressWarnings("DataFlowIssue")
    void createDefaultLocationRejectsNullCommand() {
        runner.run(context -> {
            InventoryCommandApi inventoryCommandApi = context.getBean(InventoryCommandApi.class);
            assertThatThrownBy(() -> inventoryCommandApi.createDefaultLocation(null))
                    .isInstanceOf(ConstraintViolationException.class);
        });
    }

    /**
     * Verifies {@code LocationServiceImpl.createDefault} rejects a {@code null} command through method validation.
     */
    @Test
    @SuppressWarnings("DataFlowIssue")
    void serviceRejectsNullCommand() {
        serviceRunner().run(context -> {
            LocationService locationService = context.getBean(LocationService.class);
            assertThatThrownBy(() -> locationService.createDefault(null))
                    .isInstanceOf(ConstraintViolationException.class);
        });
    }

    /**
     * Verifies {@code LocationServiceImpl}'s {@code create}, {@code list}, {@code update} and {@code changeStatus}
     * reject a {@code null} argument through method validation.
     */
    @Test
    @SuppressWarnings("DataFlowIssue")
    void serviceRejectsNullLocationArguments() {
        serviceRunner().run(context -> {
            LocationService locationService = context.getBean(LocationService.class);
            assertThatThrownBy(() -> locationService.create(null)).isInstanceOf(ConstraintViolationException.class);
            assertThatThrownBy(() -> locationService.list(null)).isInstanceOf(ConstraintViolationException.class);
            assertThatThrownBy(() -> locationService.update(null)).isInstanceOf(ConstraintViolationException.class);
            assertThatThrownBy(() -> locationService.changeStatus(null))
                    .isInstanceOf(ConstraintViolationException.class);
        });
    }

    /**
     * Builds a runner with method validation and a {@code LocationServiceImpl} over mocks.
     *
     * @return the runner
     */
    private static ApplicationContextRunner serviceRunner() {
        return new ApplicationContextRunner()
                .withConfiguration(AutoConfigurations.of(ValidationAutoConfiguration.class))
                .withBean(LocationServiceImpl.class,
                        () -> new LocationServiceImpl(CLOCK, mock(LocationRepo.class), mock(CommandIdempotency.class)));
    }
}
