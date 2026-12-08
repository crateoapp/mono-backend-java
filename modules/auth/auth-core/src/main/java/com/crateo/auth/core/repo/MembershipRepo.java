package com.crateo.auth.core.repo;

import static com.crateo.auth.core.constant.UserConstants.PARAM_BUSINESS_ID;
import static com.crateo.auth.core.constant.UserConstants.PARAM_STATUS;
import static com.crateo.auth.core.constant.UserConstants.PARAM_USER_ID;
import static com.crateo.auth.core.constant.UserConstants.QUERY_BUSINESS_GRANTS;
import static com.crateo.auth.core.constant.UserConstants.QUERY_GRANTS;

import com.crateo.auth.core.entity.Membership;
import com.crateo.auth.core.model.MembershipGrant;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/**
 * Reads and writes {@code Membership} rows in {@code crateo_auth}. Statuses are passed as the stored
 * {@code MembershipStatus} name.
 */
public interface MembershipRepo extends JpaRepository<Membership, UUID> {

    /**
     * Returns every role of {@code userId}'s memberships in {@code status}, across businesses, in one query along the
     * {@code ix_membership_user_status} index. Runs in a system scope: sign-in knows no tenant yet.
     *
     * @param userId the user
     * @param status the {@code MembershipStatus} name
     * @return the roles, empty when the user has no such membership
     */
    @Query(QUERY_GRANTS)
    List<MembershipGrant> findGrants(@Param(PARAM_USER_ID) UUID userId, @Param(PARAM_STATUS) String status);

    /**
     * Returns every role of {@code userId}'s membership in {@code businessId}, when it is in {@code status}.
     *
     * @param userId     the user
     * @param businessId the business
     * @param status     the {@code MembershipStatus} name
     * @return the roles, empty when there is no such membership
     */
    @Query(QUERY_BUSINESS_GRANTS)
    List<MembershipGrant> findGrants(@Param(PARAM_USER_ID) UUID userId, @Param(PARAM_BUSINESS_ID) UUID businessId,
                                     @Param(PARAM_STATUS) String status);
}
