package com.crateo.auth.core.service.impl.member;

import static com.crateo.auth.core.AuthTestFixtures.CLIENT_IP;
import static com.crateo.auth.core.AuthTestFixtures.properties;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;

import com.crateo.auth.core.component.AuthVersionStore;
import com.crateo.auth.core.component.RoleSetValidator;
import com.crateo.auth.core.dto.request.role.RoleReq;
import com.crateo.auth.core.model.member.MemberRolesChange;
import com.crateo.auth.core.repo.MembershipRepo;
import com.crateo.auth.core.repo.MembershipRoleRepo;
import com.crateo.auth.core.service.member.MemberQueryService;
import com.crateo.auth.core.service.member.MemberRecordService;
import com.crateo.auth.core.service.member.MemberService;
import com.crateo.inventory.api.InventoryQueryApi;
import com.crateo.platform.contracts.id.Ids;
import com.crateo.platform.contracts.security.Role;
import com.crateo.platform.core.cache.CachingTemplateService;
import jakarta.validation.ConstraintViolationException;
import java.util.Collections;
import java.util.List;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.boot.validation.autoconfigure.ValidationAutoConfiguration;

/**
 * Verifies the constraints on {@code MemberService}, {@code MemberRecordService}, {@code MemberQueryService},
 * {@code RoleSetValidator} and {@code AuthVersionStore} are enforced through the Spring proxy, before any collaborator
 * is reached.
 */
class MemberServicesValidationTest {

    private static final long NEGATIVE_VERSION = -1L;

    private final MembershipRepo membershipRepo = mock(MembershipRepo.class);
    private final InventoryQueryApi inventoryQueryApi = mock(InventoryQueryApi.class);
    private final MembershipRoleRepo membershipRoleRepo = mock(MembershipRoleRepo.class);
    private final MemberRecordService memberRecordService = mock(MemberRecordService.class);
    private final CachingTemplateService cachingTemplateService = mock(CachingTemplateService.class);

    /**
     * Verifies every member write refuses a missing change, and a role change with an entry lacking its role.
     */
    @Test
    @SuppressWarnings("DataFlowIssue")
    void servicesRefuseInvalidChange() {
        MemberRolesChange roleless = new MemberRolesChange(Ids.newId(), List.of(new RoleReq(Ids.newId(), null)),
                Ids.newId(), Ids.newId(), CLIENT_IP);
        runner().run(context -> {
            MemberService memberService = context.getBean(MemberService.class);
            MemberRecordService proxiedMemberRecordService = context.getBean(MemberRecordService.class);

            assertRefused(() -> memberService.changeStatus(null));
            assertRefused(() -> memberService.changeRoles(null));
            assertRefused(() -> memberService.changeRoles(roleless));
            assertRefused(() -> proxiedMemberRecordService.deactivate(null));
            assertRefused(() -> proxiedMemberRecordService.reactivate(null));
            assertRefused(() -> proxiedMemberRecordService.changeRoles(null));
            assertRefused(() -> proxiedMemberRecordService.changeRoles(roleless));
            verifyNoInteractions(memberRecordService, membershipRepo, membershipRoleRepo, inventoryQueryApi);
        });
    }

    /**
     * Verifies both checks refuse an empty or missing role set, a null entry and a missing business before
     * InventoryModule is asked.
     */
    @Test
    @SuppressWarnings("DataFlowIssue")
    void validatorRefusesInvalidArguments() {
        List<RoleReq> roles = List.of(new RoleReq(Ids.newId(), Role.SALES));
        List<RoleReq> withNull = Collections.singletonList(null);
        runner().run(context -> {
            RoleSetValidator roleSetValidator = context.getBean(RoleSetValidator.class);

            assertRefused(() -> roleSetValidator.requireValidShape(List.of()));
            assertRefused(() -> roleSetValidator.requireValidShape(withNull));
            assertRefused(() -> roleSetValidator.requireActiveLocations(null, Ids.newId()));
            assertRefused(() -> roleSetValidator.requireActiveLocations(roles, null));
            verifyNoInteractions(inventoryQueryApi);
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
     * Verifies the member list refuses a missing query before any repo is reached.
     */
    @Test
    @SuppressWarnings("DataFlowIssue")
    void queryServiceRefusesMissingQuery() {
        runner().run(context -> {
            MemberQueryService memberQueryService = context.getBean(MemberQueryService.class);

            assertRefused(() -> memberQueryService.list(null));
            verifyNoInteractions(membershipRepo, membershipRoleRepo);
        });
    }

    /**
     * Builds a context with method validation, the three services, the validator and the store, their collaborators
     * mocked.
     *
     * @return the context runner
     */
    private ApplicationContextRunner runner() {
        return new ApplicationContextRunner()
                .withConfiguration(AutoConfigurations.of(ValidationAutoConfiguration.class))
                .withBean(RoleSetValidator.class, () -> new RoleSetValidator(inventoryQueryApi))
                .withBean(MemberService.class, () -> new MemberServiceImpl(mock(),
                        new RoleSetValidator(inventoryQueryApi), mock(), memberRecordService, mock()))
                .withBean(MemberRecordService.class,
                        () -> new MemberRecordServiceImpl(mock(), mock(), membershipRepo, membershipRoleRepo))
                .withBean(MemberQueryService.class,
                        () -> new MemberQueryServiceImpl(membershipRepo, membershipRoleRepo))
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
