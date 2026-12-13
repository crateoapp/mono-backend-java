package com.crateo.auth.core.service.impl;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;

import com.crateo.auth.core.repo.InvitationRepo;
import com.crateo.auth.core.repo.InvitationRoleRepo;
import com.crateo.auth.core.repo.MembershipRepo;
import com.crateo.auth.core.repo.MembershipRoleRepo;
import com.crateo.auth.core.service.InviteQueryService;
import com.crateo.auth.core.service.MemberQueryService;
import jakarta.validation.ConstraintViolationException;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.boot.validation.autoconfigure.ValidationAutoConfiguration;

/**
 * Verifies the constraints on {@code MemberQueryService} and {@code InviteQueryService} are enforced through the
 * Spring proxy, before any repo is reached.
 */
class QueryServicesValidationTest {

    private final MembershipRepo membershipRepo = mock(MembershipRepo.class);
    private final MembershipRoleRepo membershipRoleRepo = mock(MembershipRoleRepo.class);
    private final InvitationRepo invitationRepo = mock(InvitationRepo.class);
    private final InvitationRoleRepo invitationRoleRepo = mock(InvitationRoleRepo.class);

    /**
     * Verifies both lists refuse a missing query with {@code ConstraintViolationException}.
     */
    @Test
    @SuppressWarnings("DataFlowIssue")
    void listsRefuseMissingQuery() {
        new ApplicationContextRunner()
                .withConfiguration(AutoConfigurations.of(ValidationAutoConfiguration.class))
                .withBean(MemberQueryService.class,
                        () -> new MemberQueryServiceImpl(membershipRepo, membershipRoleRepo))
                .withBean(InviteQueryService.class,
                        () -> new InviteQueryServiceImpl(invitationRepo, invitationRoleRepo))
                .run(context -> {
                    MemberQueryService memberQueryService = context.getBean(MemberQueryService.class);
                    InviteQueryService inviteQueryService = context.getBean(InviteQueryService.class);

                    assertThatThrownBy(() -> memberQueryService.list(null))
                            .isInstanceOf(ConstraintViolationException.class);
                    assertThatThrownBy(() -> inviteQueryService.list(null))
                            .isInstanceOf(ConstraintViolationException.class);
                    verifyNoInteractions(membershipRepo, membershipRoleRepo, invitationRepo, invitationRoleRepo);
                });
    }
}
