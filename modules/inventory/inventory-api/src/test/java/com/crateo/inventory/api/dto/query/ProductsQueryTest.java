package com.crateo.inventory.api.dto.query;

import static com.crateo.inventory.api.InventoryApiConstants.FIELD_PRODUCT_IDS;
import static com.crateo.inventory.api.InventoryApiConstants.MAX_PRODUCT_IDS;
import static com.crateo.inventory.api.InventoryApiConstants.MIN_PRODUCT_IDS;
import static com.crateo.platform.contracts.Constants.FIELD_BUSINESS_ID;
import static com.crateo.platform.contracts.Constants.MSG_BETWEEN;
import static com.crateo.platform.contracts.Constants.MSG_REQUIRED;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.catchThrowable;

import com.crateo.platform.contracts.error.CommonErrorCode;
import com.crateo.platform.contracts.error.CrateoException;
import com.crateo.platform.contracts.id.Ids;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@code ProductsQuery}: required components, the size bounds and the defensive copy.
 */
class ProductsQueryTest {

    private static final UUID BUSINESS_ID = Ids.newId();

    /**
     * Verifies the query keeps its business ID and an equal, unmodifiable copy of the IDs.
     */
    @Test
    void keepsComponents() {
        Set<UUID> productIds = new HashSet<>(Set.of(Ids.newId(), Ids.newId()));

        ProductsQuery query = new ProductsQuery(BUSINESS_ID, productIds);
        productIds.clear();

        assertThat(query.businessId()).isEqualTo(BUSINESS_ID);
        assertThat(query.productIds()).hasSize(2);
        assertThatThrownBy(() -> query.productIds().clear()).isInstanceOf(UnsupportedOperationException.class);
    }

    /**
     * Verifies exactly {@code MAX_PRODUCT_IDS} IDs are accepted, and one more is rejected with {@code MSG_BETWEEN}.
     */
    @Test
    void limitsTheSize() {
        assertThat(new ProductsQuery(BUSINESS_ID, ids(MAX_PRODUCT_IDS)).productIds()).hasSize(MAX_PRODUCT_IDS);

        assertFails(() -> new ProductsQuery(BUSINESS_ID, ids(MAX_PRODUCT_IDS + 1)),
                String.format(MSG_BETWEEN, FIELD_PRODUCT_IDS, MIN_PRODUCT_IDS, MAX_PRODUCT_IDS,
                        MAX_PRODUCT_IDS + 1));
        assertFails(() -> new ProductsQuery(BUSINESS_ID, Set.of()),
                String.format(MSG_BETWEEN, FIELD_PRODUCT_IDS, MIN_PRODUCT_IDS, MAX_PRODUCT_IDS, 0));
    }

    /**
     * Verifies a {@code null} business or set is rejected with {@code MSG_REQUIRED} naming it.
     */
    @Test
    @SuppressWarnings("DataFlowIssue")
    void rejectsNullComponents() {
        assertFails(() -> new ProductsQuery(null, Set.of(Ids.newId())), String.format(MSG_REQUIRED, FIELD_BUSINESS_ID));
        assertFails(() -> new ProductsQuery(BUSINESS_ID, null), String.format(MSG_REQUIRED, FIELD_PRODUCT_IDS));
    }

    /**
     * Builds {@code size} distinct IDs.
     *
     * @param size how many
     * @return the IDs
     */
    private static Set<UUID> ids(int size) {
        return Stream.generate(Ids::newId).limit(size).collect(Collectors.toSet());
    }

    /**
     * Asserts {@code call} fails validation with {@code detail}.
     *
     * @param call   the call
     * @param detail the expected message
     */
    private static void assertFails(ThrowingCallable call, String detail) {
        Throwable thrown = catchThrowable(call);
        assertThat(thrown).isInstanceOf(CrateoException.class).hasMessage(detail);
        assertThat(((CrateoException) thrown).errorCode()).isEqualTo(CommonErrorCode.VALIDATION_FAILED);
    }
}
