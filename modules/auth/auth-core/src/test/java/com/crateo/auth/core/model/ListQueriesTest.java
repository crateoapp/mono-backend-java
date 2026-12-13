package com.crateo.auth.core.model;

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
 * Unit tests for {@code MemberListQuery} and {@code InviteListQuery}: a missing business or page request is refused,
 * and a missing status, meaning every status, is kept.
 */
class ListQueriesTest {

    private final UUID businessId = Ids.newId();
    private final CursorPageRequest pageRequest = CursorPageRequest.first();

    /**
     * Verifies {@code MemberListQuery} refuses a missing business or page request.
     */
    @Test
    @SuppressWarnings("DataFlowIssue")
    void memberQueryRefusesMissingParts() {
        assertValidationFailure(() -> new MemberListQuery(null, null, pageRequest),
                String.format(MSG_REQUIRED, FIELD_BUSINESS_ID));
        assertValidationFailure(() -> new MemberListQuery(businessId, null, null),
                String.format(MSG_REQUIRED, FIELD_PAGE_REQUEST));
    }

    /**
     * Verifies {@code InviteListQuery} refuses a missing business or page request.
     */
    @Test
    @SuppressWarnings("DataFlowIssue")
    void inviteQueryRefusesMissingParts() {
        assertValidationFailure(() -> new InviteListQuery(null, null, pageRequest),
                String.format(MSG_REQUIRED, FIELD_BUSINESS_ID));
        assertValidationFailure(() -> new InviteListQuery(businessId, null, null),
                String.format(MSG_REQUIRED, FIELD_PAGE_REQUEST));
    }

    /**
     * Verifies both queries accept a missing status.
     */
    @Test
    void statusMayBeMissing() {
        assertThat(new MemberListQuery(businessId, null, pageRequest).status()).isNull();
        assertThat(new InviteListQuery(businessId, null, pageRequest).status()).isNull();
    }
}
