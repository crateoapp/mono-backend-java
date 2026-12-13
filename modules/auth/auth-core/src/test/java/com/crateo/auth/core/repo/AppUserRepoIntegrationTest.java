package com.crateo.auth.core.repo;

import static com.crateo.auth.core.AuthTestFixtures.EMAIL;
import static com.crateo.auth.core.AuthTestFixtures.FIRST_NAME;
import static com.crateo.auth.core.AuthTestFixtures.LAST_NAME;
import static com.crateo.auth.core.AuthTestFixtures.NOW;
import static com.crateo.auth.core.AuthTestFixtures.OTHER_NAMES;
import static com.crateo.auth.core.AuthTestFixtures.PASSWORD_HASH;
import static com.crateo.auth.core.AuthTestFixtures.identity;
import static com.crateo.platform.core.persistence.PersistenceConstants.NO_ROWS_CHANGED;
import static com.crateo.platform.test.containers.ContainerConstants.INTEGRATION;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

import com.crateo.auth.core.entity.AppUser;
import com.crateo.auth.core.model.password.PasswordChange;
import com.crateo.auth.core.model.session.SessionUser;
import com.crateo.auth.core.model.user.AppUserModel;
import com.crateo.auth.core.model.user.UserIdentity;
import com.crateo.platform.contracts.id.Ids;
import com.crateo.platform.test.persistence.ModuleDatabase;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DuplicateKeyException;

/**
 * Runs {@code AppUserRepo}'s projections and updates against the real auth schema.
 */
@Tag(INTEGRATION)
class AppUserRepoIntegrationTest {

