package com.crateo.inventory.core.adapter;

import static com.crateo.inventory.core.InventoryTestFixtures.createDefaultLocationCommand;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.crateo.inventory.api.dto.command.CreateDefaultLocationCommand;
import com.crateo.inventory.api.dto.result.CreateDefaultLocationResult;
import com.crateo.inventory.core.service.location.LocationService;
import com.crateo.platform.contracts.id.Ids;
import com.crateo.platform.contracts.tenant.TenantId;
import com.crateo.platform.core.tenant.TenantContext;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@code LocalInventoryCommandApi}: it runs the command in the business's tenant scope and refuses a
 * caller that already holds another scope.
 */
class LocalInventoryCommandApiTest {

    private final LocationService locationService = mock(LocationService.class);
    private final LocalInventoryCommandApi localInventoryCommandApi = new LocalInventoryCommandApi(locationService);

    /**
     * Verifies no test leaves a tenant scope on the thread.
     */
    @AfterEach
    void noScopeLeaks() {
        assertThat(TenantContext.isSystem()).isFalse();
        assertThat(TenantContext.currentIfPresent()).isEmpty();
    }

    /**
     * Verifies {@code createDefaultLocation} hands the command to the service inside the business's tenant scope and
     * returns the service's result.
     */
    @Test
    void createsLocationInTheBusinessScope() {
        CreateDefaultLocationCommand command = createDefaultLocationCommand();
        CreateDefaultLocationResult created = new CreateDefaultLocationResult(Ids.newId());
        Optional<TenantId> expectedScope = Optional.of(TenantId.of(command.businessId()));
        when(locationService.createDefault(command)).thenAnswer(invocation -> {
            assertThat(TenantContext.currentIfPresent()).isEqualTo(expectedScope);
            return created;
        });

        CreateDefaultLocationResult result = localInventoryCommandApi.createDefaultLocation(command);

        assertThat(result).isSameAs(created);
    }

    /**
     * Verifies a caller already in the same business's scope is joined rather than refused.
     */
    @Test
    void joinsTheSameTenantScope() {
        CreateDefaultLocationCommand command = createDefaultLocationCommand();
        CreateDefaultLocationResult created = new CreateDefaultLocationResult(Ids.newId());
        when(locationService.createDefault(command)).thenReturn(created);

        CreateDefaultLocationResult result = TenantContext.callAs(TenantId.of(command.businessId()),
                () -> localInventoryCommandApi.createDefaultLocation(command));

        assertThat(result).isSameAs(created);
    }

    /**
     * Verifies a caller holding another business's scope is refused before the service runs.
     */
    @Test
    void refusesAnotherTenantScope() {
        CreateDefaultLocationCommand command = createDefaultLocationCommand();
        TenantId otherBusiness = TenantId.of(Ids.newId());

        assertThatThrownBy(() -> TenantContext.runAs(otherBusiness,
                () -> localInventoryCommandApi.createDefaultLocation(command)))
                .isInstanceOf(IllegalStateException.class);
        verifyNoInteractions(locationService);
    }

    /**
     * Verifies a caller holding the system scope is refused before the service runs.
     */
    @Test
    void refusesTheSystemScope() {
        CreateDefaultLocationCommand command = createDefaultLocationCommand();

        assertThatThrownBy(() -> TenantContext.runAsSystem(
                () -> localInventoryCommandApi.createDefaultLocation(command)))
                .isInstanceOf(IllegalStateException.class);
        verifyNoInteractions(locationService);
    }
}
