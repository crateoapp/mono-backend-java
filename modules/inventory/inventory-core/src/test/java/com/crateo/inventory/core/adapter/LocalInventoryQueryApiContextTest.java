package com.crateo.inventory.core.adapter;

import static com.crateo.inventory.core.InventoryTestFixtures.CLOCK;
import static com.crateo.inventory.core.constant.InventoryConstants.INVENTORY_MODE_PROPERTY;
import static com.crateo.platform.core.CoreConstants.MODE_LOCAL;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;

import com.crateo.inventory.api.InventoryQueryApi;
import com.crateo.inventory.core.repo.LocationRepo;
import com.crateo.inventory.core.service.impl.location.LocationServiceImpl;
import com.crateo.inventory.core.service.location.LocationService;
import com.crateo.inventory.core.service.product.ProductService;
import com.crateo.platform.core.idempotency.CommandIdempotency;
import jakarta.validation.ConstraintViolationException;
import org.junit.jupiter.api.Test;
import org.springframework.aop.support.AopUtils;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.boot.validation.autoconfigure.ValidationAutoConfiguration;

/**
 * Tests {@code LocalInventoryQueryApi} and {@code LocationServiceImpl.findActive} as Spring builds them: the adapter is
 * registered only in {@code local} mode, and both check their arguments through method validation.
 */
class LocalInventoryQueryApiContextTest {

    private static final String MODE_REMOTE = "remote";
    private static final String PROPERTY_FORMAT = "%s=%s";

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(ValidationAutoConfiguration.class))
            .withUserConfiguration(LocalInventoryQueryApi.class)
            .withBean(LocationService.class, () -> mock(LocationService.class))
            .withBean(ProductService.class, () -> mock(ProductService.class));

    /**
     * Verifies the adapter is the {@code InventoryQueryApi} when no mode is set, and is a CGLIB proxy, which
     * {@code @Validated} needs.
     */
    @Test
    void registeredByDefault() {
        runner.run(context -> assertThat(AopUtils.isCglibProxy(context.getBean(InventoryQueryApi.class))).isTrue());
    }

    /**
     * Verifies the adapter is registered in {@code local} mode.
     */
    @Test
    void registeredInLocalMode() {
        runner.withPropertyValues(String.format(PROPERTY_FORMAT, INVENTORY_MODE_PROPERTY, MODE_LOCAL))
                .run(context -> assertThat(context).hasSingleBean(InventoryQueryApi.class));
    }

    /**
     * Verifies the adapter stays out of the context in any other mode, where a remote client takes its place.
     */
    @Test
    void absentInOtherModes() {
        runner.withPropertyValues(String.format(PROPERTY_FORMAT, INVENTORY_MODE_PROPERTY, MODE_REMOTE))
                .run(context -> assertThat(context).doesNotHaveBean(InventoryQueryApi.class));
    }

    /**
     * Verifies {@code findActiveLocations} rejects a {@code null} query through method validation.
     */
    @Test
    @SuppressWarnings("DataFlowIssue")
    void findActiveLocationsRejectsNullQuery() {
        runner.run(context -> {
            InventoryQueryApi inventoryQueryApi = context.getBean(InventoryQueryApi.class);
            assertThatThrownBy(() -> inventoryQueryApi.findActiveLocations(null))
                    .isInstanceOf(ConstraintViolationException.class);
        });
    }

    /**
     * Verifies {@code findProducts} rejects a {@code null} query through method validation.
     */
    @Test
    @SuppressWarnings("DataFlowIssue")
    void findProductsRejectsNullQuery() {
        runner.run(context -> {
            InventoryQueryApi inventoryQueryApi = context.getBean(InventoryQueryApi.class);
            assertThatThrownBy(() -> inventoryQueryApi.findProducts(null))
                    .isInstanceOf(ConstraintViolationException.class);
        });
    }

    /**
     * Verifies {@code LocationServiceImpl.findActive} rejects a {@code null} query through method validation.
     */
    @Test
    @SuppressWarnings("DataFlowIssue")
    void serviceRejectsNullQuery() {
        new ApplicationContextRunner()
                .withConfiguration(AutoConfigurations.of(ValidationAutoConfiguration.class))
                .withBean(LocationServiceImpl.class,
                        () -> new LocationServiceImpl(CLOCK, mock(LocationRepo.class), mock(CommandIdempotency.class)))
                .run(context -> {
                    LocationService locationService = context.getBean(LocationService.class);
                    assertThatThrownBy(() -> locationService.findActive(null))
                            .isInstanceOf(ConstraintViolationException.class);
                });
    }
}
