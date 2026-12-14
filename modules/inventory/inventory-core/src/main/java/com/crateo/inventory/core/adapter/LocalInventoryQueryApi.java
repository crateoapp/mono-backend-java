package com.crateo.inventory.core.adapter;

import static com.crateo.inventory.core.constant.InventoryConstants.INVENTORY_MODE_PROPERTY;
import static com.crateo.platform.core.CoreConstants.MODE_LOCAL;

import com.crateo.inventory.api.InventoryQueryApi;
import com.crateo.inventory.api.dto.query.ActiveLocationsQuery;
import com.crateo.inventory.api.dto.result.FindActiveLocationsResult;
import com.crateo.inventory.core.service.location.LocationService;
import com.crateo.platform.contracts.tenant.TenantId;
import com.crateo.platform.core.tenant.TenantContext;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import org.springframework.validation.annotation.Validated;

/**
 * The in-process {@code InventoryQueryApi}, active while {@code crateo.modules.inventory.mode} is {@code local} (the
 * default). It enters the tenant scope each query needs, then hands the query to its service, which opens the
 * transaction.
 *
 * <p>{@code @Validated}: the constraints declared on {@code InventoryQueryApi} are checked through the Spring proxy.
 */
@Component
@Validated
@ConditionalOnProperty(name = INVENTORY_MODE_PROPERTY, havingValue = MODE_LOCAL, matchIfMissing = true)
public class LocalInventoryQueryApi implements InventoryQueryApi {

    private final LocationService locationService;

    /**
     * Creates the adapter.
     *
     * @param locationService reads locations
     */
    public LocalInventoryQueryApi(LocationService locationService) {
        this.locationService = locationService;
    }

    @Override
    public FindActiveLocationsResult findActiveLocations(ActiveLocationsQuery query) {
        return TenantContext.callAs(TenantId.of(query.businessId()), () -> locationService.findActive(query));
    }
}
