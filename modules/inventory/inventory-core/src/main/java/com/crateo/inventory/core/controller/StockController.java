package com.crateo.inventory.core.controller;

import static com.crateo.platform.security.SecurityConstants.HEADER_IDEMPOTENCY_KEY;

import com.crateo.inventory.core.dto.request.stock.AdjustmentReq;
import com.crateo.inventory.core.dto.request.stock.BalancePageReq;
import com.crateo.inventory.core.dto.request.stock.OpeningLineReq;
import com.crateo.inventory.core.dto.request.stock.OpeningReq;
import com.crateo.inventory.core.dto.request.stock.ReversalReq;
import com.crateo.inventory.core.dto.request.stock.WriteOffReq;
import com.crateo.inventory.core.dto.response.stock.BalanceRes;
import com.crateo.inventory.core.dto.response.stock.MovementRes;
import com.crateo.inventory.core.model.stock.BalanceQuery;
import com.crateo.inventory.core.model.stock.MovementQuery;
import com.crateo.inventory.core.model.stock.OpeningCommand;
import com.crateo.inventory.core.model.stock.OpeningLine;
import com.crateo.inventory.core.model.stock.PostedMovements;
import com.crateo.inventory.core.model.stock.ReversalCommand;
import com.crateo.inventory.core.model.stock.StockChange;
import com.crateo.inventory.core.model.stock.StoredMovement;
import com.crateo.inventory.core.service.stock.StockPostingService;
import com.crateo.inventory.core.service.stock.StockQueryService;
import com.crateo.platform.contracts.idempotency.IdempotencyKey;
import com.crateo.platform.contracts.page.CursorPage;
import com.crateo.platform.contracts.response.ApiPage;
import com.crateo.platform.contracts.response.ApiResult;
import com.crateo.platform.contracts.security.Permission;
import com.crateo.platform.core.web.CursorPageReq;
import com.crateo.platform.security.authentication.CrateoPrincipal;
import com.crateo.platform.security.authorization.Authz;
import jakarta.validation.Valid;
import java.util.List;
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
 * The stock the business holds at each location and its ledger: read by users allowed {@code STOCK_VIEW} at the
 * location, changed by those allowed {@code STOCK_ADJUST} there. Every change needs an {@code Idempotency-Key} header;
 * repeating a request with the same key returns the first answer. Costs are shown only to users allowed
 * {@code COST_VIEW}, and counting stock in, which sets them, needs it. The request runs in the business's
 * {@code TenantContext} scope, set from the access token, so another business's location is never found: a read
 * returns an empty page and a change answers {@code 404}.
 */
@RestController
@RequestMapping("/api/v1/stock")
public class StockController {

    private final StockPostingService stockPostingService;
    private final StockQueryService stockQueryService;
    private final ObjectProvider<Authz> authz;

    /**
     * Creates the controller.
     *
     * @param stockPostingService counts stock in, adjusts, writes off and reverses
     * @param stockQueryService   lists balances and movements
     * @param authz               tells whether the signed-in user may see costs; registered only in a servlet web
     *                            application, so it is looked up per request
     */
    public StockController(
            StockPostingService stockPostingService,
            StockQueryService stockQueryService,
            ObjectProvider<Authz> authz
    ) {
        this.stockPostingService = stockPostingService;
        this.stockQueryService = stockQueryService;
        this.authz = authz;
    }

    /**
     * Lists the stock {@code query.getLocationId()} holds, a page at a time.
     *
     * @param query the page, the location and the optional product
     * @return {@code 200} with the page
     */
    @GetMapping("/balances")
    @PreAuthorize("@authz.can('STOCK_VIEW', #query.getLocationId())")
    public ResponseEntity<ApiPage<BalanceRes>> balances(@Valid @ModelAttribute BalancePageReq query) {
        return ResponseEntity.ok(ApiPage.of(stockQueryService.balances(new BalanceQuery(query.getLocationId(),
                query.getProductId(), query.pageRequest())), BalanceRes::from));
    }

    /**
     * Lists the movements of product {@code productId} at location {@code locationId}, newest first by default.
     *
     * @param locationId the location
     * @param productId  the product
     * @param query      the page
     * @return {@code 200} with the page
     */
    @GetMapping("/locations/{locationId}/products/{productId}/movements")
    @PreAuthorize("@authz.can('STOCK_VIEW', #locationId)")
    public ResponseEntity<ApiPage<MovementRes>> movements(
            @PathVariable UUID locationId,
            @PathVariable UUID productId,
            @Valid @ModelAttribute CursorPageReq query
    ) {
        boolean showCost = costVisible();
        CursorPage<StoredMovement> page = stockQueryService.movements(new MovementQuery(locationId, productId,
                query.pageRequest()));
        return ResponseEntity.ok(ApiPage.of(page, movement -> MovementRes.from(movement, showCost)));
    }

