package com.crateo.auth.core.service.impl;

import static com.crateo.auth.core.AuthTestFixtures.properties;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;

import com.crateo.auth.core.component.AuthVersionStore;
import com.crateo.auth.core.repo.MembershipRepo;
import com.crateo.auth.core.service.MemberRecordService;
import com.crateo.auth.core.service.MemberService;
import com.crateo.platform.contracts.id.Ids;
import com.crateo.platform.core.cache.CachingTemplateService;
import jakarta.validation.ConstraintViolationException;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.boot.validation.autoconfigure.ValidationAutoConfiguration;

/**
 * Verifies the constraints on {@code MemberService}, {@code MemberRecordService} and {@code AuthVersionStore} are
 * enforced through the Spring proxy, before any collaborator is reached.
 */
class MemberServicesValidationTest {

    private static final long NEGATIVE_VERSION = -1L;

    private final MembershipRepo membershipRepo = mock(MembershipRepo.class);
    private final MemberRecordService memberRecordService = mock(MemberRecordService.class);
    private final CachingTemplateService cachingTemplateService = mock(CachingTemplateService.class);

    /**
     * Verifies {@code changeStatus}, {@code deactivate} and {@code reactivate} refuse a missing change.
     */
    @Test
    @SuppressWarnings("DataFlowIssue")
    void servicesRefuseMissingChange() {
        runner().run(context -> {
            MemberService memberService = context.getBean(MemberService.class);
            MemberRecordService proxiedMemberRecordService = context.getBean(MemberRecordService.class);

            assertRefused(() -> memberService.changeStatus(null));
            assertRefused(() -> proxiedMemberRecordService.deactivate(null));
            assertRefused(() -> proxiedMemberRecordService.reactivate(null));
            verifyNoInteractions(memberRecordService, membershipRepo);
        });
    }

    /**
     * Verifies {@code raise} refuses a missing user and a negative version before Redis is reached.
     */
    @Test
    @SuppressWarnings("DataFlowIssue")
    void storeRefusesInvalidArguments() {
        runner().run(context -> {
            AuthVersionStore authVersionStore = context.getBean(AuthVersionStore.class);

            assertRefused(() -> authVersionStore.raise(null, 0L));
            assertRefused(() -> authVersionStore.raise(Ids.newId(), NEGATIVE_VERSION));
            verifyNoInteractions(cachingTemplateService);
        });
    }

    /**
     * Builds a context with method validation, the two services and the store, their collaborators mocked.
     *
     * @return the context runner
     */
    private ApplicationContextRunner runner() {
        return new ApplicationContextRunner()
                .withConfiguration(AutoConfigurations.of(ValidationAutoConfiguration.class))
                .withBean(MemberService.class,
                        () -> new MemberServiceImpl(mock(), mock(), memberRecordService, mock()))
                .withBean(MemberRecordService.class,
                        () -> new MemberRecordServiceImpl(mock(), mock(), membershipRepo))
                .withBean(AuthVersionStore.class, () -> new AuthVersionStore(properties(), cachingTemplateService));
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
