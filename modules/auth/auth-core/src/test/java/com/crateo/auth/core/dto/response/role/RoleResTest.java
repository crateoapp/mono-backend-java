package com.crateo.auth.core.dto.response.role;

import static com.crateo.auth.core.constant.user.UserConstants.ALL_LOCATIONS_ID;
import static org.assertj.core.api.Assertions.assertThat;

import com.crateo.platform.contracts.id.Ids;
import com.crateo.platform.contracts.security.Role;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@code RoleRes}: the all-locations ID shown as no location.
 */
class RoleResTest {

    /**
     * Verifies {@code RoleRes.of} shows the all-locations ID as no location and keeps any other location.
     */
    @Test
    void roleShowsAllLocationsAsNull() {
        UUID locationId = Ids.newId();

        assertThat(RoleRes.of(ALL_LOCATIONS_ID, Role.OWNER)).isEqualTo(new RoleRes(null, Role.OWNER));
        assertThat(RoleRes.of(locationId, Role.SALES)).isEqualTo(new RoleRes(locationId, Role.SALES));
    }
}
