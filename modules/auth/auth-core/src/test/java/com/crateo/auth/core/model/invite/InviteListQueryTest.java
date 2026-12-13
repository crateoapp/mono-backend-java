package com.crateo.auth.core.model.invite;

import static com.crateo.auth.core.AuthTestFixtures.assertValidationFailure;
import static com.crateo.platform.contracts.Constants.FIELD_BUSINESS_ID;
import static com.crateo.platform.contracts.Constants.MSG_REQUIRED;
import static com.crateo.platform.core.persistence.PersistenceConstants.FIELD_PAGE_REQUEST;
import static org.assertj.core.api.Assertions.assertThat;

import com.crateo.platform.contracts.id.Ids;
import com.crateo.platform.contracts.page.CursorPageRequest;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@code InviteListQuery}: a missing business or page request is refused, and a missing status, meaning
 * every status, is kept.
 */
class InviteListQueryTest {

    private final UUID businessId = Ids.newId();
    private final CursorPageRequest pageRequest = CursorPageRequest.first();

    /**
     * Verifies a missing business or page request is refused.
     */
    @Test
    @SuppressWarnings("DataFlowIssue")
    void refusesMissingParts() {
        assertValidationFailure(() -> new InviteListQuery(null, null, pageRequest),
                String.format(MSG_REQUIRED, FIELD_BUSINESS_ID));
        assertValidationFailure(() -> new InviteListQuery(businessId, null, null),
                String.format(MSG_REQUIRED, FIELD_PAGE_REQUEST));
    }

    /**
     * Verifies a missing status is accepted.
     */
    @Test
    void statusMayBeMissing() {
        assertThat(new InviteListQuery(businessId, null, pageRequest).status()).isNull();
    }
}
