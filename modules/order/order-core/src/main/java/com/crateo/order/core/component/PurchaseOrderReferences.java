package com.crateo.order.core.component;

import static com.crateo.order.core.constant.PurchaseOrderConstants.DETAIL_DUPLICATE_LINE;
import static com.crateo.order.core.constant.PurchaseOrderConstants.DETAIL_PRODUCT_UNAVAILABLE;
import static com.crateo.order.core.constant.PurchaseOrderConstants.DETAIL_SUPPLIER_UNAVAILABLE;
import static com.crateo.order.core.constant.PurchaseOrderConstants.DETAIL_UNIT_UNAVAILABLE;

import com.crateo.customer.api.CustomerApi;
import com.crateo.customer.api.dto.query.SuppliersQuery;
import com.crateo.customer.api.dto.result.SupplierSummary;
import com.crateo.inventory.api.InventoryQueryApi;
import com.crateo.inventory.api.dto.query.ProductsQuery;
import com.crateo.inventory.api.dto.result.ProductSummary;
import com.crateo.inventory.api.dto.result.UnitSummary;
import com.crateo.order.core.model.PurchaseOrderDraft;
import com.crateo.order.core.model.PurchaseOrderLineInput;
import com.crateo.order.core.model.ResolvedLine;
import com.crateo.platform.contracts.Guards;
import com.crateo.platform.contracts.error.CommonErrorCode;
import com.crateo.platform.contracts.error.CrateoException;
import com.crateo.platform.contracts.tax.VatClass;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.apache.commons.lang3.StringUtils;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;

/**
 * Checks a purchase order's supplier and products against the modules that own them, and returns the content to store.
 * Two remote calls however many lines there are: one to CustomerModule for the supplier and one to InventoryModule for
 * every product. It holds no transaction, so callers run it before opening one.
 */
@Component
public class PurchaseOrderReferences {

    private final CustomerApi customerApi;
    private final InventoryQueryApi inventoryQueryApi;

    /**
     * Creates the component.
     *
     * @param customerApi       finds suppliers
     * @param inventoryQueryApi finds products and their units
     */
    public PurchaseOrderReferences(CustomerApi customerApi, InventoryQueryApi inventoryQueryApi) {
        this.customerApi = customerApi;
        this.inventoryQueryApi = inventoryQueryApi;
    }

    /**
     * Resolves {@code supplierId} and each of {@code lines}: no product and unit repeated, the supplier active, every
     * product active, every unit active and the product's. O(n) in the line count.
     *
     * @param businessId the business
     * @param supplierId the supplier
     * @param notes      the notes, or {@code null}; stored trimmed, or as {@code null} when blank
     * @param lines      the requested lines
     * @return the supplier's name, the notes and the lines with their stored names and VAT classes
     * @throws CrateoException with {@code COMMON_VALIDATION_FAILED} when a product and unit repeat, or the supplier,
     *                         a product or a unit is unknown, inactive or another business's
     */
    public PurchaseOrderDraft resolve(
            UUID businessId,
            UUID supplierId,
            @Nullable String notes,
            List<PurchaseOrderLineInput> lines
    ) {
        Guards.requireDistinct(lines, line -> List.of(line.productId(), line.unitId()), DETAIL_DUPLICATE_LINE);
        String supplierName = activeSupplierName(businessId, supplierId);
        Map<UUID, ProductSummary> products = productsOf(businessId, lines);
        List<ResolvedLine> resolved = lines.stream().map(line -> resolveLine(line, products)).toList();
        String trimmedNotes = StringUtils.isBlank(notes) ? null : notes.trim();
        return new PurchaseOrderDraft(supplierId, supplierName, trimmedNotes, resolved);
    }

    /**
     * Returns the name of supplier {@code supplierId}, which must be active.
     *
     * @param businessId the business
     * @param supplierId the supplier
     * @return its name
     * @throws CrateoException with {@code COMMON_VALIDATION_FAILED} when it is unknown or inactive
     */
    private String activeSupplierName(UUID businessId, UUID supplierId) {
        return customerApi.findSuppliers(new SuppliersQuery(businessId, Set.of(supplierId))).suppliers().stream()
                .filter(SupplierSummary::active)
                .map(SupplierSummary::name)
                .findFirst()
                .orElseThrow(() -> new CrateoException(CommonErrorCode.VALIDATION_FAILED,
                        String.format(DETAIL_SUPPLIER_UNAVAILABLE, supplierId)));
    }

    /**
     * Looks up the products of {@code lines} in one call.
     *
     * @param businessId the business
     * @param lines      the requested lines
     * @return the found products by ID
     */
    private Map<UUID, ProductSummary> productsOf(UUID businessId, List<PurchaseOrderLineInput> lines) {
        Set<UUID> productIds = lines.stream().map(PurchaseOrderLineInput::productId).collect(Collectors.toSet());
        return inventoryQueryApi.findProducts(new ProductsQuery(businessId, productIds)).products().stream()
                .collect(Collectors.toMap(ProductSummary::productId, Function.identity()));
    }

    /**
     * Resolves one line against the found products.
     *
     * @param line     the requested line
     * @param products the found products by ID
     * @return the line with its stored names and VAT class
     * @throws CrateoException with {@code COMMON_VALIDATION_FAILED} when the product is unknown or inactive, or the
     *                         unit is not an active unit of it
     */
    private static ResolvedLine resolveLine(PurchaseOrderLineInput line, Map<UUID, ProductSummary> products) {
        ProductSummary product = Optional.ofNullable(products.get(line.productId()))
                .filter(ProductSummary::active)
                .orElseThrow(() -> new CrateoException(CommonErrorCode.VALIDATION_FAILED,
                        String.format(DETAIL_PRODUCT_UNAVAILABLE, line.productId())));
        UnitSummary unit = product.units().stream()
                .filter(candidate -> candidate.active() && candidate.unitId().equals(line.unitId()))
                .findFirst()
                .orElseThrow(() -> new CrateoException(CommonErrorCode.VALIDATION_FAILED,
                        String.format(DETAIL_UNIT_UNAVAILABLE, line.unitId(), line.productId())));
        VatClass vatClass = Objects.requireNonNullElse(line.vatClass(), product.vatClass());
        return new ResolvedLine(line, product.sku(), product.name(), unit.name(), unit.baseQty(), vatClass);
    }
}
