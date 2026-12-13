package com.crateo.auth.core.model.member;

import static com.crateo.auth.core.AuthTestFixtures.CLIENT_IP;
import static com.crateo.auth.core.AuthTestFixtures.assertValidationFailure;
import static com.crateo.auth.core.constant.member.MemberConstants.FIELD_CHANGED_BY;
import static com.crateo.auth.core.constant.member.MemberConstants.FIELD_STATUS;
import static com.crateo.auth.core.constant.member.MemberConstants.MEMBER_CHANGE_TO_STRING_FORMAT;
import static com.crateo.auth.core.constant.security.RateLimitConstants.FIELD_CLIENT_IP;
import static com.crateo.platform.contracts.Constants.FIELD_BUSINESS_ID;
import static com.crateo.platform.contracts.Constants.FIELD_USER_ID;
import static com.crateo.platform.contracts.Constants.MSG_BLANK;
import static com.crateo.platform.contracts.Constants.MSG_REQUIRED;
import static org.assertj.core.api.Assertions.assertThat;

import com.crateo.auth.core.enums.MembershipStatus;
import com.crateo.platform.contracts.id.Ids;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@code MemberChange}: the checks its constructor makes and the {@code toString} without the client
 * IP.
 */
class MemberChangeTest {

    private static final String BLANK = " ";
    private static final MembershipStatus STATUS = MembershipStatus.DEACTIVATED;

    private final UUID userId = Ids.newId();
    private final UUID changedBy = Ids.newId();
    private final UUID businessId = Ids.newId();

    /**
     * Verifies a missing member, status, caller or business, or a blank client IP, is refused.
     */
    @Test
    @SuppressWarnings("DataFlowIssue")
    void refusesMissingParts() {
        assertValidationFailure(() -> new MemberChange(null, STATUS, changedBy, businessId, CLIENT_IP),
                String.format(MSG_REQUIRED, FIELD_USER_ID));
        assertValidationFailure(() -> new MemberChange(userId, null, changedBy, businessId, CLIENT_IP),
                String.format(MSG_REQUIRED, FIELD_STATUS));
        assertValidationFailure(() -> new MemberChange(userId, STATUS, null, businessId, CLIENT_IP),
                String.format(MSG_REQUIRED, FIELD_CHANGED_BY));
        assertValidationFailure(() -> new MemberChange(userId, STATUS, changedBy, null, CLIENT_IP),
                String.format(MSG_REQUIRED, FIELD_BUSINESS_ID));
        assertValidationFailure(() -> new MemberChange(userId, STATUS, changedBy, businessId, BLANK),
                String.format(MSG_BLANK, FIELD_CLIENT_IP));
    }

    /**
     * Verifies {@code toString} shows the IDs and status and leaves out the client IP.
     */
    @Test
    void toStringLeavesOutIp() {
        MemberChange change = new MemberChange(userId, STATUS, changedBy, businessId, CLIENT_IP);

        assertThat(change.toString())
                .isEqualTo(String.format(MEMBER_CHANGE_TO_STRING_FORMAT, userId, STATUS, changedBy, businessId))
                .doesNotContain(CLIENT_IP);
    }
}
