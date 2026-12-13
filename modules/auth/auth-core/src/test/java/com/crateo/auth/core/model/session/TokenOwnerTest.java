package com.crateo.auth.core.model.session;

import static com.crateo.auth.core.AuthTestFixtures.assertValidationFailure;
import static com.crateo.platform.contracts.Constants.FIELD_BUSINESS_ID;
import static com.crateo.platform.contracts.Constants.MSG_REQUIRED;
import static org.assertj.core.api.Assertions.assertThat;

import com.crateo.platform.contracts.id.Ids;
import com.crateo.platform.contracts.tenant.TenantId;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@code TokenOwner}'s constructor from a refresh-token row's columns.
 */
class TokenOwnerTest {

    /**
     * Verifies the column constructor wraps the business ID in a {@code TenantId}.
     */
    @Test
    void wrapsBusinessIdAsTenantId() {
        UUID userId = Ids.newId();
        UUID businessId = Ids.newId();

        TokenOwner owner = new TokenOwner(userId, businessId);

        assertThat(owner.userId()).isEqualTo(userId);
        assertThat(owner.tenantId()).isEqualTo(TenantId.of(businessId));
    }

    /**
     * Verifies a {@code null} business ID is rejected with {@code MSG_REQUIRED}.
     */
    @Test
    void rejectsNullBusinessId() {
        UUID userId = Ids.newId();
        UUID noBusiness = null;

        assertValidationFailure(() -> new TokenOwner(userId, noBusiness),
                String.format(MSG_REQUIRED, FIELD_BUSINESS_ID));
    }
}
