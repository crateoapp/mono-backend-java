package com.crateo.inventory.core.controller;

import static com.crateo.inventory.core.StockTestFixtures.QTY;
import static com.crateo.inventory.core.StockTestFixtures.UNIT_COST;
import static com.crateo.inventory.core.TransferTestFixtures.NOTE;
import static com.crateo.inventory.core.TransferTestFixtures.newLine;
import static com.crateo.inventory.core.TransferTestFixtures.transfer;
import static com.crateo.platform.security.SecurityConstants.ALL_LOCATIONS;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.crateo.inventory.core.dto.request.transfer.ReceiveTransferReq;
import com.crateo.inventory.core.dto.request.transfer.ReceivedLineReq;
import com.crateo.inventory.core.dto.request.transfer.SendTransferReq;
import com.crateo.inventory.core.dto.request.transfer.TransferLineReq;
import com.crateo.inventory.core.dto.request.transfer.TransferPageReq;
import com.crateo.inventory.core.dto.response.transfer.TransferDetailRes;
import com.crateo.inventory.core.dto.response.transfer.TransferRes;
import com.crateo.inventory.core.entity.StockTransfer;
import com.crateo.inventory.core.enums.TransferStatus;
import com.crateo.inventory.core.model.transfer.ReceiveTransferCommand;
import com.crateo.inventory.core.model.transfer.ReceivedLine;
import com.crateo.inventory.core.model.transfer.SendTransferCommand;
import com.crateo.inventory.core.model.transfer.StoredTransfer;
import com.crateo.inventory.core.model.transfer.StoredTransferDetail;
import com.crateo.inventory.core.model.transfer.TransferLineCommand;
import com.crateo.inventory.core.model.transfer.TransferQuery;
import com.crateo.inventory.core.service.transfer.StockTransferQueryService;
import com.crateo.inventory.core.service.transfer.StockTransferService;
import com.crateo.platform.contracts.id.Ids;
import com.crateo.platform.contracts.idempotency.IdempotencyKey;
import com.crateo.platform.contracts.page.CursorPage;
import com.crateo.platform.contracts.page.CursorPageRequest;
import com.crateo.platform.contracts.response.ApiPage;
import com.crateo.platform.contracts.response.ApiResult;
import com.crateo.platform.contracts.security.Permission;
import com.crateo.platform.contracts.security.Role;
import com.crateo.platform.contracts.tenant.TenantId;
import com.crateo.platform.security.authentication.CrateoPrincipal;
import com.crateo.platform.security.authorization.Authz;
import java.lang.reflect.Method;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;

/**
 * Unit tests for {@code StockTransferController} called directly, with its services and {@code Authz} mocked: a send
 * answers {@code 201} and a receipt {@code 200}, both name the signed-in user and the request's key, costs show only
 * with {@code COST_VIEW}, and each endpoint asks for the right permission at the location.
 */
class StockTransferControllerTest {

    private static final String SEND = "send";
    private static final String RECEIVE = "receive";
    private static final String GET = "get";
    private static final String LIST = "list";
    private static final String STOCK_TRANSFER_AT_BODY = "@authz.can('STOCK_TRANSFER', #body.fromLocationId())";
    private static final String STOCK_RECEIVE_AT_PATH = "@authz.can('STOCK_RECEIVE', #locationId)";
    private static final String STOCK_VIEW_AT_PATH = "@authz.can('STOCK_VIEW', #locationId)";
    private static final String NEXT_CURSOR = "next";
    private static final long AUTH_VERSION = 1L;
    private static final String FIRST_NAME = "Ada";
    private static final String LAST_NAME = "Okafor";
    private static final String EMAIL = "ada@example.com";

    private final StockTransferService stockTransferService = mock(StockTransferService.class);
    private final StockTransferQueryService stockTransferQueryService = mock(StockTransferQueryService.class);
    private final Authz authz = mock(Authz.class);
    private final StockTransferController stockTransferController =
            new StockTransferController(stockTransferService, stockTransferQueryService, provider(authz));

    private final UUID userId = Ids.newId();
    private final UUID businessId = Ids.newId();
    private final UUID fromId = Ids.newId();
    private final UUID toId = Ids.newId();
    private final UUID productId = Ids.newId();
    private final UUID unitId = Ids.newId();
    private final IdempotencyKey key = IdempotencyKey.of(Ids.newId());
    private final CrateoPrincipal principal = new CrateoPrincipal(userId, TenantId.of(businessId),
            Map.of(ALL_LOCATIONS, Role.OWNER), AUTH_VERSION, FIRST_NAME, LAST_NAME, null, EMAIL);
    private final StockTransfer transfer = transfer(businessId, fromId, toId, newLine(productId));
    private final StoredTransferDetail stored = StoredTransferDetail.from(transfer);

    /**
     * Verifies {@code POST /transfers} converts the lines, names the signed-in user, the key and the note, answers
     * {@code 201} with the transfer, and shows the cost to a user with {@code COST_VIEW}.
     */
    @Test
    void sendsATransfer() {
        when(authz.can(Permission.COST_VIEW)).thenReturn(true);
        when(stockTransferService.send(new SendTransferCommand(fromId, toId, userId, key, NOTE,
                List.of(new TransferLineCommand(productId, unitId, QTY))))).thenReturn(stored);

        ResponseEntity<ApiResult<TransferDetailRes>> response = stockTransferController.send(principal, key.value(),
                new SendTransferReq(fromId, toId, NOTE, List.of(new TransferLineReq(productId, unitId, QTY))));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(response.getBody()).isEqualTo(ApiResult.of(TransferDetailRes.from(stored, true)));
        assertThat(response.getBody().data().lines().getFirst().unitCost()).isEqualTo(UNIT_COST);
    }

