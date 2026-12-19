package com.crateo.order.core.repo.specs;

import static com.crateo.order.core.constant.PurchaseOrderConstants.ATTRIBUTE_CREATED_AT;
import static com.crateo.order.core.constant.PurchaseOrderConstants.ATTRIBUTE_STATUS;
import static com.crateo.order.core.constant.PurchaseOrderConstants.ATTRIBUTE_SUPPLIER_ID;
import static com.crateo.order.core.constant.PurchaseOrderConstants.FIELD_QUERY;

import com.crateo.order.core.entity.PurchaseOrder;
import com.crateo.order.core.model.PurchaseOrderListQuery;
import com.crateo.platform.contracts.Guards;
import com.crateo.platform.core.persistence.IdRange;
import com.crateo.platform.core.persistence.Specs;
import jakarta.validation.constraints.NotNull;
import java.util.Objects;
import org.springframework.data.jpa.domain.Specification;

/**
 * Builds the {@code Specification} of a purchase order list page from {@code Specs}, with a condition only for each
 * filter given. Hibernate adds the current tenant to the query.
 */
public final class PurchaseOrderSpecs {

    /**
     * Not instantiable.
     */
    private PurchaseOrderSpecs() {
    }

    /**
     * Matches the orders with IDs strictly between {@code range}'s bounds that pass every non-null filter of
     * {@code query}; a {@code null} filter adds no condition.
     *
     * @param range the page's ID bounds, from {@code IdCursors.bounds}
     * @param query the filters
     * @return the page's specification
     * @throws com.crateo.platform.contracts.error.CrateoException with {@code COMMON_VALIDATION_FAILED} when
     *                                                             {@code range} or {@code query} is null
     */
    public static Specification<PurchaseOrder> page(@NotNull IdRange range, @NotNull PurchaseOrderListQuery query) {
        Guards.requireNonNull(query, FIELD_QUERY);
        String status = Objects.isNull(query.status()) ? null : query.status().name();
        return Specs.<PurchaseOrder>idWithin(range)
                .and(Specs.equalTo(ATTRIBUTE_STATUS, status))
                .and(Specs.equalTo(ATTRIBUTE_SUPPLIER_ID, query.supplierId()))
                .and(Specs.atLeast(ATTRIBUTE_CREATED_AT, query.createdFrom()))
                .and(Specs.before(ATTRIBUTE_CREATED_AT, query.createdBefore()));
    }
}
