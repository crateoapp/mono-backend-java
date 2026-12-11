package com.crateo.verification.core.repo;

import static com.crateo.verification.core.constant.VerificationConstants.VERIFICATION_CORE_PACKAGE;
import static com.crateo.verification.core.constant.VerificationConstants.VERIFICATION_MODULE;

import com.crateo.platform.test.persistence.ModuleDatabase;
import com.crateo.verification.core.entity.VerificationChallenge;
import java.util.List;

/**
 * The one verification {@code ModuleDatabase} every verification repository integration test shares, started on
 * first use.
 */
final class VerificationDatabase {

    private static final List<Class<?>> ENTITIES_CHILDREN_FIRST = List.of(VerificationChallenge.class);

    private static final ModuleDatabase INSTANCE =
            ModuleDatabase.start(VERIFICATION_MODULE, VERIFICATION_CORE_PACKAGE, ENTITIES_CHILDREN_FIRST);

    /**
     * Not instantiable.
     */
    private VerificationDatabase() {
    }

    /**
     * Returns the shared verification database, starting it on first use.
     *
     * @return the database
     */
    static ModuleDatabase get() {
        return INSTANCE;
    }
}
