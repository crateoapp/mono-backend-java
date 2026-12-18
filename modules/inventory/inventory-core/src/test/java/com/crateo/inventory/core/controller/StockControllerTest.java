package com.crateo.inventory.core.controller;

import static com.crateo.inventory.core.StockTestFixtures.ON_HAND;
import static com.crateo.inventory.core.StockTestFixtures.QTY;
import static com.crateo.inventory.core.StockTestFixtures.REASON;
import static com.crateo.inventory.core.StockTestFixtures.UNIT_COST;
import static com.crateo.inventory.core.StockTestFixtures.draft;
import static com.crateo.inventory.core.StockTestFixtures.movement;
import static com.crateo.inventory.core.StockTestFixtures.postingRequest;
import static com.crateo.platform.security.SecurityConstants.ALL_LOCATIONS;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.crateo.inventory.core.dto.request.stock.AdjustmentReq;
import com.crateo.inventory.core.dto.request.stock.BalancePageReq;
import com.crateo.inventory.core.dto.request.stock.OpeningLineReq;
import com.crateo.inventory.core.dto.request.stock.OpeningReq;
import com.crateo.inventory.core.dto.request.stock.ReversalReq;
import com.crateo.inventory.core.dto.request.stock.WriteOffReq;
import com.crateo.inventory.core.dto.response.stock.BalanceRes;
import com.crateo.inventory.core.dto.response.stock.MovementRes;
import com.crateo.inventory.core.model.stock.BalanceQuery;
import com.crateo.inventory.core.model.stock.MovementDraft;
import com.crateo.inventory.core.model.stock.MovementQuery;
import com.crateo.inventory.core.model.stock.OpeningCommand;
import com.crateo.inventory.core.model.stock.OpeningLine;
import com.crateo.inventory.core.model.stock.PostedMovements;
import com.crateo.inventory.core.model.stock.ReversalCommand;
import com.crateo.inventory.core.model.stock.StockChange;
import com.crateo.inventory.core.model.stock.StoredBalance;
import com.crateo.inventory.core.model.stock.StoredMovement;
import com.crateo.inventory.core.service.stock.StockPostingService;
import com.crateo.inventory.core.service.stock.StockQueryService;
import com.crateo.platform.contracts.id.Ids;
import com.crateo.platform.contracts.idempotency.IdempotencyKey;
import com.crateo.platform.contracts.page.CursorPage;
import com.crateo.platform.contracts.page.CursorPageRequest;
import com.crateo.platform.contracts.response.ApiPage;
import com.crateo.platform.contracts.response.ApiResult;
import com.crateo.platform.contracts.security.Permission;
import com.crateo.platform.contracts.security.Role;
import com.crateo.platform.contracts.tenant.TenantId;
import com.crateo.platform.core.web.CursorPageReq;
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
 * Unit tests for {@code StockController} called directly, with its services and {@code Authz} mocked: every change
 * names the signed-in user and the request's key and answers {@code 201}, costs show only with {@code COST_VIEW}, and
 * each endpoint asks for the right permission at the location.
 */
class StockControllerTest {

    private static final String BALANCES = "balances";
    private static final String MOVEMENTS = "movements";
    private static final String OPEN_STOCK = "openStock";
    private static final String ADJUST = "adjust";
    private static final String WRITE_OFF = "writeOff";
    private static final String REVERSE = "reverse";
    private static final String STOCK_VIEW_AT_QUERY = "@authz.can('STOCK_VIEW', #query.getLocationId())";
    private static final String STOCK_VIEW_AT_PATH = "@authz.can('STOCK_VIEW', #locationId)";
    private static final String STOCK_ADJUST_AT_BODY = "@authz.can('STOCK_ADJUST', #body.locationId())";
    private static final String STOCK_ADJUST_AT_PATH = "@authz.can('STOCK_ADJUST', #locationId)";
    private static final String COST_VIEW_CHECK = "@authz.can('COST_VIEW')";
    private static final String NEXT_CURSOR = "next";
    private static final long AUTH_VERSION = 1L;
    private static final String FIRST_NAME = "Ada";
    private static final String LAST_NAME = "Okafor";
    private static final String EMAIL = "ada@example.com";

