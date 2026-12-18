package com.crateo.inventory.core.controller;

import static com.crateo.platform.security.SecurityConstants.HEADER_IDEMPOTENCY_KEY;

import com.crateo.inventory.core.dto.request.transfer.ReceiveTransferReq;
import com.crateo.inventory.core.dto.request.transfer.ReceivedLineReq;
import com.crateo.inventory.core.dto.request.transfer.SendTransferReq;
import com.crateo.inventory.core.dto.request.transfer.TransferLineReq;
import com.crateo.inventory.core.dto.request.transfer.TransferPageReq;
import com.crateo.inventory.core.dto.response.transfer.TransferDetailRes;
import com.crateo.inventory.core.dto.response.transfer.TransferRes;
import com.crateo.inventory.core.model.transfer.ReceiveTransferCommand;
import com.crateo.inventory.core.model.transfer.ReceivedLine;
import com.crateo.inventory.core.model.transfer.SendTransferCommand;
import com.crateo.inventory.core.model.transfer.StoredTransferDetail;
import com.crateo.inventory.core.model.transfer.TransferLineCommand;
import com.crateo.inventory.core.model.transfer.TransferQuery;
import com.crateo.inventory.core.service.transfer.StockTransferQueryService;
import com.crateo.inventory.core.service.transfer.StockTransferService;
import com.crateo.platform.contracts.idempotency.IdempotencyKey;
import com.crateo.platform.contracts.response.ApiPage;
import com.crateo.platform.contracts.response.ApiResult;
import com.crateo.platform.contracts.security.Permission;
import com.crateo.platform.security.authentication.CrateoPrincipal;
import com.crateo.platform.security.authorization.Authz;
import jakarta.validation.Valid;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Stock transfers between two locations: sent by users allowed {@code STOCK_TRANSFER} at the source, received by users
 * allowed {@code STOCK_RECEIVE} at the destination, and read by users allowed {@code STOCK_VIEW} at either. Sending
 * and receiving need an {@code Idempotency-Key} header; repeating a request with the same key returns the first
 * answer. Costs are shown only to users allowed {@code COST_VIEW}. The request runs in the business's
 * {@code TenantContext} scope, set from the access token, so another business's location or transfer is never found.
 */
@RestController
@RequestMapping("/api/v1/stock")
public class StockTransferController {

    private final StockTransferService stockTransferService;
    private final StockTransferQueryService stockTransferQueryService;
    private final ObjectProvider<Authz> authz;

    /**
     * Creates the controller.
     *
     * @param stockTransferService      sends and receives transfers
     * @param stockTransferQueryService reads transfers
     * @param authz                     tells whether the signed-in user may see costs; registered only in a servlet
     *                                  web application, so it is looked up per request
     */
    public StockTransferController(
            StockTransferService stockTransferService,
            StockTransferQueryService stockTransferQueryService,
            ObjectProvider<Authz> authz
    ) {
        this.stockTransferService = stockTransferService;
        this.stockTransferQueryService = stockTransferQueryService;
        this.authz = authz;
    }

