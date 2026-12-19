package com.crateo.order.core;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import com.crateo.order.core.entity.PurchaseOrder;
import com.crateo.order.core.model.PurchaseOrderDraft;
import com.crateo.order.core.model.PurchaseOrderLineInput;
import com.crateo.order.core.model.ResolvedLine;
import com.crateo.platform.contracts.error.CommonErrorCode;
import com.crateo.platform.contracts.error.CrateoException;
import com.crateo.platform.contracts.id.Ids;
import com.crateo.platform.contracts.tax.VatClass;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;

/**
 * Shared values and helpers for OrderModule's tests: a fixed clock, one resolved line, a draft and a purchase order,
 * and an assertion for {@code CrateoException} validation failures.
 */
public final class OrderTestFixtures {

    public static final Instant NOW = Instant.parse("2026-12-19T10:00:00Z");
    public static final Instant LATER = NOW.plusSeconds(60);
    public static final Clock CLOCK = Clock.fixed(NOW, ZoneOffset.UTC);
    public static final String SUPPLIER_NAME = "Dangote Foods";
    public static final String NOTES = "Deliver to the Apapa warehouse";
    public static final String PO_NUMBER = "PO-000001";
    public static final String CURRENCY = "NGN";
    public static final String SKU = "SKU-1";
    public static final String PRODUCT_NAME = "Indomie Chicken";
    public static final String UNIT_NAME = "Carton";
    public static final long UNIT_BASE_QTY = 40L;
    public static final long QUANTITY = 10L;
    /** Kobo per carton: ₦2,000. */
    public static final long UNIT_COST_MINOR = 200_000L;
    /** {@code QUANTITY} times {@code UNIT_COST_MINOR}. */
    public static final long NET_MINOR = 2_000_000L;
    /** 7.5% of {@code NET_MINOR}. */
    public static final long VAT_MINOR = 150_000L;

    /**
     * Not instantiable.
     */
    private OrderTestFixtures() {
    }

    /**
     * Asserts that {@code call} throws {@code COMMON_VALIDATION_FAILED} with {@code detail}.
     *
     * @param call   the call
     * @param detail the expected message
     */
    public static void assertValidationFailure(ThrowingCallable call, String detail) {
        Throwable thrown = catchThrowable(call);
        assertThat(thrown).isInstanceOf(CrateoException.class).hasMessage(detail);
        assertThat(((CrateoException) thrown).errorCode()).isEqualTo(CommonErrorCode.VALIDATION_FAILED);
    }

    /**
     * Asserts that {@code call} throws {@code errorCode}.
     *
     * @param call      the call
     * @param errorCode the expected code
     */
    public static void assertFailsWith(ThrowingCallable call, CommonErrorCode errorCode) {
        Throwable thrown = catchThrowable(call);
        assertThat(thrown).isInstanceOf(CrateoException.class);
        assertThat(((CrateoException) thrown).errorCode()).isEqualTo(errorCode);
    }

    /**
     * Builds a valid line input of {@code QUANTITY} cartons at {@code UNIT_COST_MINOR}, with the product's own VAT
     * class.
     *
     * @return the input
     */
    public static PurchaseOrderLineInput lineInput() {
        return lineInput(null);
    }

    /**
     * Builds a valid line input of {@code QUANTITY} cartons of a new product at {@code UNIT_COST_MINOR}.
     *
     * @param vatClass the VAT class asked for, or {@code null}
     * @return the input
     */
    public static PurchaseOrderLineInput lineInput(VatClass vatClass) {
        return new PurchaseOrderLineInput(Ids.newId(), Ids.newId(), QUANTITY, UNIT_COST_MINOR, vatClass);
    }

    /**
     * Builds a resolved line of {@code QUANTITY} cartons of {@code UNIT_BASE_QTY} each at {@code UNIT_COST_MINOR},
     * standard-rated.
     *
     * @return the line
     */
    public static ResolvedLine resolvedLine() {
        return resolvedLine(VatClass.STANDARD);
    }

    /**
     * Builds a resolved line of {@code QUANTITY} cartons of {@code UNIT_BASE_QTY} each at {@code UNIT_COST_MINOR}.
     *
     * @param vatClass how VAT applies
     * @return the line
     */
    public static ResolvedLine resolvedLine(VatClass vatClass) {
        return new ResolvedLine(lineInput(vatClass), SKU, PRODUCT_NAME, UNIT_NAME, UNIT_BASE_QTY, vatClass);
    }

    /**
     * Builds a draft for {@code supplierId} with one standard-rated line.
     *
     * @param supplierId the supplier
     * @return the draft
     */
    public static PurchaseOrderDraft draft(UUID supplierId) {
        return new PurchaseOrderDraft(supplierId, SUPPLIER_NAME, NOTES, List.of(resolvedLine()));
    }

    /**
     * Builds a draft purchase order of {@code businessId} with one standard-rated line.
     *
     * @param businessId the business
     * @return the order
     */
    public static PurchaseOrder purchaseOrder(UUID businessId) {
        return new PurchaseOrder(Ids.newId(), NOW, Ids.newId(), businessId, PO_NUMBER, CURRENCY,
                draft(Ids.newId()));
    }
}
