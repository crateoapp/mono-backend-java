package com.crateo.auth.core.component;

import static com.crateo.auth.core.AuthTestFixtures.assertValidationFailure;
import static com.crateo.auth.core.constant.role.RoleConstants.DETAIL_BUSINESS_WIDE_ROLE_ALONE;
import static com.crateo.auth.core.constant.role.RoleConstants.DETAIL_DUPLICATE_LOCATION;
import static com.crateo.auth.core.constant.role.RoleConstants.DETAIL_LOCATION_REQUIRED;
import static com.crateo.auth.core.constant.role.RoleConstants.DETAIL_UNKNOWN_LOCATIONS;
import static org.assertj.core.api.Assertions.assertThatNoException;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.crateo.auth.core.dto.request.role.RoleReq;
import com.crateo.inventory.api.InventoryQueryApi;
import com.crateo.inventory.api.dto.query.ActiveLocationsQuery;
import com.crateo.inventory.api.dto.result.FindActiveLocationsResult;
import com.crateo.platform.contracts.id.Ids;
import com.crateo.platform.contracts.security.Role;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

/**
 * Unit tests for {@code RoleSetValidator} with InventoryModule mocked: each role rule, and the location check that
 * passes only when InventoryModule confirms exactly the requested locations.
 */
class RoleSetValidatorTest {

    private final InventoryQueryApi inventoryQueryApi = mock(InventoryQueryApi.class);
    private final RoleSetValidator roleSetValidator = new RoleSetValidator(inventoryQueryApi);

    private final UUID businessId = Ids.newId();
    private final UUID ikejaId = Ids.newId();
    private final UUID apapaId = Ids.newId();

    /**
     * Verifies roles at distinct locations pass the shape check.
     */
    @Test
    void acceptsRolesAtDistinctLocations() {
        assertThatNoException().isThrownBy(() -> roleSetValidator.requireValidShape(
                List.of(new RoleReq(ikejaId, Role.MANAGER), new RoleReq(apapaId, Role.SALES))));
    }

    /**
     * Verifies a business-wide role alone, with no location, passes the shape check.
     *
     * @param role the business-wide role
     */
    @ParameterizedTest
    @EnumSource(value = Role.class, names = {"OWNER", "ACCOUNTANT"})
    void acceptsBusinessWideRoleAlone(Role role) {
        assertThatNoException().isThrownBy(() -> roleSetValidator.requireValidShape(List.of(new RoleReq(null, role))));
    }

    /**
     * Verifies a business-wide role with a location is refused.
     */
    @Test
    void refusesBusinessWideRoleWithLocation() {
        assertValidationFailure(() -> roleSetValidator.requireValidShape(List.of(new RoleReq(ikejaId, Role.OWNER))),
                String.format(DETAIL_BUSINESS_WIDE_ROLE_ALONE, Role.OWNER));
    }

    /**
     * Verifies a business-wide role alongside another entry is refused.
     */
    @Test
    void refusesBusinessWideRoleWithOtherEntries() {
        List<RoleReq> roles = List.of(new RoleReq(ikejaId, Role.SALES), new RoleReq(null, Role.ACCOUNTANT));

        assertValidationFailure(() -> roleSetValidator.requireValidShape(roles),
                String.format(DETAIL_BUSINESS_WIDE_ROLE_ALONE, Role.ACCOUNTANT));
    }

    /**
     * Verifies a location-scoped role without a location is refused.
     */
    @Test
    void refusesLocationRoleWithoutLocation() {
        assertValidationFailure(() -> roleSetValidator.requireValidShape(List.of(new RoleReq(null, Role.MANAGER))),
                String.format(DETAIL_LOCATION_REQUIRED, Role.MANAGER));
    }

    /**
     * Verifies two entries at the same location are refused.
     */
    @Test
    void refusesDuplicateLocation() {
        List<RoleReq> roles = List.of(new RoleReq(ikejaId, Role.MANAGER), new RoleReq(ikejaId, Role.SALES));

        assertValidationFailure(() -> roleSetValidator.requireValidShape(roles), DETAIL_DUPLICATE_LOCATION);
    }

    /**
     * Verifies the location check asks InventoryModule about exactly the roles' locations and passes when it confirms
     * them all.
     */
    @Test
    void acceptsConfirmedLocations() {
        stubActive(ikejaId, apapaId);

        roleSetValidator.requireActiveLocations(
                List.of(new RoleReq(ikejaId, Role.MANAGER), new RoleReq(apapaId, Role.SALES)), businessId);

        verify(inventoryQueryApi).findActiveLocations(new ActiveLocationsQuery(businessId, Set.of(ikejaId, apapaId)));
    }

    /**
     * Verifies a business-wide role, which has no location, never asks InventoryModule.
     */
    @Test
    void skipsLocationCheckForBusinessWideRole() {
        roleSetValidator.requireActiveLocations(List.of(new RoleReq(null, Role.OWNER)), businessId);

        verifyNoInteractions(inventoryQueryApi);
    }

    /**
     * Verifies a location InventoryModule didn't confirm is refused.
     */
    @Test
    void refusesUnconfirmedLocation() {
        stubActive(ikejaId);
        List<RoleReq> roles = List.of(new RoleReq(ikejaId, Role.MANAGER), new RoleReq(apapaId, Role.SALES));

        assertValidationFailure(() -> roleSetValidator.requireActiveLocations(roles, businessId),
                DETAIL_UNKNOWN_LOCATIONS);
    }

    /**
     * Verifies an answer of the right size naming a different location is refused: the size alone doesn't pass it.
     */
    @Test
    void refusesAnswerWithSwappedLocation() {
        stubActive(ikejaId, Ids.newId());
        List<RoleReq> roles = List.of(new RoleReq(ikejaId, Role.MANAGER), new RoleReq(apapaId, Role.SALES));

        assertValidationFailure(() -> roleSetValidator.requireActiveLocations(roles, businessId),
                DETAIL_UNKNOWN_LOCATIONS);
    }

    /**
     * Verifies an answer holding an ID that wasn't asked for is refused, even though it contains every requested one.
     */
    @Test
    void refusesAnswerWithExtraLocation() {
        stubActive(ikejaId, apapaId);
        List<RoleReq> roles = List.of(new RoleReq(ikejaId, Role.MANAGER));

        assertValidationFailure(() -> roleSetValidator.requireActiveLocations(roles, businessId),
                DETAIL_UNKNOWN_LOCATIONS);
    }

    /**
     * Makes InventoryModule answer that {@code locationIds} are the business's active locations.
     *
     * @param locationIds the locations it confirms
     */
    private void stubActive(UUID... locationIds) {
        when(inventoryQueryApi.findActiveLocations(any(ActiveLocationsQuery.class)))
                .thenReturn(new FindActiveLocationsResult(Set.of(locationIds)));
    }
}
