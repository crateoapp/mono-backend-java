package com.crateo.auth.core.repo;

import static com.crateo.auth.core.constant.AuditConstants.TABLE_SECURITY_AUDIT_EVENT;
import static com.crateo.auth.core.constant.AuthConstants.AUTH_CORE_PACKAGE;
import static com.crateo.auth.core.constant.AuthConstants.AUTH_MODULE;
import static com.crateo.auth.core.constant.TokenConstants.TABLE_REFRESH_TOKEN;
import static com.crateo.auth.core.constant.UserConstants.TABLE_APP_USER;
import static com.crateo.auth.core.constant.UserConstants.TABLE_MEMBERSHIP;
import static com.crateo.auth.core.constant.UserConstants.TABLE_MEMBERSHIP_ROLE;

import com.crateo.platform.test.persistence.ModuleDatabase;
import java.util.List;

/**
 * The one auth {@code ModuleDatabase} every auth repository integration test shares, started on first use.
 */
final class AuthDatabase {

    private static final List<String> TABLES_CHILDREN_FIRST = List.of(TABLE_REFRESH_TOKEN,
            TABLE_SECURITY_AUDIT_EVENT, TABLE_MEMBERSHIP_ROLE, TABLE_MEMBERSHIP, TABLE_APP_USER);

    private static final ModuleDatabase INSTANCE =
            ModuleDatabase.start(AUTH_MODULE, AUTH_CORE_PACKAGE, TABLES_CHILDREN_FIRST);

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
