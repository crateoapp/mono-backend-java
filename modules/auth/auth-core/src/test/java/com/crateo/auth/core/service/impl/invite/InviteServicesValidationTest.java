package com.crateo.auth.core.service.impl.invite;

import static com.crateo.auth.core.AuthTestFixtures.CLIENT_IP;
import static com.crateo.auth.core.AuthTestFixtures.EMAIL;
import static com.crateo.auth.core.AuthTestFixtures.FIRST_NAME;
import static com.crateo.auth.core.AuthTestFixtures.PASSWORD_HASH;
import static com.crateo.auth.core.AuthTestFixtures.identity;
import static com.crateo.verification.api.VerificationApiConstants.MAX_TOKEN_LENGTH;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;

import com.crateo.auth.core.dto.request.invite.AcceptInviteReq;
import com.crateo.auth.core.dto.request.role.RoleReq;
import com.crateo.auth.core.model.invite.AccountSetup;
import com.crateo.auth.core.model.invite.NewInvite;
import com.crateo.auth.core.model.invite.PendingInvite;
import com.crateo.auth.core.repo.InvitationRepo;
import com.crateo.auth.core.repo.InvitationRoleRepo;
import com.crateo.auth.core.service.invite.InviteAcceptService;
import com.crateo.auth.core.service.invite.InviteQueryService;
import com.crateo.auth.core.service.invite.InviteRecordService;
import com.crateo.auth.core.service.invite.InviteService;
import com.crateo.auth.core.service.security.RateLimitService;
import com.crateo.platform.contracts.id.Ids;
import jakarta.validation.ConstraintViolationException;
import java.util.List;
import java.util.UUID;
import org.apache.commons.lang3.StringUtils;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.boot.validation.autoconfigure.ValidationAutoConfiguration;

/**
 * Verifies the constraints on {@code InviteService}, {@code InviteRecordService}, {@code InviteAcceptService} and
 * {@code InviteQueryService} are enforced through the Spring proxy, before any collaborator is reached.
 */
class InviteServicesValidationTest {

    private static final String TOKEN = "invite-token";
    private static final String SPACE = " ";
    private static final char FILLER = 'x';

    private final RateLimitService rateLimitService = mock(RateLimitService.class);
    private final InvitationRepo invitationRepo = mock(InvitationRepo.class);
    private final InvitationRoleRepo invitationRoleRepo = mock(InvitationRoleRepo.class);
    private final PendingInvite invite = new PendingInvite(Ids.newId(), Ids.newId(), EMAIL);
    private final AccountSetup accountSetup = new AccountSetup(identity(), PASSWORD_HASH);
    private final UUID userId = Ids.newId();

    /**
     * Verifies {@code invite} refuses a missing invite and one with a role entry lacking its role, before the invite
     * limit is touched, and {@code revoke} refuses a missing revocation.
     */
    @Test
    @SuppressWarnings("DataFlowIssue")
    void inviteServiceRefusesInvalidArguments() {
        runner().run(context -> {
            InviteService inviteService = context.getBean(InviteService.class);

            assertRefused(() -> inviteService.invite(null));
            assertRefused(() -> inviteService.invite(roleless()));
            assertRefused(() -> inviteService.revoke(null));
            verifyNoInteractions(rateLimitService, invitationRepo);
        });
    }

    /**
     * Verifies {@code create} and the three accept writes refuse missing arguments before any write.
     */
    @Test
    @SuppressWarnings("DataFlowIssue")
    void recordServiceRefusesInvalidArguments() {
        runner().run(context -> {
            InviteRecordService inviteRecordService = context.getBean(InviteRecordService.class);

            assertRefused(() -> inviteRecordService.create(null));
            assertRefused(() -> inviteRecordService.create(roleless()));
            assertRefused(() -> inviteRecordService.acceptAsMember(null, userId));
            assertRefused(() -> inviteRecordService.acceptAsMember(invite, null));
            assertRefused(() -> inviteRecordService.acceptAsUnverifiedUser(null, invite, accountSetup));
            assertRefused(() -> inviteRecordService.acceptAsUnverifiedUser(userId, null, accountSetup));
            assertRefused(() -> inviteRecordService.acceptAsUnverifiedUser(userId, invite, null));
            assertRefused(() -> inviteRecordService.acceptAsNewUser(null, accountSetup));
            assertRefused(() -> inviteRecordService.acceptAsNewUser(invite, null));
            verifyNoInteractions(invitationRepo);
        });
    }