    /**
     * Sends stock from {@code body.fromLocationId()} to {@code body.toLocationId()}, where it is in transit until
     * received.
     *
     * @param principal      the signed-in user
     * @param idempotencyKey the request's key
     * @param body           the locations, note and lines
     * @return {@code 201} with the transfer and its lines
     */
    @PostMapping("/transfers")
    @PreAuthorize("@authz.can('STOCK_TRANSFER', #body.fromLocationId())")
    public ResponseEntity<ApiResult<TransferDetailRes>> send(
            @AuthenticationPrincipal CrateoPrincipal principal,
            @RequestHeader(HEADER_IDEMPOTENCY_KEY) String idempotencyKey,
            @Valid @RequestBody SendTransferReq body
    ) {
        List<TransferLineCommand> lines = body.lines().stream().map(StockTransferController::transferLine).toList();
        StoredTransferDetail sent = stockTransferService.send(new SendTransferCommand(body.fromLocationId(),
                body.toLocationId(), principal.userId(), IdempotencyKey.of(idempotencyKey), body.note(), lines));
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResult.of(detail(sent)));
    }

    /**
     * Receives transfer {@code transferId} at {@code locationId}; what did not arrive is written off as a transit
     * loss.
     *
     * @param principal      the signed-in user
     * @param idempotencyKey the request's key
     * @param locationId     the receiving location
     * @param transferId     the transfer
     * @param body           the products that arrived short
     * @return {@code 200} with the transfer and its lines
     */
    @PostMapping("/locations/{locationId}/transfers/{transferId}/receipt")
    @PreAuthorize("@authz.can('STOCK_RECEIVE', #locationId)")
    public ResponseEntity<ApiResult<TransferDetailRes>> receive(
            @AuthenticationPrincipal CrateoPrincipal principal,
            @RequestHeader(HEADER_IDEMPOTENCY_KEY) String idempotencyKey,
            @PathVariable UUID locationId,
            @PathVariable UUID transferId,
            @Valid @RequestBody ReceiveTransferReq body
    ) {
        List<ReceivedLineReq> requested = Objects.isNull(body.shortLines()) ? List.of() : body.shortLines();
        List<ReceivedLine> shortLines = requested.stream().map(StockTransferController::receivedLine).toList();
        StoredTransferDetail received = stockTransferService.receive(new ReceiveTransferCommand(locationId,
                transferId, principal.userId(), IdempotencyKey.of(idempotencyKey), shortLines));
        return ResponseEntity.ok(ApiResult.of(detail(received)));
    }

    /**
     * Returns transfer {@code transferId} with its lines, if {@code locationId} sent or received it.
     *
     * @param locationId the location
     * @param transferId the transfer
     * @return {@code 200} with the transfer and its lines
     */
    @GetMapping("/locations/{locationId}/transfers/{transferId}")
    @PreAuthorize("@authz.can('STOCK_VIEW', #locationId)")
    public ResponseEntity<ApiResult<TransferDetailRes>> get(
            @PathVariable UUID locationId,
            @PathVariable UUID transferId
    ) {
        return ResponseEntity.ok(ApiResult.of(detail(stockTransferQueryService.get(locationId, transferId))));
    }

    /**
     * Lists the transfers {@code locationId} sent or received, a page at a time, without their lines.
     *
     * @param locationId the location
     * @param query      the page and the optional status
     * @return {@code 200} with the page
     */
    @GetMapping("/locations/{locationId}/transfers")
    @PreAuthorize("@authz.can('STOCK_VIEW', #locationId)")
    public ResponseEntity<ApiPage<TransferRes>> list(
            @PathVariable UUID locationId,
            @Valid @ModelAttribute TransferPageReq query
    ) {
        return ResponseEntity.ok(ApiPage.of(stockTransferQueryService.list(new TransferQuery(locationId,
                query.getStatus(), query.pageRequest())), TransferRes::from));
    }

    /**
     * Builds the response for {@code stored}, with costs only for a user who may see them.
     *
     * @param stored the transfer and its lines
     * @return the response
     */
    private TransferDetailRes detail(StoredTransferDetail stored) {
        return TransferDetailRes.from(stored, authz.getObject().can(Permission.COST_VIEW));
    }

    /**
     * Converts one line of the request to a command line.
     *
     * @param line the request line
     * @return the command line
     */
    private static TransferLineCommand transferLine(TransferLineReq line) {
        return new TransferLineCommand(line.productId(), line.unitId(), line.qty());
    }

    /**
     * Converts one short line of the request to a command line.
     *
     * @param line the request line
     * @return the command line
     */
    private static ReceivedLine receivedLine(ReceivedLineReq line) {
        return new ReceivedLine(line.productId(), line.qty());
    }
}
