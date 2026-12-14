package com.crateo.inventory.core.repo.specs;

import static com.crateo.inventory.core.constant.product.ProductConstants.ATTRIBUTE_BARCODE;
import static com.crateo.inventory.core.constant.product.ProductConstants.ATTRIBUTE_CATEGORY_ID;
import static com.crateo.inventory.core.constant.product.ProductConstants.ATTRIBUTE_SKU;
import static com.crateo.inventory.core.constant.product.ProductConstants.FIELD_QUERY;
import static com.crateo.platform.core.persistence.PersistenceConstants.ACTIVE_ATTRIBUTE;

import com.crateo.inventory.core.entity.Product;
import com.crateo.inventory.core.model.product.ProductListQuery;
import com.crateo.platform.contracts.Guards;
import com.crateo.platform.core.persistence.IdRange;
import com.crateo.platform.core.persistence.Specs;
import jakarta.validation.constraints.NotNull;
import org.springframework.data.jpa.domain.Specification;

/**
 * Builds the {@code Specification} of a product list page from {@code Specs}, with a condition only for each filter
 * given. Hibernate adds the current tenant to the query.
 */
public final class ProductSpecs {

    /**
     * Not instantiable.
     */
    private ProductSpecs() {
    }

    /**
     * Matches the products with IDs strictly between {@code range}'s bounds that pass every non-null filter of
     * {@code query}; a {@code null} filter adds no condition.
     *
     * @param range the page's ID bounds, from {@code IdCursors.bounds}
     * @param query the normalized filters
     * @return the page's specification
     * @throws com.crateo.platform.contracts.error.CrateoException with {@code COMMON_VALIDATION_FAILED} when
     *                                                             {@code range} or {@code query} is null
     */
    public static Specification<Product> page(@NotNull IdRange range, @NotNull ProductListQuery query) {
        Guards.requireNonNull(query, FIELD_QUERY);
        return Specs.<Product>idWithin(range)
                .and(Specs.equalTo(ACTIVE_ATTRIBUTE, query.active()))
                .and(Specs.equalTo(ATTRIBUTE_CATEGORY_ID, query.categoryId()))
                .and(Specs.equalTo(ATTRIBUTE_SKU, query.sku()))
                .and(Specs.equalTo(ATTRIBUTE_BARCODE, query.barcode()));
    }
}