    private final StockPostingService stockPostingService = mock(StockPostingService.class);
    private final StockQueryService stockQueryService = mock(StockQueryService.class);
    private final Authz authz = mock(Authz.class);
    private final StockController stockController =
            new StockController(stockPostingService, stockQueryService, provider(authz));

    private final UUID userId = Ids.newId();
    private final UUID businessId = Ids.newId();
    private final UUID locationId = Ids.newId();
    private final UUID productId = Ids.newId();
    private final UUID unitId = Ids.newId();
    private final UUID movementId = Ids.newId();
    private final IdempotencyKey key = IdempotencyKey.of(Ids.newId());
    private final CrateoPrincipal principal = new CrateoPrincipal(userId, TenantId.of(businessId),
            Map.of(ALL_LOCATIONS, Role.OWNER), AUTH_VERSION, FIRST_NAME, LAST_NAME, null, EMAIL);
    private final MovementDraft draft = draft(productId, QTY);
    private final StoredMovement stored =
            StoredMovement.from(movement(businessId, postingRequest(locationId, draft), draft, ON_HAND));

    /**
     * Verifies {@code GET /balances} passes the location, product and page to the service and answers {@code 200}
     * with the page.
     */
    @Test
    void listsTheBalances() {
        BalancePageReq query = new BalancePageReq();
        query.setLocationId(locationId);
        query.setProductId(productId);
        StoredBalance balance = new StoredBalance(Ids.newId(), locationId, productId, ON_HAND, QTY);
        CursorPage<StoredBalance> page = CursorPage.of(List.of(balance), NEXT_CURSOR);
        when(stockQueryService.balances(new BalanceQuery(locationId, productId, CursorPageRequest.first())))
                .thenReturn(page);

        ResponseEntity<ApiPage<BalanceRes>> response = stockController.balances(query);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isEqualTo(ApiPage.of(page, BalanceRes::from));
    }

    /**
     * Verifies {@code GET} of a product's movements shows their cost to a user with {@code COST_VIEW}.
     */
    @Test
    void listsTheMovementsWithCost() {
        CursorPage<StoredMovement> page = stubMovements(true);

        ResponseEntity<ApiPage<MovementRes>> response =
                stockController.movements(locationId, productId, new CursorPageReq());

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isEqualTo(ApiPage.of(page, movement -> MovementRes.from(movement, true)));
        assertThat(response.getBody().data().getFirst().unitCost()).isEqualTo(UNIT_COST);
    }

    /**
     * Verifies {@code GET} of a product's movements hides their cost from a user without {@code COST_VIEW}.
     */
    @Test
    void listsTheMovementsWithoutCost() {
        stubMovements(false);

        ResponseEntity<ApiPage<MovementRes>> response =
                stockController.movements(locationId, productId, new CursorPageReq());

        assertThat(response.getBody().data().getFirst().unitCost()).isNull();
    }

    /**
     * Verifies {@code POST /openings} converts the lines, names the signed-in user and the key, and answers
     * {@code 201} with the movements.
     */
    @Test
    void opensStock() {
        long unitCost = 1_000L;
        when(authz.can(Permission.COST_VIEW)).thenReturn(true);
        when(stockPostingService.openStock(new OpeningCommand(locationId, userId, key,
                List.of(new OpeningLine(productId, unitId, QTY, unitCost)))))
                .thenReturn(new PostedMovements(List.of(stored)));

        ResponseEntity<ApiResult<List<MovementRes>>> response = stockController.openStock(principal, key.value(),
                new OpeningReq(locationId, List.of(new OpeningLineReq(productId, unitId, QTY, unitCost))));

        assertCreated(response, true);
    }

    /**
     * Verifies {@code POST /adjustments} posts the signed change by the signed-in user under the key, and hides the
     * cost from a user without {@code COST_VIEW}.
     */
    @Test
    void adjustsStock() {
        when(stockPostingService.adjust(new StockChange(locationId, userId, key, productId, unitId, QTY, REASON)))
                .thenReturn(new PostedMovements(List.of(stored)));

        ResponseEntity<ApiResult<List<MovementRes>>> response = stockController.adjust(principal, key.value(),
                new AdjustmentReq(locationId, productId, unitId, QTY, REASON));

        assertCreated(response, false);
    }

