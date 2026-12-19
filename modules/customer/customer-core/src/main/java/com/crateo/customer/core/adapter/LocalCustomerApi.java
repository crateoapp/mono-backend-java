package com.crateo.customer.core.adapter;

import static com.crateo.customer.core.constant.CustomerConstants.CUSTOMER_MODE_PROPERTY;
import static com.crateo.platform.core.CoreConstants.MODE_LOCAL;

import com.crateo.customer.api.CustomerApi;
import com.crateo.customer.api.dto.command.CreateBusinessCommand;
import com.crateo.customer.api.dto.query.BusinessQuery;
import com.crateo.customer.api.dto.query.SuppliersQuery;
import com.crateo.customer.api.dto.result.BusinessResult;
import com.crateo.customer.api.dto.result.SuppliersResult;
import com.crateo.customer.core.service.BusinessService;
import com.crateo.customer.core.service.SupplierService;
import com.crateo.platform.contracts.tenant.TenantId;
import com.crateo.platform.core.tenant.TenantContext;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import org.springframework.validation.annotation.Validated;

/**
 * The in-process {@code CustomerApi}, active while {@code crateo.modules.customer.mode} is {@code local} (the
 * default). It enters the tenant scope each call needs, then hands the call to its service, which opens the
 * transaction.
 *
 * <p>{@code @Validated}: the constraints declared on {@code CustomerApi} are checked through the Spring proxy.
 */
@Component
@Validated
@ConditionalOnProperty(name = CUSTOMER_MODE_PROPERTY, havingValue = MODE_LOCAL, matchIfMissing = true)
public class LocalCustomerApi implements CustomerApi {

    private final BusinessService businessService;
    private final SupplierService supplierService;

    /**
     * Creates the adapter.
     *
     * @param businessService creates and reads businesses
     * @param supplierService looks suppliers up
     */
    public LocalCustomerApi(BusinessService businessService, SupplierService supplierService) {
        this.businessService = businessService;
        this.supplierService = supplierService;
    }

    @Override
    public BusinessResult getBusiness(BusinessQuery query) {
        return TenantContext.callAs(TenantId.of(query.businessId()), () -> businessService.get(query));
    }

    @Override
    public BusinessResult createBusiness(CreateBusinessCommand command) {
        return TenantContext.callAs(TenantId.of(command.businessId()), () -> businessService.create(command));
    }

    @Override
    public SuppliersResult findSuppliers(SuppliersQuery query) {
        return TenantContext.callAs(TenantId.of(query.businessId()), () -> supplierService.find(query));
    }
}
