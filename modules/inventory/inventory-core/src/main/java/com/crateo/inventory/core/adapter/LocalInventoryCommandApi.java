package com.crateo.inventory.core.adapter;

import static com.crateo.inventory.core.constant.InventoryConstants.INVENTORY_MODE_PROPERTY;
import static com.crateo.inventory.core.constant.InventoryConstants.MODE_LOCAL;

import com.crateo.inventory.api.InventoryCommandApi;
import com.crateo.inventory.api.dto.command.CreateDefaultLocationCommand;
import com.crateo.inventory.api.dto.result.CreateDefaultLocationResult;
import com.crateo.inventory.core.service.LocationService;
import com.crateo.platform.contracts.tenant.TenantId;
import com.crateo.platform.core.tenant.TenantContext;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import org.springframework.validation.annotation.Validated;

/**
 * The in-process {@code InventoryCommandApi}, active while {@code crateo.modules.inventory.mode} is {@code local}
 * (the default). It enters the tenant scope each command needs, then hands the command to its service, which opens
 * the transaction.
 *
 * <p>{@code @Validated}: the constraints declared on {@code InventoryCommandApi} are checked through the Spring proxy.
 */
@Component
@Validated
@ConditionalOnProperty(name = INVENTORY_MODE_PROPERTY, havingValue = MODE_LOCAL, matchIfMissing = true)
public class LocalInventoryCommandApi implements InventoryCommandApi {

    private final LocationService locationService;

    /**
     * Creates the adapter.
     *
     * @param locationService creates locations
     */
    public LocalInventoryCommandApi(LocationService locationService) {
        this.locationService = locationService;
    }

    @Override
    public CreateDefaultLocationResult createDefaultLocation(CreateDefaultLocationCommand command) {
        return TenantContext.callAs(TenantId.of(command.businessId()), () -> locationService.createDefault(command));
    }
}
