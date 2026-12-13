package com.crateo.auth.core.component;

import static com.crateo.auth.core.constant.role.RoleConstants.BUSINESS_WIDE_ROLES;
import static com.crateo.auth.core.constant.role.RoleConstants.DETAIL_BUSINESS_WIDE_ROLE_ALONE;
import static com.crateo.auth.core.constant.role.RoleConstants.DETAIL_DUPLICATE_LOCATION;
import static com.crateo.auth.core.constant.role.RoleConstants.DETAIL_LOCATION_REQUIRED;
import static com.crateo.auth.core.constant.role.RoleConstants.DETAIL_UNKNOWN_LOCATIONS;

import com.crateo.auth.core.dto.request.role.RoleReq;
import com.crateo.inventory.api.InventoryQueryApi;
import com.crateo.inventory.api.dto.query.ActiveLocationsQuery;
import com.crateo.platform.contracts.error.CommonErrorCode;
import com.crateo.platform.contracts.error.CrateoException;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.apache.commons.collections4.CollectionUtils;
import org.springframework.stereotype.Component;
import org.springframework.validation.annotation.Validated;

/**
 * Checks a role set, as an invite gives or a member is given: its shape, and that its locations are the business's
 * active ones.
 */
@Component
@Validated
public class RoleSetValidator {

    private final InventoryQueryApi inventoryQueryApi;

    /**
     * Creates the validator.
     *
     * @param inventoryQueryApi checks the locations belong to the business and are active
     */
    public RoleSetValidator(InventoryQueryApi inventoryQueryApi) {
        this.inventoryQueryApi = inventoryQueryApi;
    }

    /**
     * Checks {@code roles} in one pass: {@code OWNER} or {@code ACCOUNTANT} must be the only entry, with no location;
     * every other role needs a location, and no location may appear twice. O(n) in the entries.
     *
     * @param roles the role set
     * @throws ConstraintViolationException when {@code roles} is null, empty or holds a null entry
     * @throws CrateoException              with {@code COMMON_VALIDATION_FAILED} naming the first broken rule
     */
    public void requireValidShape(@NotEmpty List<@NotNull RoleReq> roles) {
        Set<UUID> seen = new HashSet<>();
        for (RoleReq role : roles) {
            if (BUSINESS_WIDE_ROLES.contains(role.role())) {
                if (roles.size() > 1 || Objects.nonNull(role.locationId())) {
                    throw invalid(String.format(DETAIL_BUSINESS_WIDE_ROLE_ALONE, role.role()));
                }
            } else if (Objects.isNull(role.locationId())) {
                throw invalid(String.format(DETAIL_LOCATION_REQUIRED, role.role()));
            } else if (!seen.add(role.locationId())) {
                throw invalid(DETAIL_DUPLICATE_LOCATION);
            }
        }
    }

    /**
     * Asks InventoryModule which of the roles' locations are active locations of {@code businessId}, and refuses
     * unless the answer is exactly those locations. Asks nothing for a business-wide role, which has no location. The
     * refusal never says which location failed or why, so another business's location IDs can't be probed.
     *
     * @param roles      the role set, already checked by {@code requireValidShape}
     * @param businessId the business
     * @throws ConstraintViolationException when an argument is null or {@code roles} is empty or holds a null entry
     * @throws CrateoException              with {@code COMMON_VALIDATION_FAILED} when a location is unknown, inactive
     *                                      or another business's
     */
    public void requireActiveLocations(@NotEmpty List<@NotNull RoleReq> roles, @NotNull UUID businessId) {
        Set<UUID> locationIds = roles.stream()
                .map(RoleReq::locationId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        if (CollectionUtils.isEmpty(locationIds)) {
            return;
        }
        Set<UUID> active = inventoryQueryApi.findActiveLocations(new ActiveLocationsQuery(businessId, locationIds))
                .locationIds();
        if (active.size() != locationIds.size() || !active.containsAll(locationIds)) {
            throw invalid(DETAIL_UNKNOWN_LOCATIONS);
        }
    }

    /**
     * Builds the {@code COMMON_VALIDATION_FAILED} error for {@code detail}.
     *
     * @param detail the client-visible message
     * @return the exception to throw
     */
    private static CrateoException invalid(String detail) {
        return new CrateoException(CommonErrorCode.VALIDATION_FAILED, detail);
    }
}
