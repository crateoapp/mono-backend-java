package com.crateo.inventory.core.adapter;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.crateo.inventory.api.dto.query.ActiveLocationsQuery;
import com.crateo.inventory.api.dto.query.ProductsQuery;
import com.crateo.inventory.api.dto.result.FindActiveLocationsResult;
import com.crateo.inventory.api.dto.result.FindProductsResult;
import java.util.List;
import com.crateo.inventory.core.service.location.LocationService;
import com.crateo.inventory.core.service.product.ProductService;
import com.crateo.platform.contracts.id.Ids;
import com.crateo.platform.contracts.tenant.TenantId;
import com.crateo.platform.core.tenant.TenantContext;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@code LocalInventoryQueryApi}: it runs the query in the business's tenant scope and refuses a
 * caller that already holds another scope.
 */
class LocalInventoryQueryApiTest {

    private final LocationService locationService = mock(LocationService.class);
    private final ProductService productService = mock(ProductService.class);
    private final LocalInventoryQueryApi localInventoryQueryApi = new LocalInventoryQueryApi(locationService,
            productService);

    /**
     * Verifies no test leaves a tenant scope on the thread.
     */
    @AfterEach
    void noScopeLeaks() {
        assertThat(TenantContext.isSystem()).isFalse();
        assertThat(TenantContext.currentIfPresent()).isEmpty();
    }

    /**
     * Verifies {@code findActiveLocations} hands the query to the service inside the business's tenant scope and
     * returns the service's result.
     */
    @Test
    void findsLocationsInTheBusinessScope() {
        ActiveLocationsQuery query = query();
        FindActiveLocationsResult found = new FindActiveLocationsResult(query.locationIds());
        Optional<TenantId> expectedScope = Optional.of(TenantId.of(query.businessId()));
        when(locationService.findActive(query)).thenAnswer(invocation -> {
            assertThat(TenantContext.currentIfPresent()).isEqualTo(expectedScope);
            return found;
        });

        FindActiveLocationsResult result = localInventoryQueryApi.findActiveLocations(query);

        assertThat(result).isSameAs(found);
    }

    /**
     * Verifies a caller already in the same business's scope is joined rather than refused.
     */
    @Test
    void joinsTheSameTenantScope() {
        ActiveLocationsQuery query = query();
        FindActiveLocationsResult found = new FindActiveLocationsResult(query.locationIds());
        when(locationService.findActive(query)).thenReturn(found);

        FindActiveLocationsResult result = TenantContext.callAs(TenantId.of(query.businessId()),
                () -> localInventoryQueryApi.findActiveLocations(query));

        assertThat(result).isSameAs(found);
    }

    /**
     * Verifies a caller holding another business's scope is refused before the service runs.
     */
    @Test
    void refusesAnotherTenantScope() {
        ActiveLocationsQuery query = query();
        TenantId otherBusiness = TenantId.of(Ids.newId());

        assertThatThrownBy(() -> TenantContext.runAs(otherBusiness,
                () -> localInventoryQueryApi.findActiveLocations(query))).isInstanceOf(IllegalStateException.class);
        verifyNoInteractions(locationService);
    }

    /**
     * Verifies a caller holding the system scope is refused before the service runs.
     */
    @Test
    void refusesTheSystemScope() {
        ActiveLocationsQuery query = query();

        assertThatThrownBy(() -> TenantContext.runAsSystem(() -> localInventoryQueryApi.findActiveLocations(query)))
                .isInstanceOf(IllegalStateException.class);
        verifyNoInteractions(locationService);
    }

    /**
     * Verifies {@code findProducts} hands the query to the service inside the business's tenant scope and returns
     * its result.
     */
    @Test
    void findsProductsInTheBusinessScope() {
        ProductsQuery query = new ProductsQuery(Ids.newId(), Set.of(Ids.newId()));
        FindProductsResult found = new FindProductsResult(List.of());
        Optional<TenantId> expectedScope = Optional.of(TenantId.of(query.businessId()));
        when(productService.find(query)).thenAnswer(invocation -> {
            assertThat(TenantContext.currentIfPresent()).isEqualTo(expectedScope);
            return found;
        });

        assertThat(localInventoryQueryApi.findProducts(query)).isSameAs(found);
    }

    /**
     * Verifies {@code findProducts} refuses a caller holding another business's scope before the service runs.
     */
    @Test
    void refusesAnotherTenantScopeForProducts() {
        ProductsQuery query = new ProductsQuery(Ids.newId(), Set.of(Ids.newId()));

        assertThatThrownBy(() -> TenantContext.runAs(TenantId.of(Ids.newId()),
                () -> localInventoryQueryApi.findProducts(query))).isInstanceOf(IllegalStateException.class);
        verifyNoInteractions(productService);
    }

    /**
     * Builds a query for one fresh location of a fresh business.
     *
     * @return the query
     */
    private static ActiveLocationsQuery query() {
        return new ActiveLocationsQuery(Ids.newId(), Set.of(Ids.newId()));
    }
}