    private static final String OTHER_EMAIL = "someone.else@example.com";
    private static final String UNKNOWN_EMAIL = "nobody@example.com";
    private static final long NEW_USER_AUTH_VERSION = 0L;
    private static final int ONE_ROW = 1;
    private static final Duration STEP = Duration.ofSeconds(1);
    private static final String NEW_PASSWORD_HASH = "{argon2}$argon2id$v=19$m=7168,t=5,p=1$bmV3$bmV3aGFzaA";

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
     * {@code findByEmail} returns the id, hash, auth version, names and email of the matching user, and only that
     * user.
     */
    @Test
    void findByEmailProjectsTheMatchingUser() {
        UUID id = Ids.newId();
        moduleDatabase.persist(new AppUser(id, NOW, namedIdentity(), PASSWORD_HASH),
                new AppUser(Ids.newId(), NOW, identity(OTHER_EMAIL), PASSWORD_HASH));

        Optional<AppUserModel> found = moduleDatabase.inTransaction(() -> appUserRepo.findByEmail(EMAIL));

        assertThat(found).contains(new AppUserModel(id, PASSWORD_HASH, NEW_USER_AUTH_VERSION, FIRST_NAME, LAST_NAME,
                OTHER_NAMES, EMAIL, null));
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
     * {@code existsVerifiedByEmail} is true only for a registered email that is verified.
     */
    @Test
    void existsVerifiedByEmailMatchesOnlyVerifiedEmail() {
        UUID verified = Ids.newId();
        moduleDatabase.persist(new AppUser(verified, NOW, identity(EMAIL), PASSWORD_HASH),
                new AppUser(Ids.newId(), NOW, identity(OTHER_EMAIL), PASSWORD_HASH));
        moduleDatabase.inTransaction(() -> appUserRepo.markEmailVerified(verified, NOW));

        boolean verifiedEmail = moduleDatabase.inTransaction(() -> appUserRepo.existsVerifiedByEmail(EMAIL));
        boolean unverifiedEmail = moduleDatabase.inTransaction(() -> appUserRepo.existsVerifiedByEmail(OTHER_EMAIL));
        boolean unknownEmail = moduleDatabase.inTransaction(() -> appUserRepo.existsVerifiedByEmail(UNKNOWN_EMAIL));

        assertThat(verifiedEmail).isTrue();
        assertThat(unverifiedEmail).isFalse();
        assertThat(unknownEmail).isFalse();
    }

    /**
     * {@code replaceUnverified} replaces the names and hash of an unverified user, marks the email verified, raises
     * the authorization version and bumps the update time and version; a second call changes nothing.
     */
    @Test
    void replaceUnverifiedReplacesOnce() {
        UUID id = Ids.newId();
        moduleDatabase.persist(new AppUser(id, NOW, identity(EMAIL), PASSWORD_HASH));
        Instant later = NOW.plus(STEP);

        int first = moduleDatabase.inTransaction(() -> appUserRepo.replaceUnverified(later, id, LAST_NAME,
                FIRST_NAME, NEW_PASSWORD_HASH, OTHER_NAMES));
        int second = moduleDatabase.inTransaction(() -> appUserRepo.replaceUnverified(later.plus(STEP), id,
                LAST_NAME, FIRST_NAME, PASSWORD_HASH, null));

        assertThat(first).isEqualTo(ONE_ROW);
        assertThat(second).isEqualTo(NO_ROWS_CHANGED);
        AppUser user = moduleDatabase.inTransaction(() -> appUserRepo.findById(id).orElseThrow());
        assertThat(user.getPasswordHash()).isEqualTo(NEW_PASSWORD_HASH);
        assertThat(user.getOtherNames()).isEqualTo(OTHER_NAMES);
        assertThat(user.getAuthVersion()).isEqualTo(NEW_USER_AUTH_VERSION + 1);
        assertThat(user.getEmailVerifiedAt()).isEqualTo(later);
        assertThat(user.getUpdatedAt()).isEqualTo(later);
        assertThat(user.getVersion()).isOne();
    }

    /**
     * A second user with a registered email clashes on the unique email key as {@code DuplicateKeyException}, which
     * {@code InviteAcceptService} relies on to tell a clash from other integrity errors.
     */
    @Test
    void duplicateEmailClashesAsDuplicateKey() {
        moduleDatabase.persist(new AppUser(Ids.newId(), NOW, identity(EMAIL), PASSWORD_HASH));
        AppUser duplicate = new AppUser(Ids.newId(), NOW, identity(EMAIL), PASSWORD_HASH);

        assertThatExceptionOfType(DuplicateKeyException.class)
                .isThrownBy(() -> moduleDatabase.inTransaction(() -> appUserRepo.saveAndFlush(duplicate)));
    }

    /**
     * {@code findSessionUserById} returns the user's authorization version, names and email, and empty for an unknown
     * user.
     */
    @Test
    void findSessionUserByIdReadsVersionAndIdentity() {
        UUID id = Ids.newId();
        moduleDatabase.persist(new AppUser(id, NOW, namedIdentity(), PASSWORD_HASH));

        Optional<SessionUser> found = moduleDatabase.inTransaction(() -> appUserRepo.findSessionUserById(id));
        Optional<SessionUser> unknown =
                moduleDatabase.inTransaction(() -> appUserRepo.findSessionUserById(Ids.newId()));

        assertThat(found)
                .contains(new SessionUser(NEW_USER_AUTH_VERSION, FIRST_NAME, LAST_NAME, OTHER_NAMES, EMAIL));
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
                .contains(new AppUserModel(id, PASSWORD_HASH, NEW_USER_AUTH_VERSION, FIRST_NAME, LAST_NAME, null,
                        EMAIL, later));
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
     * {@code changePassword} stores the hash, raises the authorization version, marks an unverified email verified,
     * and bumps the update time and version; {@code findPasswordChangeById} then reads the email and new version.
     */
    @Test
    void changePasswordVerifiesUnverifiedEmail() {
        UUID id = Ids.newId();
        moduleDatabase.persist(new AppUser(id, NOW, identity(EMAIL), PASSWORD_HASH));
        Instant later = NOW.plus(STEP);

        int changed = moduleDatabase.inTransaction(() -> appUserRepo.changePassword(later, id, NEW_PASSWORD_HASH));

        assertThat(changed).isEqualTo(ONE_ROW);
        AppUser user = moduleDatabase.inTransaction(() -> appUserRepo.findById(id).orElseThrow());
        assertThat(user.getPasswordHash()).isEqualTo(NEW_PASSWORD_HASH);
        assertThat(user.getAuthVersion()).isEqualTo(NEW_USER_AUTH_VERSION + 1);
        assertThat(user.getEmailVerifiedAt()).isEqualTo(later);
        assertThat(user.getUpdatedAt()).isEqualTo(later);
        assertThat(user.getVersion()).isOne();
        assertThat(moduleDatabase.inTransaction(() -> appUserRepo.findPasswordChangeById(id)))
                .contains(new PasswordChange(EMAIL, NEW_USER_AUTH_VERSION + 1));
    }

    /**
     * {@code changePassword} keeps an earlier verification time and raises the version again on each change.
     */
    @Test
    void changePasswordKeepsEarlierVerification() {
        UUID id = Ids.newId();
        moduleDatabase.persist(new AppUser(id, NOW, identity(EMAIL), PASSWORD_HASH));
        moduleDatabase.inTransaction(() -> appUserRepo.markEmailVerified(id, NOW));
        Instant later = NOW.plus(STEP);

        moduleDatabase.inTransaction(() -> appUserRepo.changePassword(later, id, NEW_PASSWORD_HASH));
        moduleDatabase.inTransaction(() -> appUserRepo.changePassword(later.plus(STEP), id, PASSWORD_HASH));

        AppUser user = moduleDatabase.inTransaction(() -> appUserRepo.findById(id).orElseThrow());
        assertThat(user.getEmailVerifiedAt()).isEqualTo(NOW);
        assertThat(user.getAuthVersion()).isEqualTo(NEW_USER_AUTH_VERSION + 2);
        assertThat(user.getPasswordHash()).isEqualTo(PASSWORD_HASH);
    }

    /**
     * {@code raiseAuthVersion} raises the authorization version and bumps the update time and version;
     * {@code findAuthVersionById} then reads the new version.
     */
    @Test
    void raiseAuthVersionRaisesByOne() {
        UUID id = Ids.newId();
        moduleDatabase.persist(new AppUser(id, NOW, identity(EMAIL), PASSWORD_HASH));
        Instant later = NOW.plus(STEP);

        int changed = moduleDatabase.inTransaction(() -> appUserRepo.raiseAuthVersion(id, later));

        assertThat(changed).isEqualTo(ONE_ROW);
        AppUser user = moduleDatabase.inTransaction(() -> appUserRepo.findById(id).orElseThrow());
        assertThat(user.getAuthVersion()).isEqualTo(NEW_USER_AUTH_VERSION + 1);
        assertThat(user.getUpdatedAt()).isEqualTo(later);
        assertThat(user.getVersion()).isOne();
        assertThat(moduleDatabase.inTransaction(() -> appUserRepo.findAuthVersionById(id)))
                .contains(NEW_USER_AUTH_VERSION + 1);
    }

    /**
     * {@code raiseAuthVersion} changes nothing for an unknown user, and {@code findAuthVersionById} finds nothing.
     */
    @Test
    void raiseAuthVersionIgnoresUnknownUser() {
        UUID unknown = Ids.newId();

        int changed = moduleDatabase.inTransaction(() -> appUserRepo.raiseAuthVersion(unknown, NOW));

        assertThat(changed).isEqualTo(NO_ROWS_CHANGED);
        assertThat(moduleDatabase.inTransaction(() -> appUserRepo.findAuthVersionById(unknown))).isEmpty();
    }

    /**
     * {@code changePassword} changes nothing for an unknown user, and {@code findPasswordChangeById} finds nothing.
     */
    @Test
    void changePasswordIgnoresUnknownUser() {
        UUID unknown = Ids.newId();

        int changed = moduleDatabase.inTransaction(() -> appUserRepo.changePassword(NOW, unknown, PASSWORD_HASH));

        assertThat(changed).isEqualTo(NO_ROWS_CHANGED);
        assertThat(moduleDatabase.inTransaction(() -> appUserRepo.findPasswordChangeById(unknown))).isEmpty();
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

    /**
     * Returns {@code EMAIL}'s identity with other names, so the projections' {@code otherNames} is checked too.
     *
     * @return the identity
     */
    private static UserIdentity namedIdentity() {
        return new UserIdentity(FIRST_NAME, LAST_NAME, OTHER_NAMES, EMAIL);
    }
}
