package com.crateo.inventory.core.component;

import static com.crateo.inventory.core.InventoryTestFixtures.VERSION;
import static com.crateo.inventory.core.InventoryTestFixtures.product;
import static com.crateo.inventory.core.constant.product.ProductConstants.DETAIL_PRODUCT_CHANGED;
import static com.crateo.inventory.core.constant.product.ProductConstants.DETAIL_PRODUCT_NOT_FOUND;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.crateo.inventory.core.entity.Product;
import com.crateo.inventory.core.repo.ProductRepo;
import com.crateo.platform.contracts.error.CommonErrorCode;
import com.crateo.platform.contracts.error.CrateoException;
import com.crateo.platform.contracts.id.Ids;
import jakarta.validation.ConstraintViolationException;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.boot.validation.autoconfigure.ValidationAutoConfiguration;
import org.springframework.dao.OptimisticLockingFailureException;

/**
 * Tests {@code ProductLoader}: it returns the product with its units, refuses a missing one with {@code NOT_FOUND}
 * and one at another version with {@code CONFLICT}, and checks its arguments through method validation.
 */
class ProductLoaderTest {

    private static final long NEGATIVE_VERSION = -1L;
    private static final long OTHER_VERSION = VERSION + 1;
    private static final String LOCK_FAILURE = "stale";

    private final ProductRepo productRepo = mock(ProductRepo.class);
    private final ProductLoader productLoader = new ProductLoader(productRepo);
    private final Product product = product(Ids.newId());
    private final UUID productId = product.getId();

    /**
     * Verifies {@code get} and {@code currentAt} at the product's version return the product the repo loads.
     */
    @Test
    void returnsTheProduct() {
        when(productRepo.findWithUnitsById(productId)).thenReturn(Optional.of(product));

        assertThat(productLoader.get(productId)).isSameAs(product);
        assertThat(productLoader.currentAt(productId, VERSION)).isSameAs(product);
    }

    /**
     * Verifies a product the business does not have is {@code NOT_FOUND}.
     */
    @Test
    void missingProductIsNotFound() {
        when(productRepo.findWithUnitsById(productId)).thenReturn(Optional.empty());

        Throwable thrown = catchThrowable(() -> productLoader.currentAt(productId, VERSION));

        assertFailure(thrown, CommonErrorCode.NOT_FOUND, String.format(DETAIL_PRODUCT_NOT_FOUND, productId));
    }

    /**
     * Verifies a product at another version than the one read is {@code CONFLICT}, without a cause.
     */
    @Test
    void otherVersionIsAConflict() {
        when(productRepo.findWithUnitsById(productId)).thenReturn(Optional.of(product));

        Throwable thrown = catchThrowable(() -> productLoader.currentAt(productId, OTHER_VERSION));

        assertFailure(thrown, CommonErrorCode.CONFLICT, String.format(DETAIL_PRODUCT_CHANGED, productId,
                OTHER_VERSION));
        assertThat(thrown).hasNoCause();
    }

    /**
     * Verifies {@code changed} builds the {@code CONFLICT} keeping the optimistic-lock failure as its cause.
     */
    @Test
    void changedKeepsTheCause() {
        OptimisticLockingFailureException cause = new OptimisticLockingFailureException(LOCK_FAILURE);

        CrateoException error = productLoader.changed(productId, VERSION, cause);

        assertFailure(error, CommonErrorCode.CONFLICT, String.format(DETAIL_PRODUCT_CHANGED, productId, VERSION));
        assertThat(error).hasCause(cause);
    }

    /**
     * Verifies the bean rejects a {@code null} product or a negative version through method validation.
     */
    @Test
    @SuppressWarnings("DataFlowIssue")
    void rejectsInvalidArgumentsThroughTheProxy() {
        new ApplicationContextRunner()
                .withConfiguration(AutoConfigurations.of(ValidationAutoConfiguration.class))
                .withBean(ProductRepo.class, () -> productRepo)
                .withUserConfiguration(ProductLoader.class)
                .run(context -> {
                    ProductLoader proxied = context.getBean(ProductLoader.class);
                    assertThatThrownBy(() -> proxied.get(null)).isInstanceOf(ConstraintViolationException.class);
                    assertThatThrownBy(() -> proxied.currentAt(productId, NEGATIVE_VERSION))
                            .isInstanceOf(ConstraintViolationException.class);
                    assertThatThrownBy(() -> proxied.changed(null, VERSION, null))
                            .isInstanceOf(ConstraintViolationException.class);
                });
    }

    /**
     * Asserts {@code thrown} is a {@code CrateoException} with {@code code} and {@code detail}.
     *
     * @param thrown what the call threw
     * @param code   the expected error code
     * @param detail the expected detail
     */
    private static void assertFailure(Throwable thrown, CommonErrorCode code, String detail) {
        assertThat(thrown).isInstanceOf(CrateoException.class).hasMessage(detail);
        assertThat(((CrateoException) thrown).errorCode()).isEqualTo(code);
    }
}
