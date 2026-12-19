package com.crateo.order.core.component;

import static com.crateo.order.core.constant.OrderConstants.ORDER_DATA_SOURCE;
import static com.crateo.order.core.constant.PurchaseOrderConstants.BUSINESS_ID_PARAMETER;
import static com.crateo.order.core.constant.PurchaseOrderConstants.NEXT_NUMBER_SQL;
import static com.crateo.order.core.constant.PurchaseOrderConstants.PO_NUMBER_FORMAT;
import static com.crateo.order.core.constant.PurchaseOrderConstants.SELECT_LAST_NUMBER_SQL;

import com.crateo.platform.core.persistence.UuidBytes;
import java.util.Objects;
import java.util.UUID;
import javax.sql.DataSource;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * Hands out each business's purchase order numbers, {@code PO-000001}, {@code PO-000002}, and so on. Plain JDBC on the
 * order pool, so it joins the caller's {@code @OrderTransactional} transaction: the counter row stays locked until that
 * transaction ends, which keeps the numbers unique and gapless. Call it last in the transaction to keep the lock
 * short.
 */
@Component
public class PurchaseOrderNumbers {

    private final JdbcTemplate jdbc;

    /**
     * Creates the component on the order module's pool.
     *
     * @param dataSource the order pool
     */
    public PurchaseOrderNumbers(@Qualifier(ORDER_DATA_SOURCE) DataSource dataSource) {
        this.jdbc = new JdbcTemplate(dataSource);
    }

    /**
     * Takes the next number of business {@code businessId}: two statements on one connection, the counter bump and
     * the read of its new value.
     *
     * @param businessId the business
     * @return the formatted number, e.g. {@code PO-000001}
     */
    public String next(UUID businessId) {
        byte[] businessIdBytes = UuidBytes.toBytes(businessId);
        jdbc.update(NEXT_NUMBER_SQL, statement -> statement.setBytes(BUSINESS_ID_PARAMETER, businessIdBytes));
        Long number = jdbc.queryForObject(SELECT_LAST_NUMBER_SQL, Long.class);
        return String.format(PO_NUMBER_FORMAT, Objects.requireNonNull(number));
    }
}