    /**
     * Verifies a send hides the cost from a user without {@code COST_VIEW}.
     */
    @Test
    void sendHidesTheCostWithoutCostView() {
        when(stockTransferService.send(new SendTransferCommand(fromId, toId, userId, key, null,
                List.of(new TransferLineCommand(productId, unitId, QTY))))).thenReturn(stored);

        ResponseEntity<ApiResult<TransferDetailRes>> response = stockTransferController.send(principal, key.value(),
                new SendTransferReq(fromId, toId, null, List.of(new TransferLineReq(productId, unitId, QTY))));

        assertThat(response.getBody().data().lines().getFirst().unitCost()).isNull();
    }

    /**
     * Verifies {@code POST .../receipt} names the location, the transfer, the signed-in user, the key and the short
     * lines, and answers {@code 200} with the transfer.
     */
    @Test
    void receivesATransfer() {
        when(stockTransferService.receive(new ReceiveTransferCommand(toId, transfer.getId(), userId, key,
                List.of(new ReceivedLine(productId, QTY))))).thenReturn(stored);

        ResponseEntity<ApiResult<TransferDetailRes>> response = stockTransferController.receive(principal,
                key.value(), toId, transfer.getId(),
                new ReceiveTransferReq(List.of(new ReceivedLineReq(productId, QTY))));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isEqualTo(ApiResult.of(TransferDetailRes.from(stored, false)));
    }

    /**
     * Verifies a receipt body with no short lines at all means everything arrived.
     */
    @Test
    void receiptWithoutShortLinesReceivesEverything() {
        when(stockTransferService.receive(new ReceiveTransferCommand(toId, transfer.getId(), userId, key,
                List.of()))).thenReturn(stored);

        ResponseEntity<ApiResult<TransferDetailRes>> response = stockTransferController.receive(principal,
                key.value(), toId, transfer.getId(), new ReceiveTransferReq(null));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody().data().transfer().id()).isEqualTo(transfer.getId());
    }

    /**
     * Verifies {@code GET .../transfers/{id}} answers {@code 200} with the transfer and its lines, with the cost for
     * a user with {@code COST_VIEW}.
     */
    @Test
    void getsATransfer() {
        when(authz.can(Permission.COST_VIEW)).thenReturn(true);
        when(stockTransferQueryService.get(toId, transfer.getId())).thenReturn(stored);

        ResponseEntity<ApiResult<TransferDetailRes>> response = stockTransferController.get(toId, transfer.getId());

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isEqualTo(ApiResult.of(TransferDetailRes.from(stored, true)));
    }

    /**
     * Verifies {@code GET .../transfers} passes the location, status and page to the service and answers {@code 200}
     * with the page.
     */
    @Test
    void listsTheTransfers() {
        TransferPageReq query = new TransferPageReq();
        query.setStatus(TransferStatus.SENT);
        CursorPage<StoredTransfer> page = CursorPage.of(List.of(StoredTransfer.from(transfer)), NEXT_CURSOR);
        when(stockTransferQueryService.list(new TransferQuery(toId, TransferStatus.SENT, CursorPageRequest.first())))
                .thenReturn(page);

        ResponseEntity<ApiPage<TransferRes>> response = stockTransferController.list(toId, query);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isEqualTo(ApiPage.of(page, TransferRes::from));
    }

    /**
     * Verifies a send is guarded by {@code STOCK_TRANSFER} at the source, a receipt by {@code STOCK_RECEIVE} at the
     * destination in the path, and the reads by {@code STOCK_VIEW} at the path's location.
     *
     * @throws NoSuchMethodException if a method is renamed
     */
    @Test
    void endpointsRequireThePermissionAtTheLocation() throws NoSuchMethodException {
        assertThat(guard(StockTransferController.class.getMethod(SEND, CrateoPrincipal.class, String.class,
                SendTransferReq.class))).isEqualTo(STOCK_TRANSFER_AT_BODY).contains(Permission.STOCK_TRANSFER.name());
        assertThat(guard(StockTransferController.class.getMethod(RECEIVE, CrateoPrincipal.class, String.class,
                UUID.class, UUID.class, ReceiveTransferReq.class))).isEqualTo(STOCK_RECEIVE_AT_PATH)
                .contains(Permission.STOCK_RECEIVE.name());
        assertThat(guard(StockTransferController.class.getMethod(GET, UUID.class, UUID.class)))
                .isEqualTo(STOCK_VIEW_AT_PATH).contains(Permission.STOCK_VIEW.name());
        assertThat(guard(StockTransferController.class.getMethod(LIST, UUID.class, TransferPageReq.class)))
                .isEqualTo(STOCK_VIEW_AT_PATH);
    }

    /**
     * Reads the {@code @PreAuthorize} expression of {@code method}.
     *
     * @param method the controller method
     * @return the expression
     */
    private static String guard(Method method) {
        return method.getAnnotation(PreAuthorize.class).value();
    }

    /**
     * Returns a provider that always gives {@code authz}.
     *
     * @param authz the mocked {@code Authz}
     * @return the provider
     */
    @SuppressWarnings("unchecked")
    private static ObjectProvider<Authz> provider(Authz authz) {
        ObjectProvider<Authz> provider = mock(ObjectProvider.class);
        when(provider.getObject()).thenReturn(authz);
        return provider;
    }
}
