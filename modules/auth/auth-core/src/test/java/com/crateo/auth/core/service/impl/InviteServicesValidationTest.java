package com.crateo.auth.core.service.impl;

import static com.crateo.auth.core.AuthTestFixtures.CLIENT_IP;
import static com.crateo.auth.core.AuthTestFixtures.EMAIL;
import static com.crateo.auth.core.AuthTestFixtures.FIRST_NAME;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;

import com.crateo.auth.core.dto.request.InviteRoleReq;
import com.crateo.auth.core.model.NewInvite;
import com.crateo.auth.core.repo.InvitationRepo;
import com.crateo.auth.core.service.InviteRecordService;
import com.crateo.auth.core.service.InviteService;
import com.crateo.auth.core.service.RateLimitService;
import com.crateo.platform.contracts.id.Ids;
import jakarta.validation.ConstraintViolationException;
import java.util.List;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.boot.validation.autoconfigure.ValidationAutoConfiguration;

/**
 * Verifies the constraints on {@code InviteService} and {@code InviteRecordService} are enforced through the Spring
 * proxy, before any collaborator is reached: a missing invite, and a role entry with no role, which
 * {@code NewInvite}'s own checks leave to Bean Validation.
 */
class InviteServicesValidationTest {

    private final RateLimitService rateLimitService = mock(RateLimitService.class);
    private final InvitationRepo invitationRepo = mock(InvitationRepo.class);

    /**
     * Verifies {@code invite} refuses a missing invite and one with a role entry lacking its role, before the invite
     * limit is touched.
     */
    @Test
    @SuppressWarnings("DataFlowIssue")
    void inviteRefusesInvalidInvite() {
        runner().run(context -> {
            InviteService inviteService = context.getBean(InviteService.class);

            assertRefused(() -> inviteService.invite(null));
            assertRefused(() -> inviteService.invite(roleless()));
            verifyNoInteractions(rateLimitService);
        });
    }

    /**
     * Verifies {@code create} refuses a missing invite and one with a role entry lacking its role, before any write.
     */
    @Test
    @SuppressWarnings("DataFlowIssue")
    void createRefusesInvalidInvite() {
        runner().run(context -> {
            InviteRecordService inviteRecordService = context.getBean(InviteRecordService.class);

            assertRefused(() -> inviteRecordService.create(null));
            assertRefused(() -> inviteRecordService.create(roleless()));
            verifyNoInteractions(invitationRepo);
        });
    }

    /**
     * Builds a context with method validation and the two services, their collaborators mocked.
     *
     * @return the context runner
     */
    private ApplicationContextRunner runner() {
        return new ApplicationContextRunner()
                .withConfiguration(AutoConfigurations.of(ValidationAutoConfiguration.class))
                .withBean(InviteService.class, () -> new InviteServiceImpl(mock(), mock(), rateLimitService, mock(),
                        mock(), mock(), mock()))
                .withBean(InviteRecordService.class, () -> new InviteRecordServiceImpl(mock(), invitationRepo,
                        mock()));
    }

    /**
     * Builds an invite whose only role entry has a location but no role.
     *
     * @return the invite
     */
    @SuppressWarnings("DataFlowIssue")
    private static NewInvite roleless() {
        return new NewInvite(EMAIL, List.of(new InviteRoleReq(Ids.newId(), null)), CLIENT_IP, Ids.newId(),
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
