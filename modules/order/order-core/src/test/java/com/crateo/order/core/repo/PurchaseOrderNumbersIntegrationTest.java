package com.crateo.order.core.repo;

import static com.crateo.platform.test.containers.ContainerConstants.INTEGRATION;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.crateo.order.core.component.PurchaseOrderNumbers;
import com.crateo.platform.contracts.id.Ids;
import com.crateo.platform.contracts.tenant.TenantId;
import com.crateo.platform.test.persistence.ModuleDatabase;
import java.util.UUID;
import javax.sql.DataSource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.orm.jpa.JpaTransactionManager;

/**
 * Runs {@code PurchaseOrderNumbers} against the real order schema: numbers count up per business from
 * {@code PO-000001}, businesses count separately, and a rolled-back transaction gives its number back, so there is no
 * gap.
 */
@Tag(INTEGRATION)
class PurchaseOrderNumbersIntegrationTest {

    private static final String FIRST = "PO-000001";
    private static final String SECOND = "PO-000002";
    private static final String THIRD = "PO-000003";
    private static final String DELETE_COUNTERS = "DELETE FROM purchase_order_counter";

    private final ModuleDatabase moduleDatabase = OrderDatabase.get();
    private final PurchaseOrderNumbers numbers = new PurchaseOrderNumbers(dataSource());
    private final UUID businessId = Ids.newId();
    private final UUID otherBusinessId = Ids.newId();

    /**
     * Empties the order tables and the counters, so each test starts from a known state.
     */
    @BeforeEach
    void emptyTables() {
        moduleDatabase.deleteAll();
        new JdbcTemplate(dataSource()).update(DELETE_COUNTERS);
    }

    /**
     * Verifies a business's numbers count up from the first, one per transaction.
     */
    @Test
    void numbersCountUpPerBusiness() {
        assertThat(next(businessId)).isEqualTo(FIRST);
        assertThat(next(businessId)).isEqualTo(SECOND);
        assertThat(next(businessId)).isEqualTo(THIRD);
    }

    /**
     * Verifies each business counts on its own.
     */
    @Test
    void businessesCountSeparately() {
        assertThat(next(businessId)).isEqualTo(FIRST);
        assertThat(next(otherBusinessId)).isEqualTo(FIRST);
        assertThat(next(businessId)).isEqualTo(SECOND);
    }

    /**
     * Verifies a number taken in a transaction that rolls back is handed out again, for both the first number of a
     * business and a later one.
     */
    @Test
    void aRollbackLeavesNoGap() {
        assertThatThrownBy(() -> moduleDatabase.inTransaction(TenantId.of(businessId), () -> {
            numbers.next(businessId);
            throw new IllegalStateException("rolled back");
        })).isInstanceOf(IllegalStateException.class);
        assertThat(next(businessId)).isEqualTo(FIRST);

        assertThatThrownBy(() -> moduleDatabase.inTransaction(TenantId.of(businessId), () -> {
            numbers.next(businessId);
            throw new IllegalStateException("rolled back");
        })).isInstanceOf(IllegalStateException.class);
        assertThat(next(businessId)).isEqualTo(SECOND);
    }

    /**
     * Takes the next number of {@code business} in a transaction of its own.
     *
     * @param business the business
     * @return the number
     */
    private String next(UUID business) {
        return moduleDatabase.inTransaction(TenantId.of(business), () -> numbers.next(business));
    }

    /**
     * Returns the order pool.
     *
     * @return the data source the module's transaction manager uses
     */
    private static DataSource dataSource() {
        return ((JpaTransactionManager) OrderDatabase.get().transactionManager()).getDataSource();
    }
}
