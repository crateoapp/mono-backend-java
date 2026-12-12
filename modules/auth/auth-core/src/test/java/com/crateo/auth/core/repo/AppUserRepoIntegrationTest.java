package com.crateo.auth.core.repo;

import static com.crateo.auth.core.AuthTestFixtures.EMAIL;
import static com.crateo.auth.core.AuthTestFixtures.FIRST_NAME;
import static com.crateo.auth.core.AuthTestFixtures.NOW;
import static com.crateo.auth.core.AuthTestFixtures.PASSWORD_HASH;
import static com.crateo.auth.core.AuthTestFixtures.identity;
import static com.crateo.platform.core.persistence.PersistenceConstants.NO_ROWS_CHANGED;
import static com.crateo.platform.test.containers.ContainerConstants.INTEGRATION;
import static org.assertj.core.api.Assertions.assertThat;

import com.crateo.auth.core.entity.AppUser;
import com.crateo.auth.core.model.AppUserModel;
import com.crateo.platform.contracts.id.Ids;
import com.crateo.platform.test.persistence.ModuleDatabase;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/**
 * Runs {@code AppUserRepo}'s projections against the real auth schema.
 */
@Tag(INTEGRATION)
class AppUserRepoIntegrationTest {

    private static final String OTHER_EMAIL = "someone.else@example.com";
    private static final long NEW_USER_AUTH_VERSION = 0L;
    private static final int ONE_ROW = 1;
    private static final Duration STEP = Duration.ofSeconds(1);

    private final ModuleDatabase moduleDatabase = AuthDatabase.get();
    private final AppUserRepo appUserRepo = moduleDatabase.repository(AppUserRepo.class);

    /**
     * Empties the auth tables, so each test starts from a known state.
     */
    @BeforeEach
    void emptyTables() {
        moduleDatabase.deleteAll();
    }

    /**
     * {@code findByEmail} returns the id, hash and auth version of the matching user, and only that user.
     */
    @Test
    void findByEmailProjectsTheMatchingUser() {
        UUID id = Ids.newId();
        moduleDatabase.persist(new AppUser(id, NOW, identity(EMAIL), PASSWORD_HASH),
                new AppUser(Ids.newId(), NOW, identity(OTHER_EMAIL), PASSWORD_HASH));

        Optional<AppUserModel> found = moduleDatabase.inTransaction(() -> appUserRepo.findByEmail(EMAIL));

        assertThat(found).contains(new AppUserModel(id, PASSWORD_HASH, NEW_USER_AUTH_VERSION, FIRST_NAME, null));
    }

    /**
     * {@code findByEmail} returns empty for an email nobody registered.
     */
    @Test
    void findByEmailIsEmptyForUnknownEmail() {
        moduleDatabase.persist(new AppUser(Ids.newId(), NOW, identity(OTHER_EMAIL), PASSWORD_HASH));

        Optional<AppUserModel> found = moduleDatabase.inTransaction(() -> appUserRepo.findByEmail(EMAIL));

        assertThat(found).isEmpty();
    }

    /**
     * {@code existsByEmail} is true for a registered email and false for one nobody registered.
     */
    @Test
    void existsByEmailMatchesOnlyRegisteredEmail() {
        moduleDatabase.persist(new AppUser(Ids.newId(), NOW, identity(EMAIL), PASSWORD_HASH));

        boolean registered = moduleDatabase.inTransaction(() -> appUserRepo.existsByEmail(EMAIL));
        boolean unknown = moduleDatabase.inTransaction(() -> appUserRepo.existsByEmail(OTHER_EMAIL));

        assertThat(registered).isTrue();
        assertThat(unknown).isFalse();
    }

    /**
     * {@code findAuthVersionById} returns the user's authorization version, and empty for an unknown user.
     */
    @Test
    void findAuthVersionByIdReadsVersion() {
        UUID id = Ids.newId();
        moduleDatabase.persist(new AppUser(id, NOW, identity(EMAIL), PASSWORD_HASH));

        Optional<Long> found = moduleDatabase.inTransaction(() -> appUserRepo.findAuthVersionById(id));
        Optional<Long> unknown = moduleDatabase.inTransaction(() -> appUserRepo.findAuthVersionById(Ids.newId()));

        assertThat(found).contains(NEW_USER_AUTH_VERSION);
        assertThat(unknown).isEmpty();
    }

    /**
     * {@code markEmailVerified} dates the email, bumps the update time and version once, and changes nothing on a
     * second call; {@code findByEmail} then projects the verification time.
     */
    @Test
    void markEmailVerifiedDatesEmailOnce() {
        UUID id = Ids.newId();
        moduleDatabase.persist(new AppUser(id, NOW, identity(EMAIL), PASSWORD_HASH));
        Instant later = NOW.plus(STEP);

        int first = moduleDatabase.inTransaction(() -> appUserRepo.markEmailVerified(id, later));
        int second = moduleDatabase.inTransaction(() -> appUserRepo.markEmailVerified(id, later.plus(STEP)));

        assertThat(first).isEqualTo(ONE_ROW);
        assertThat(second).isEqualTo(NO_ROWS_CHANGED);
        AppUser user = moduleDatabase.inTransaction(() -> appUserRepo.findById(id).orElseThrow());
        assertThat(user.getEmailVerifiedAt()).isEqualTo(later);
        assertThat(user.getUpdatedAt()).isEqualTo(later);
        assertThat(user.getVersion()).isOne();
        assertThat(moduleDatabase.inTransaction(() -> appUserRepo.findByEmail(EMAIL)))
                .contains(new AppUserModel(id, PASSWORD_HASH, NEW_USER_AUTH_VERSION, FIRST_NAME, later));
    }

    /**
     * {@code markEmailVerified} changes nothing for an unknown user.
     */
    @Test
    void markEmailVerifiedIgnoresUnknownUser() {
        int changed = moduleDatabase.inTransaction(() -> appUserRepo.markEmailVerified(Ids.newId(), NOW));

        assertThat(changed).isEqualTo(NO_ROWS_CHANGED);
    }

    /**
     * The saved row reads back through the entity with every column as written.
     */
    @Test
    void savedUserReadsBack() {
        UUID id = Ids.newId();
        moduleDatabase.persist(new AppUser(id, NOW, identity(EMAIL), PASSWORD_HASH));

        AppUser user = moduleDatabase.inTransaction(() -> appUserRepo.findById(id).orElseThrow());

        assertThat(user.getId()).isEqualTo(id);
        assertThat(user.getEmail()).isEqualTo(EMAIL);
        assertThat(user.getPasswordHash()).isEqualTo(PASSWORD_HASH);
        assertThat(user.getAuthVersion()).isEqualTo(NEW_USER_AUTH_VERSION);
        assertThat(user.getCreatedAt()).isEqualTo(NOW);
        assertThat(user.getUpdatedAt()).isEqualTo(NOW);
        assertThat(user.getVersion()).isZero();
    }
}