    /**
     * Verifies {@code POST /write-offs} writes the quantity off by the signed-in user under the key.
     */
    @Test
    void writesStockOff() {
        when(authz.can(Permission.COST_VIEW)).thenReturn(true);
        when(stockPostingService.writeOff(new StockChange(locationId, userId, key, productId, unitId, QTY, REASON)))
                .thenReturn(new PostedMovements(List.of(stored)));

        ResponseEntity<ApiResult<List<MovementRes>>> response = stockController.writeOff(principal, key.value(),
                new WriteOffReq(locationId, productId, unitId, QTY, REASON));

        assertCreated(response, true);
    }

    /**
     * Verifies {@code POST .../reversal} reverses the movement at the location by the signed-in user under the key,
     * with the body's reason.
     */
    @Test
    void reversesAMovement() {
        when(stockPostingService.reverse(new ReversalCommand(locationId, movementId, userId, key, REASON)))
                .thenReturn(new PostedMovements(List.of(stored)));

        ResponseEntity<ApiResult<List<MovementRes>>> response = stockController.reverse(principal, key.value(),
                locationId, movementId, new ReversalReq(REASON));

        assertCreated(response, false);
    }

    /**
     * Verifies the read endpoints are guarded by {@code STOCK_VIEW} at the location of the query or the path.
     *
     * @throws NoSuchMethodException if a method is renamed
     */
    @Test
    void readsRequireStockViewAtTheLocation() throws NoSuchMethodException {
        assertThat(guard(StockController.class.getMethod(BALANCES, BalancePageReq.class)))
                .isEqualTo(STOCK_VIEW_AT_QUERY).contains(Permission.STOCK_VIEW.name());
        assertThat(guard(StockController.class.getMethod(MOVEMENTS, UUID.class, UUID.class, CursorPageReq.class)))
                .isEqualTo(STOCK_VIEW_AT_PATH).contains(Permission.STOCK_VIEW.name());
    }

    /**
     * Verifies the changes are guarded by {@code STOCK_ADJUST} at the location, and counting stock in also by
     * {@code COST_VIEW}.
     *
     * @throws NoSuchMethodException if a method is renamed
     */
    @Test
    void changesRequireStockAdjustAtTheLocation() throws NoSuchMethodException {
        assertThat(guard(StockController.class.getMethod(OPEN_STOCK, CrateoPrincipal.class, String.class,
                OpeningReq.class))).startsWith(STOCK_ADJUST_AT_BODY).endsWith(COST_VIEW_CHECK)
                .contains(Permission.STOCK_ADJUST.name());
        assertThat(guard(StockController.class.getMethod(ADJUST, CrateoPrincipal.class, String.class,
                AdjustmentReq.class))).isEqualTo(STOCK_ADJUST_AT_BODY);
        assertThat(guard(StockController.class.getMethod(WRITE_OFF, CrateoPrincipal.class, String.class,
                WriteOffReq.class))).isEqualTo(STOCK_ADJUST_AT_BODY);
        assertThat(guard(StockController.class.getMethod(REVERSE, CrateoPrincipal.class, String.class, UUID.class,
                UUID.class, ReversalReq.class))).isEqualTo(STOCK_ADJUST_AT_PATH);
    }

    /**
     * Makes the movement service answer a page with the stored movement and the mocked {@code Authz} grant or
     * refuse {@code COST_VIEW}.
     *
     * @param costVisible whether the user has {@code COST_VIEW}
     * @return the page the service answers
     */
    private CursorPage<StoredMovement> stubMovements(boolean costVisible) {
        when(authz.can(Permission.COST_VIEW)).thenReturn(costVisible);
        CursorPage<StoredMovement> page = CursorPage.of(List.of(stored), NEXT_CURSOR);
        when(stockQueryService.movements(new MovementQuery(locationId, productId, CursorPageRequest.first())))
                .thenReturn(page);
        return page;
    }

    /**
     * Asserts {@code response} is {@code 201} with the stored movement, its cost shown or hidden.
     *
     * @param response    the controller's answer
     * @param costVisible whether the cost is expected in the body
     */
    private void assertCreated(ResponseEntity<ApiResult<List<MovementRes>>> response, boolean costVisible) {
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(response.getBody())
                .isEqualTo(ApiResult.of(List.of(MovementRes.from(stored, costVisible))));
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
