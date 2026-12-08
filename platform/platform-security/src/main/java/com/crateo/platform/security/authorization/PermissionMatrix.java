package com.crateo.platform.security.authorization;

import static com.crateo.platform.contracts.security.Permission.AUDIT_VIEW;
import static com.crateo.platform.contracts.security.Permission.COST_VIEW;
import static com.crateo.platform.contracts.security.Permission.CUSTOMER_EDIT;
import static com.crateo.platform.contracts.security.Permission.CUSTOMER_VIEW;
import static com.crateo.platform.contracts.security.Permission.INVOICE_VOID;
import static com.crateo.platform.contracts.security.Permission.PAYMENT_RECORD;
import static com.crateo.platform.contracts.security.Permission.PAYMENT_REVERSE;
import static com.crateo.platform.contracts.security.Permission.PRODUCT_EDIT;
import static com.crateo.platform.contracts.security.Permission.PRODUCT_VIEW;
import static com.crateo.platform.contracts.security.Permission.PURCHASE_EDIT;
import static com.crateo.platform.contracts.security.Permission.PURCHASE_VIEW;
import static com.crateo.platform.contracts.security.Permission.REPORT_OWN_SALES;
import static com.crateo.platform.contracts.security.Permission.REPORT_PURCHASE;
import static com.crateo.platform.contracts.security.Permission.REPORT_SALES;
import static com.crateo.platform.contracts.security.Permission.REPORT_STOCK;
import static com.crateo.platform.contracts.security.Permission.SALES_ISSUE;
import static com.crateo.platform.contracts.security.Permission.SALES_VIEW;
import static com.crateo.platform.contracts.security.Permission.STOCK_ADJUST;
import static com.crateo.platform.contracts.security.Permission.STOCK_RECEIVE;
import static com.crateo.platform.contracts.security.Permission.STOCK_TRANSFER;
import static com.crateo.platform.contracts.security.Permission.STOCK_VIEW;
import static com.crateo.platform.security.SecurityConstants.FIELD_PERMISSION;
import static com.crateo.platform.security.SecurityConstants.FIELD_ROLE;

import com.crateo.platform.contracts.Guards;
import com.crateo.platform.contracts.error.CrateoException;
import com.crateo.platform.contracts.security.Permission;
import com.crateo.platform.contracts.security.Role;
import jakarta.validation.constraints.NotNull;
import java.util.Collections;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Which {@code Role} holds which {@code Permission}, and with which {@code Reach} (PRD §5). Fixed in code for the MVP;
 * custom roles come in v1. Owner and Accountant act at every location; the other roles act at their assigned
 * locations except where the PRD says "All". Built once, never changed, and looked up in constant time.
 */
public final class PermissionMatrix {

    private static final Map<Role, Map<Permission, Reach>> MATRIX = buildMatrix();

    /**
     * Not instantiable.
     */
    private PermissionMatrix() {
    }

    /**
     * Returns where {@code role} holds {@code permission}.
     *
     * @param role       the role
     * @param permission the permission
     * @return the reach, or empty when {@code role} does not hold {@code permission}
     * @throws CrateoException with {@code COMMON_VALIDATION_FAILED} when {@code role} or {@code permission} is null
     */
    public static Optional<Reach> reachOf(@NotNull Role role, @NotNull Permission permission) {
        Guards.requireNonNull(role, FIELD_ROLE);
        Guards.requireNonNull(permission, FIELD_PERMISSION);
        return Optional.ofNullable(MATRIX.get(role).get(permission));
    }

    /**
     * Builds the matrix, one entry per role.
     *
     * @return the unmodifiable matrix
     */
    private static Map<Role, Map<Permission, Reach>> buildMatrix() {
        Map<Role, Map<Permission, Reach>> matrix = new EnumMap<>(Role.class);
        matrix.put(Role.OWNER, grants(
                EnumSet.complementOf(EnumSet.of(REPORT_OWN_SALES)),
                EnumSet.noneOf(Permission.class)));
        matrix.put(Role.MANAGER, grants(
                EnumSet.of(PRODUCT_VIEW, PRODUCT_EDIT, COST_VIEW, PURCHASE_VIEW, PURCHASE_EDIT, CUSTOMER_VIEW,
                        CUSTOMER_EDIT),
                EnumSet.of(STOCK_VIEW, STOCK_RECEIVE, STOCK_TRANSFER, STOCK_ADJUST, SALES_VIEW, SALES_ISSUE,
                        PAYMENT_RECORD, REPORT_SALES, REPORT_STOCK, REPORT_PURCHASE, AUDIT_VIEW)));
        matrix.put(Role.SALES, grants(
                EnumSet.of(PRODUCT_VIEW, CUSTOMER_VIEW, CUSTOMER_EDIT),
                EnumSet.of(STOCK_VIEW, SALES_VIEW, SALES_ISSUE, PAYMENT_RECORD, REPORT_OWN_SALES)));
        matrix.put(Role.PROCUREMENT, grants(
                EnumSet.of(PRODUCT_VIEW, PRODUCT_EDIT, COST_VIEW, STOCK_VIEW, PURCHASE_VIEW, PURCHASE_EDIT,
                        CUSTOMER_VIEW, REPORT_STOCK, REPORT_PURCHASE),
                EnumSet.of(STOCK_RECEIVE)));
        matrix.put(Role.ACCOUNTANT, grants(
                EnumSet.of(PRODUCT_VIEW, COST_VIEW, STOCK_VIEW, PURCHASE_VIEW, CUSTOMER_VIEW, CUSTOMER_EDIT,
                        SALES_VIEW, INVOICE_VOID, PAYMENT_RECORD, PAYMENT_REVERSE, REPORT_SALES, REPORT_STOCK,
                        REPORT_PURCHASE, AUDIT_VIEW),
                EnumSet.noneOf(Permission.class)));
        return Collections.unmodifiableMap(matrix);
    }

    /**
     * Builds one role's permissions.
     *
     * @param everywhere the permissions held at every location
     * @param assigned   the permissions held at the assigned locations only
     * @return the unmodifiable permissions of the role
     */
    private static Map<Permission, Reach> grants(Set<Permission> everywhere, Set<Permission> assigned) {
        Map<Permission, Reach> grants = new EnumMap<>(Permission.class);
        everywhere.forEach(permission -> grants.put(permission, Reach.ALL));
        assigned.forEach(permission -> grants.put(permission, Reach.ASSIGNED));
        return Collections.unmodifiableMap(grants);
    }
}
