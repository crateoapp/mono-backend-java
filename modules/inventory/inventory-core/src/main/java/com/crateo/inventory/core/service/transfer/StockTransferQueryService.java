package com.crateo.inventory.core.service.transfer;

import com.crateo.inventory.core.model.transfer.StoredTransfer;
import com.crateo.inventory.core.model.transfer.StoredTransferDetail;
import com.crateo.inventory.core.model.transfer.TransferQuery;
import com.crateo.platform.contracts.error.CrateoException;
import com.crateo.platform.contracts.page.CursorPage;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;
import org.springframework.validation.annotation.Validated;

/**
 * Reads stock transfers in read-only {@code @InventoryTransactional} transactions in the current tenant's scope.
 *
 * <p>{@code @Validated}: the constraints below are checked on every call through the Spring proxy.
 */
@Validated
public interface StockTransferQueryService {

    /**
     * Returns transfer {@code transferId} with its lines, if {@code locationId} sent or received it.
     *
     * @param locationId the location asking
     * @param transferId the transfer
     * @return the transfer with its lines
     * @throws ConstraintViolationException when an argument is null
     * @throws CrateoException              with {@code COMMON_NOT_FOUND} when there is no such transfer, or the
     *                                      location is neither its source nor its destination
     */
    StoredTransferDetail get(@NotNull UUID locationId, @NotNull UUID transferId);

    /**
     * Lists the transfers {@code query.locationId()} sent or received, a page at a time, without their lines, newest
     * first unless the page asks for oldest first.
     *
     * @param query the location, the optional status and the page
     * @return the page
     * @throws ConstraintViolationException when {@code query} is null or invalid
     * @throws CrateoException              with {@code COMMON_VALIDATION_FAILED} when the cursor is invalid
     */
    CursorPage<StoredTransfer> list(@NotNull @Valid TransferQuery query);
}
