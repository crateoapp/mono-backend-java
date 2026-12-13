package com.crateo.auth.core.model.member;

import static com.crateo.auth.core.AuthTestFixtures.EMAIL;
import static com.crateo.auth.core.AuthTestFixtures.FIRST_NAME;
import static com.crateo.auth.core.AuthTestFixtures.LAST_NAME;
import static com.crateo.auth.core.AuthTestFixtures.NOW;
import static com.crateo.auth.core.AuthTestFixtures.OTHER_NAMES;
import static com.crateo.auth.core.constant.member.MemberConstants.MEMBER_ROW_TO_STRING_FORMAT;
import static org.assertj.core.api.Assertions.assertThat;

import com.crateo.auth.core.enums.MembershipStatus;
import com.crateo.auth.core.util.Emails;
import com.crateo.platform.contracts.id.Ids;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@code MemberRow}: reading the stored status back, and a {@code toString} with the email masked and
 * the names left out.
 */
class MemberRowTest {

    private final UUID membershipId = Ids.newId();
    private final UUID userId = Ids.newId();
    private final MemberRow row = new MemberRow(membershipId, userId, FIRST_NAME, LAST_NAME, OTHER_NAMES, EMAIL,
            MembershipStatus.DEACTIVATED.name(), NOW);

    /**
     * Verifies {@code status} reads the stored name back as the {@code MembershipStatus}.
     */
    @Test
    void statusReadsStoredName() {
        assertThat(row.status()).isEqualTo(MembershipStatus.DEACTIVATED);
    }

    /**
     * Verifies {@code toString} shows the IDs, masked email, status and join time, never the address or names.
     */
    @Test
    void toStringMasksEmailAndLeavesOutNames() {
        assertThat(row.toString())
                .isEqualTo(String.format(MEMBER_ROW_TO_STRING_FORMAT, membershipId, userId, Emails.mask(EMAIL),
                        MembershipStatus.DEACTIVATED.name(), NOW))
                .doesNotContain(EMAIL, FIRST_NAME, LAST_NAME, OTHER_NAMES);
    }
}
