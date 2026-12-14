package com.crateo.inventory.core.repo.specs;

import static com.crateo.inventory.core.InventoryTestFixtures.BARCODE;
import static com.crateo.inventory.core.InventoryTestFixtures.SKU;
import static com.crateo.inventory.core.constant.product.ProductConstants.ATTRIBUTE_BARCODE;
import static com.crateo.inventory.core.constant.product.ProductConstants.ATTRIBUTE_CATEGORY_ID;
import static com.crateo.inventory.core.constant.product.ProductConstants.ATTRIBUTE_SKU;
import static com.crateo.platform.core.persistence.PersistenceConstants.ACTIVE_ATTRIBUTE;
import static com.crateo.platform.core.persistence.PersistenceConstants.HIGHEST_ID;
import static com.crateo.platform.core.persistence.PersistenceConstants.LOWEST_ID;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.crateo.inventory.core.entity.Product;
import com.crateo.inventory.core.model.product.ProductListQuery;
import com.crateo.platform.contracts.error.CommonErrorCode;
import com.crateo.platform.contracts.error.CrateoException;
import com.crateo.platform.contracts.id.Ids;
import com.crateo.platform.contracts.page.CursorPageRequest;
import com.crateo.platform.contracts.page.SortDirection;
import com.crateo.platform.core.persistence.IdRange;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Path;
import jakarta.persistence.criteria.Root;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/**
 * Tests {@code ProductSpecs}: a condition for each filter given, none for a {@code null} filter, and the guard on the
 * query.
 */
@SuppressWarnings("unchecked")
class ProductSpecsTest {

    private static final int PAGE_SIZE = 20;
    private static final IdRange EVERY_ID = new IdRange(LOWEST_ID, HIGHEST_ID);

    private final Root<Product> root = mock(Root.class);
    private final CriteriaQuery<?> criteria = mock(CriteriaQuery.class);
    private final CriteriaBuilder builder = mock(CriteriaBuilder.class);
    private final Path<Object> path = mock(Path.class);

    /**
     * Verifies every filter given adds its equality condition next to the ID range.
     */
    @Test
    void everyFilterAddsCondition() {
        UUID categoryId = Ids.newId();
        when(root.get(anyString())).thenReturn(path);

        ProductSpecs.page(EVERY_ID, query(Boolean.TRUE, categoryId, SKU, BARCODE)).toPredicate(root, criteria, builder);

        verify(root).get(ACTIVE_ATTRIBUTE);
        verify(root).get(ATTRIBUTE_CATEGORY_ID);
        verify(root).get(ATTRIBUTE_SKU);
        verify(root).get(ATTRIBUTE_BARCODE);
        verify(builder).equal(path, Boolean.TRUE);
        verify(builder).equal(path, categoryId);
        verify(builder).equal(path, SKU);
        verify(builder).equal(path, BARCODE);
    }

    /**
     * Verifies {@code null} filters add no condition, leaving only the ID range.
     */
    @Test
    void nullFiltersAddNoCondition() {
        when(root.get(anyString())).thenReturn(path);

        ProductSpecs.page(EVERY_ID, query(null, null, null, null)).toPredicate(root, criteria, builder);

        verify(builder, never()).equal(any(), any(Object.class));
    }

    /**
     * Verifies a {@code null} query is rejected with {@code COMMON_VALIDATION_FAILED}.
     */
    @Test
    void rejectsNullQuery() {
        assertThatThrownBy(() -> ProductSpecs.page(EVERY_ID, null))
                .isInstanceOfSatisfying(CrateoException.class,
                        e -> assertThat(e.errorCode()).isEqualTo(CommonErrorCode.VALIDATION_FAILED));
    }

    /**
     * Builds a first-page query with the given filters.
     *
     * @param active     the status filter
     * @param categoryId the category filter
     * @param sku        the SKU filter
     * @param barcode    the barcode filter
     * @return the query
     */
    private static ProductListQuery query(Boolean active, UUID categoryId, String sku, String barcode) {
        return new ProductListQuery(active, categoryId, sku, barcode,
                new CursorPageRequest(null, PAGE_SIZE, SortDirection.ASC));
    }
}
