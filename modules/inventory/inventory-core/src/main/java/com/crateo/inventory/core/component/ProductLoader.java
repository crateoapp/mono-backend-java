package com.crateo.inventory.core.component;

import static com.crateo.inventory.core.constant.product.ProductConstants.DETAIL_PRODUCT_CHANGED;
import static com.crateo.inventory.core.constant.product.ProductConstants.DETAIL_PRODUCT_NOT_FOUND;
import static com.crateo.platform.contracts.event.EventConstants.MIN_AGGREGATE_VERSION;

import com.crateo.inventory.core.entity.Product;
import com.crateo.inventory.core.repo.ProductRepo;
import com.crateo.platform.contracts.error.CommonErrorCode;
import com.crateo.platform.contracts.error.CrateoException;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;
import org.springframework.validation.annotation.Validated;

/**
 * Loads a product of the current tenant with its units, in one query, for the product and unit services, and builds
 * their not-found and changed-since errors. Runs in the caller's transaction.
 */
@Component
@Validated
public class ProductLoader {

    private final ProductRepo productRepo;

    /**
     * Creates the loader.
     *
     * @param productRepo the product store
     */
    public ProductLoader(ProductRepo productRepo) {
        this.productRepo = productRepo;
    }

    /**
     * Returns product {@code productId} of the current tenant with its units.
     *
     * @param productId the product
     * @return the product
     * @throws ConstraintViolationException when {@code productId} is null
     * @throws CrateoException              with {@code COMMON_NOT_FOUND} when there is no such product
     */
    public @NonNull Product get(@NotNull UUID productId) {
        return productRepo.findWithUnitsById(productId).orElseThrow(() -> new CrateoException(
                CommonErrorCode.NOT_FOUND, String.format(DETAIL_PRODUCT_NOT_FOUND, productId)));
    }

    /**
     * Returns product {@code productId} of the current tenant with its units, checking it is still at
     * {@code version}.
     *
     * @param productId the product
     * @param version   the version the caller read
     * @return the product
     * @throws ConstraintViolationException when {@code productId} is null or {@code version} is negative
     * @throws CrateoException              with {@code COMMON_NOT_FOUND} when there is no such product; with
     *                                      {@code COMMON_CONFLICT} when it is at another version
     */
    public @NonNull Product currentAt(@NotNull UUID productId, @Min(MIN_AGGREGATE_VERSION) long version) {
        Product product = get(productId);
        if (product.getVersion() != version) {
            throw changed(productId, version, null);
        }
        return product;
    }

    /**
     * Builds the {@code COMMON_CONFLICT} error for a product changed since {@code version}.
     *
     * @param productId the product
     * @param version   the version the caller read
     * @param cause     the optimistic-lock failure, or {@code null} when the version was compared directly
     * @return the error
     * @throws ConstraintViolationException when {@code productId} is null or {@code version} is negative
     */
    public @NonNull CrateoException changed(
            @NotNull UUID productId,
            @Min(MIN_AGGREGATE_VERSION) long version,
            @Nullable Throwable cause
    ) {
        return new CrateoException(CommonErrorCode.CONFLICT, String.format(DETAIL_PRODUCT_CHANGED, productId,
                version), cause);
    }
}
