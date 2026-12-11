package com.crateo.customer.core.adapter;

import static com.crateo.customer.core.constant.CustomerConstants.CUSTOMER_MODE_PROPERTY;
import static com.crateo.customer.core.constant.CustomerConstants.MODE_LOCAL;

import com.crateo.customer.api.CustomerApi;
import com.crateo.customer.api.dto.command.CreateBusinessCommand;
import com.crateo.customer.api.dto.result.CreateBusinessResult;
import com.crateo.customer.core.service.BusinessService;
import com.crateo.platform.contracts.tenant.TenantId;
import com.crateo.platform.core.tenant.TenantContext;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import org.springframework.validation.annotation.Validated;

/**
 * The in-process {@code CustomerApi}, active while {@code crateo.modules.customer.mode} is {@code local} (the
 * default). It enters the tenant scope each command needs, then hands the command to its service, which opens the
 * transaction.
 *
 * <p>{@code @Validated}: the constraints declared on {@code CustomerApi} are checked through the Spring proxy.
 */
@Component
@Validated
@ConditionalOnProperty(name = CUSTOMER_MODE_PROPERTY, havingValue = MODE_LOCAL, matchIfMissing = true)
public class LocalCustomerApi implements CustomerApi {

    private final BusinessService businessService;

    /**
     * Creates the adapter.
     *
     * @param businessService creates businesses
     */
    public LocalCustomerApi(BusinessService businessService) {
        this.businessService = businessService;
    }

    @Override
    public CreateBusinessResult createBusiness(CreateBusinessCommand command) {
        return TenantContext.callAs(TenantId.of(command.businessId()), () -> businessService.create(command));
    }
}