    /**
     * Records the first count of the products in {@code body.lines()} at {@code body.locationId()}.
     *
     * @param principal      the signed-in user
     * @param idempotencyKey the request's key
     * @param body           the location and the lines
     * @return {@code 201} with the {@code OPENING} movements, in the order of the lines
     */
    @PostMapping("/openings")
    @PreAuthorize("@authz.can('STOCK_ADJUST', #body.locationId()) and @authz.can('COST_VIEW')")
    public ResponseEntity<ApiResult<List<MovementRes>>> openStock(
            @AuthenticationPrincipal CrateoPrincipal principal,
            @RequestHeader(HEADER_IDEMPOTENCY_KEY) String idempotencyKey,
            @Valid @RequestBody OpeningReq body
    ) {
        List<OpeningLine> lines = body.lines().stream().map(StockController::openingLine).toList();
        PostedMovements posted = stockPostingService.openStock(new OpeningCommand(body.locationId(),
                principal.userId(), IdempotencyKey.of(idempotencyKey), lines));
        return created(posted);
    }

    /**
     * Adds or removes stock of one product at a location.
     *
     * @param principal      the signed-in user
     * @param idempotencyKey the request's key
     * @param body           the product, unit, signed quantity and reason
     * @return {@code 201} with the {@code ADJUSTMENT} movement
     */
    @PostMapping("/adjustments")
    @PreAuthorize("@authz.can('STOCK_ADJUST', #body.locationId())")
    public ResponseEntity<ApiResult<List<MovementRes>>> adjust(
            @AuthenticationPrincipal CrateoPrincipal principal,
            @RequestHeader(HEADER_IDEMPOTENCY_KEY) String idempotencyKey,
            @Valid @RequestBody AdjustmentReq body
    ) {
        PostedMovements posted = stockPostingService.adjust(new StockChange(body.locationId(), principal.userId(),
                IdempotencyKey.of(idempotencyKey), body.productId(), body.unitId(), body.qty(), body.reason()));
        return created(posted);
    }

    /**
     * Takes damaged, expired or lost stock of one product out of a location.
     *
     * @param principal      the signed-in user
     * @param idempotencyKey the request's key
     * @param body           the product, unit, quantity and reason
     * @return {@code 201} with the {@code WRITE_OFF} movement
     */
    @PostMapping("/write-offs")
    @PreAuthorize("@authz.can('STOCK_ADJUST', #body.locationId())")
    public ResponseEntity<ApiResult<List<MovementRes>>> writeOff(
            @AuthenticationPrincipal CrateoPrincipal principal,
            @RequestHeader(HEADER_IDEMPOTENCY_KEY) String idempotencyKey,
            @Valid @RequestBody WriteOffReq body
    ) {
        PostedMovements posted = stockPostingService.writeOff(new StockChange(body.locationId(), principal.userId(),
                IdempotencyKey.of(idempotencyKey), body.productId(), body.unitId(), body.qty(), body.reason()));
        return created(posted);
    }

    /**
     * Undoes the adjustment or write-off {@code movementId} posted at {@code locationId}.
     *
     * @param principal      the signed-in user
     * @param idempotencyKey the request's key
     * @param locationId     the location
     * @param movementId     the movement to reverse
     * @param body           why
     * @return {@code 201} with the {@code REVERSAL} movement
     */
    @PostMapping("/locations/{locationId}/movements/{movementId}/reversal")
    @PreAuthorize("@authz.can('STOCK_ADJUST', #locationId)")
    public ResponseEntity<ApiResult<List<MovementRes>>> reverse(
            @AuthenticationPrincipal CrateoPrincipal principal,
            @RequestHeader(HEADER_IDEMPOTENCY_KEY) String idempotencyKey,
            @PathVariable UUID locationId,
            @PathVariable UUID movementId,
            @Valid @RequestBody ReversalReq body
    ) {
        PostedMovements posted = stockPostingService.reverse(new ReversalCommand(locationId, movementId,
                principal.userId(), IdempotencyKey.of(idempotencyKey), body.reason()));
        return created(posted);
    }

    /**
     * Builds the {@code 201} answer for {@code posted}, with costs only for a user who may see them.
     *
     * @param posted the posted movements
     * @return the response
     */
    private ResponseEntity<ApiResult<List<MovementRes>>> created(PostedMovements posted) {
        boolean showCost = costVisible();
        List<MovementRes> movements = posted.movements().stream()
                .map(movement -> MovementRes.from(movement, showCost))
                .toList();
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResult.of(movements));
    }

    /**
     * Converts one line of the request to a command line.
     *
     * @param line the request line
     * @return the command line
     */
    private static OpeningLine openingLine(OpeningLineReq line) {
        return new OpeningLine(line.productId(), line.unitId(), line.qty(), line.unitCost());
    }

    /**
     * Tells whether the signed-in user holds {@code COST_VIEW}.
     *
     * @return {@code true} when they may see costs
     */
    private boolean costVisible() {
        return authz.getObject().can(Permission.COST_VIEW);
    }
}