    /**
     * Verifies {@code inspect} refuses a blank or too-long token and a blank IP, and {@code accept} a missing or
     * tokenless request and a blank IP, before the rate limit is touched.
     */
    @Test
    @SuppressWarnings("DataFlowIssue")
    void acceptServiceRefusesInvalidArguments() {
        String tooLong = StringUtils.repeat(FILLER, MAX_TOKEN_LENGTH + 1);
        AcceptInviteReq request = new AcceptInviteReq(TOKEN, null, null, null, null);
        runner().run(context -> {
            InviteAcceptService inviteAcceptService = context.getBean(InviteAcceptService.class);

            assertRefused(() -> inviteAcceptService.inspect(SPACE, CLIENT_IP));
            assertRefused(() -> inviteAcceptService.inspect(tooLong, CLIENT_IP));
            assertRefused(() -> inviteAcceptService.inspect(TOKEN, SPACE));
            assertRefused(() -> inviteAcceptService.accept(null, CLIENT_IP));
            assertRefused(() -> inviteAcceptService.accept(new AcceptInviteReq(SPACE, null, null, null, null),
                    CLIENT_IP));
            assertRefused(() -> inviteAcceptService.accept(request, SPACE));
            verifyNoInteractions(rateLimitService);
        });
    }

    /**
     * Verifies the invite list refuses a missing query before any repo is reached.
     */
    @Test
    @SuppressWarnings("DataFlowIssue")
    void queryServiceRefusesMissingQuery() {
        runner().run(context -> {
            InviteQueryService inviteQueryService = context.getBean(InviteQueryService.class);

            assertRefused(() -> inviteQueryService.list(null));
            verifyNoInteractions(invitationRepo, invitationRoleRepo);
        });
    }

    /**
     * Builds a context with method validation and the four services, their collaborators mocked.
     *
     * @return the context runner
     */
    private ApplicationContextRunner runner() {
        return new ApplicationContextRunner()
                .withConfiguration(AutoConfigurations.of(ValidationAutoConfiguration.class))
                .withBean(InviteService.class, () -> new InviteServiceImpl(mock(), mock(), invitationRepo, mock(),
                        mock(), rateLimitService, mock(), mock(), mock()))
                .withBean(InviteRecordService.class, () -> new InviteRecordServiceImpl(mock(), mock(),
                        invitationRepo, mock(), mock(), mock()))
                .withBean(InviteAcceptService.class, () -> new InviteAcceptServiceImpl(mock(), mock(), invitationRepo,
                        mock(), mock(), rateLimitService, mock(), mock(), mock(), mock()))
                .withBean(InviteQueryService.class,
                        () -> new InviteQueryServiceImpl(invitationRepo, invitationRoleRepo));
    }

    /**
     * Builds an invite whose only role entry has a location but no role.
     *
     * @return the invite
     */
    @SuppressWarnings("DataFlowIssue")
    private static NewInvite roleless() {
        return new NewInvite(EMAIL, List.of(new RoleReq(Ids.newId(), null)), CLIENT_IP, Ids.newId(),
                FIRST_NAME, Ids.newId());
    }

    /**
     * Asserts that {@code call} is refused with a {@code ConstraintViolationException}.
     *
     * @param call the call
     */
    private static void assertRefused(ThrowingCallable call) {
        assertThatThrownBy(call).isInstanceOf(ConstraintViolationException.class);
    }
}
