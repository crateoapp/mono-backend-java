package com.crateo.customer.core.adapter;

import static com.crateo.customer.core.CustomerTestFixtures.BUSINESS_NAME;
import static com.crateo.customer.core.CustomerTestFixtures.SUPPLIER_NAME;
import static com.crateo.customer.core.CustomerTestFixtures.createBusinessCommand;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.crateo.customer.api.dto.command.CreateBusinessCommand;
import com.crateo.customer.api.dto.query.BusinessQuery;
import com.crateo.customer.api.dto.query.SuppliersQuery;
import com.crateo.customer.api.dto.result.BusinessResult;
import com.crateo.customer.api.dto.result.SupplierSummary;
import com.crateo.customer.api.dto.result.SuppliersResult;
import com.crateo.customer.core.service.BusinessService;
import com.crateo.customer.core.service.SupplierService;
import com.crateo.platform.contracts.id.Ids;
import com.crateo.platform.contracts.tenant.TenantId;
import com.crateo.platform.core.tenant.TenantContext;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@code LocalCustomerApi}: each call runs in the named business's tenant scope, and a caller that
 * already holds another scope is refused.
 */
class LocalCustomerApiTest {

    private final BusinessService businessService = mock(BusinessService.class);
    private final SupplierService supplierService = mock(SupplierService.class);
    private final LocalCustomerApi localCustomerApi = new LocalCustomerApi(businessService, supplierService);

    /**
     * Verifies no test leaves a tenant scope on the thread.
     */
    @AfterEach
    void noScopeLeaks() {
        assertThat(TenantContext.isSystem()).isFalse();
        assertThat(TenantContext.currentIfPresent()).isEmpty();
    }

    /**
     * Verifies {@code createBusiness} hands the command to the service inside the business's own tenant scope and
     * returns the service's result.
     */
    @Test
    void createsBusinessInItsTenantScope() {
        CreateBusinessCommand command = createBusinessCommand(BUSINESS_NAME);
        BusinessResult created = new BusinessResult(command.businessId(), BUSINESS_NAME);
        Optional<TenantId> expectedScope = Optional.of(TenantId.of(command.businessId()));
        when(businessService.create(command)).thenAnswer(invocation -> {
            assertThat(TenantContext.currentIfPresent()).isEqualTo(expectedScope);
            return created;
        });

        BusinessResult result = localCustomerApi.createBusiness(command);

        assertThat(result).isSameAs(created);
    }

    /**
     * Verifies a caller already in the same business's scope is joined rather than refused.
     */
    @Test
    void joinsTheSameTenantScope() {
        CreateBusinessCommand command = createBusinessCommand(BUSINESS_NAME);
        BusinessResult created = new BusinessResult(command.businessId(), BUSINESS_NAME);
        when(businessService.create(command)).thenReturn(created);

        BusinessResult result = TenantContext.callAs(TenantId.of(command.businessId()),
                () -> localCustomerApi.createBusiness(command));

        assertThat(result).isSameAs(created);
    }

    /**
     * Verifies a caller holding another business's scope is refused before the service runs.
     */
    @Test
    void refusesAnotherTenantScope() {
        CreateBusinessCommand command = createBusinessCommand(BUSINESS_NAME);
        TenantId otherBusiness = TenantId.of(Ids.newId());

        assertThatThrownBy(() -> TenantContext.runAs(otherBusiness, () -> localCustomerApi.createBusiness(command)))
                .isInstanceOf(IllegalStateException.class);
        verifyNoInteractions(businessService);
    }

    /**
     * Verifies a caller holding the system scope is refused before the service runs.
     */
    @Test
    void refusesTheSystemScope() {
        CreateBusinessCommand command = createBusinessCommand(BUSINESS_NAME);

        assertThatThrownBy(() -> TenantContext.runAsSystem(() -> localCustomerApi.createBusiness(command)))
                .isInstanceOf(IllegalStateException.class);
        verifyNoInteractions(businessService);
    }

    /**
     * Verifies {@code getBusiness} hands the query to the service inside the business's tenant scope and returns the
     * service's result.
     */
    @Test
    void getsBusinessInItsTenantScope() {
        BusinessQuery query = new BusinessQuery(Ids.newId());
        BusinessResult found = new BusinessResult(query.businessId(), BUSINESS_NAME);
        Optional<TenantId> expectedScope = Optional.of(TenantId.of(query.businessId()));
        when(businessService.get(query)).thenAnswer(invocation -> {
            assertThat(TenantContext.currentIfPresent()).isEqualTo(expectedScope);
            return found;
        });

        BusinessResult result = localCustomerApi.getBusiness(query);

        assertThat(result).isSameAs(found);
    }

    /**
     * Verifies {@code getBusiness} joins a caller already in the same business's scope.
     */
    @Test
    void getBusinessJoinsTheSameTenantScope() {
        BusinessQuery query = new BusinessQuery(Ids.newId());
        BusinessResult found = new BusinessResult(query.businessId(), BUSINESS_NAME);
        when(businessService.get(query)).thenReturn(found);

        BusinessResult result = TenantContext.callAs(TenantId.of(query.businessId()),
                () -> localCustomerApi.getBusiness(query));

        assertThat(result).isSameAs(found);
    }

    /**
     * Verifies {@code getBusiness} refuses a caller holding another business's scope before the service runs.
     */
    @Test
    void getBusinessRefusesAnotherTenantScope() {
        BusinessQuery query = new BusinessQuery(Ids.newId());
        TenantId otherBusiness = TenantId.of(Ids.newId());

        assertThatThrownBy(() -> TenantContext.runAs(otherBusiness, () -> localCustomerApi.getBusiness(query)))
                .isInstanceOf(IllegalStateException.class);
        verifyNoInteractions(businessService);
    }

    /**
     * Verifies {@code getBusiness} refuses a caller holding the system scope before the service runs.
     */
    @Test
    void getBusinessRefusesTheSystemScope() {
        BusinessQuery query = new BusinessQuery(Ids.newId());

        assertThatThrownBy(() -> TenantContext.runAsSystem(() -> localCustomerApi.getBusiness(query)))
                .isInstanceOf(IllegalStateException.class);
        verifyNoInteractions(businessService);
    }

    /**
     * Verifies {@code findSuppliers} hands the query to the service inside the business's tenant scope and returns
     * the service's result.
     */
    @Test
    void findsSuppliersInTheBusinessScope() {
        SuppliersQuery query = new SuppliersQuery(Ids.newId(), Set.of(Ids.newId()));
        SuppliersResult found = new SuppliersResult(List.of(new SupplierSummary(Ids.newId(), SUPPLIER_NAME, true)));
        Optional<TenantId> expectedScope = Optional.of(TenantId.of(query.businessId()));
        when(supplierService.find(query)).thenAnswer(invocation -> {
            assertThat(TenantContext.currentIfPresent()).isEqualTo(expectedScope);
            return found;
        });

        SuppliersResult result = localCustomerApi.findSuppliers(query);

        assertThat(result).isSameAs(found);
    }

    /**
     * Verifies {@code findSuppliers} by a caller holding another business's scope is refused before the service
     * runs.
     */
    @Test
    void findSuppliersRefusesAnotherTenantScope() {
        SuppliersQuery query = new SuppliersQuery(Ids.newId(), Set.of(Ids.newId()));
        TenantId otherBusiness = TenantId.of(Ids.newId());

        assertThatThrownBy(() -> TenantContext.runAs(otherBusiness, () -> localCustomerApi.findSuppliers(query)))
                .isInstanceOf(IllegalStateException.class);
        verifyNoInteractions(supplierService);
    }
}
