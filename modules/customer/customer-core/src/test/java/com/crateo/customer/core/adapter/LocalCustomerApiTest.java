package com.crateo.customer.core.adapter;

import static com.crateo.customer.core.CustomerTestFixtures.BUSINESS_NAME;
import static com.crateo.customer.core.CustomerTestFixtures.createBusinessCommand;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.crateo.customer.api.dto.command.CreateBusinessCommand;
import com.crateo.customer.api.dto.result.CreateBusinessResult;
import com.crateo.customer.core.service.BusinessService;
import com.crateo.platform.contracts.id.Ids;
import com.crateo.platform.contracts.tenant.TenantId;
import com.crateo.platform.core.tenant.TenantContext;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@code LocalCustomerApi}: it runs the command in the new business's tenant scope and refuses a caller
 * that already holds another scope.
 */
class LocalCustomerApiTest {

    private final BusinessService businessService = mock(BusinessService.class);
    private final LocalCustomerApi localCustomerApi = new LocalCustomerApi(businessService);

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
        CreateBusinessResult created = new CreateBusinessResult(command.businessId());
        Optional<TenantId> expectedScope = Optional.of(TenantId.of(command.businessId()));
        when(businessService.create(command)).thenAnswer(invocation -> {
            assertThat(TenantContext.currentIfPresent()).isEqualTo(expectedScope);
            return created;
        });

        CreateBusinessResult result = localCustomerApi.createBusiness(command);

        assertThat(result).isSameAs(created);
    }

    /**
     * Verifies a caller already in the same business's scope is joined rather than refused.
     */
    @Test
    void joinsTheSameTenantScope() {
        CreateBusinessCommand command = createBusinessCommand(BUSINESS_NAME);
        CreateBusinessResult created = new CreateBusinessResult(command.businessId());
        when(businessService.create(command)).thenReturn(created);

        CreateBusinessResult result = TenantContext.callAs(TenantId.of(command.businessId()),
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
}
