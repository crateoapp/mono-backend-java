package com.crateo.auth.core.repo;

import static com.crateo.auth.core.constant.AuthConstants.AUTH_CORE_PACKAGE;
import static com.crateo.auth.core.constant.AuthConstants.AUTH_MODULE;

import com.crateo.auth.core.entity.AppUser;
import com.crateo.auth.core.entity.Invitation;
import com.crateo.auth.core.entity.InvitationRole;
import com.crateo.auth.core.entity.Membership;
import com.crateo.auth.core.entity.MembershipRole;
import com.crateo.auth.core.entity.RefreshToken;
import com.crateo.auth.core.entity.SecurityAuditEvent;
import com.crateo.auth.core.entity.SignUp;
import com.crateo.platform.test.persistence.ModuleDatabase;
import java.util.List;

/**
 * The one auth {@code ModuleDatabase} every auth repository integration test shares, started on first use.
 */
final class AuthDatabase {

    private static final List<Class<?>> ENTITIES_CHILDREN_FIRST = List.of(RefreshToken.class,
            SecurityAuditEvent.class, SignUp.class, InvitationRole.class, Invitation.class, MembershipRole.class,
            Membership.class, AppUser.class);

    private static final ModuleDatabase INSTANCE =
            ModuleDatabase.start(AUTH_MODULE, AUTH_CORE_PACKAGE, ENTITIES_CHILDREN_FIRST);

    /**
     * Not instantiable.
     */
    private AuthDatabase() {
    }

    /**
     * Returns the shared auth database, starting it on first use.
     *
     * @return the database
     */
    static ModuleDatabase get() {
        return INSTANCE;
    }
}
