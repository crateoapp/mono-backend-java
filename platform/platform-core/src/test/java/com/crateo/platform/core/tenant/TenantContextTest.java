package com.crateo.platform.core.tenant;

import static com.crateo.platform.core.tenant.TenantConstants.MSG_NO_TENANT;
import static com.crateo.platform.core.tenant.TenantConstants.MSG_SYSTEM_SCOPE_HAS_NO_TENANT;
import static com.crateo.platform.core.tenant.TenantConstants.MSG_TENANT_SWITCH;
import static com.crateo.platform.core.tenant.TenantConstants.SCOPE_SYSTEM;
import static com.crateo.platform.core.tenant.TenantConstants.SCOPE_TENANT_FORMAT;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.crateo.platform.contracts.error.CommonErrorCode;
import com.crateo.platform.contracts.error.CrateoException;
import com.crateo.platform.contracts.id.Ids;
import com.crateo.platform.contracts.tenant.TenantId;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Supplier;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@code TenantContext}: each scope sets and always clears the current tenant, {@code current()} fails
 * fast outside a tenant scope, re-entering the same scope is allowed, switching is refused and null arguments are
 * rejected.
 */
class TenantContextTest {

    private static final TenantId TENANT_A = TenantId.of(Ids.newId());
    private static final TenantId TENANT_B = TenantId.of(Ids.newId());
    private static final String RESULT = "result";
    private static final String WORK_FAILED = "work failed";

    /**
     * Fails the test if a scope leaked out of it, which would also break every later test on this thread.
     */
    @AfterEach
    void noScopeLeaks() {
        assertThat(TenantContext.currentIfPresent()).isEmpty();
        assertThat(TenantContext.isSystem()).isFalse();
    }

    /**
     * Verifies {@code runAs} makes the tenant current while the work runs and clears it afterwards.
     */
    @Test
    void runAsSetsTenantOnlyWhileWorkRuns() {
        TenantContext.runAs(TENANT_A, () -> {
            assertThat(TenantContext.current()).isEqualTo(TENANT_A);
            assertThat(TenantContext.currentIfPresent()).contains(TENANT_A);
            assertThat(TenantContext.isSystem()).isFalse();
        });
    }

    /**
     * Verifies {@code callAs} returns what the work returned, read as the tenant.
     */
    @Test
    void callAsReturnsWorkResult() {
        assertThat(TenantContext.callAs(TENANT_A, TenantContext::current)).isEqualTo(TENANT_A);
    }

    /**
     * Verifies {@code callAs} passes a {@code null} result through, since {@code T} may be nullable.
     */
    @Test
    void callAsAllowsNullResult() {
        Supplier<String> nothing = () -> null;

        assertThat(TenantContext.callAs(TENANT_A, nothing)).isNull();
    }

    /**
     * Verifies {@code runAsSystem} marks the thread as system with no tenant while the work runs.
     */
    @Test
    void runAsSystemHasNoTenant() {
        TenantContext.runAsSystem(() -> {
            assertThat(TenantContext.isSystem()).isTrue();
            assertThat(TenantContext.currentIfPresent()).isEmpty();
        });
    }

    /**
     * Verifies {@code callAsSystem} returns what the work returned.
     */
    @Test
    void callAsSystemReturnsWorkResult() {
        assertThat(TenantContext.callAsSystem(() -> RESULT)).isEqualTo(RESULT);
    }

    /**
     * Verifies a tenant scope is cleared even when the work throws, and the exception reaches the caller unchanged.
     */
    @Test
    void scopeIsClearedWhenWorkThrows() {
        IllegalArgumentException failure = new IllegalArgumentException(WORK_FAILED);

        assertThatThrownBy(() -> TenantContext.runAs(TENANT_A, () -> {
            throw failure;
        })).isSameAs(failure);
        assertThatThrownBy(() -> TenantContext.runAsSystem(() -> {
            throw failure;
        })).isSameAs(failure);
    }

    /**
     * Verifies {@code current()} fails fast outside any scope.
     */
    @Test
    void currentOutsideScopeFails() {
        assertThatThrownBy(TenantContext::current)
                .isInstanceOf(IllegalStateException.class)
                .hasMessage(MSG_NO_TENANT);
    }

    /**
     * Verifies {@code current()} fails inside a system scope, which has no tenant.
     */
    @Test
    void currentInSystemScopeFails() {
        TenantContext.runAsSystem(() -> assertThatThrownBy(TenantContext::current)
                .isInstanceOf(IllegalStateException.class)
                .hasMessage(MSG_SYSTEM_SCOPE_HAS_NO_TENANT));
    }

    /**
     * Verifies re-entering the same tenant runs the work, and the inner call does not clear the outer scope.
     */
    @Test
    void reenteringSameTenantKeepsOuterScope() {
        TenantContext.runAs(TENANT_A, () -> {
            TenantContext.runAs(TENANT_A, () -> assertThat(TenantContext.current()).isEqualTo(TENANT_A));
            assertThat(TenantContext.current()).isEqualTo(TENANT_A);
        });
    }

    /**
     * Verifies re-entering the system scope runs the work, and the inner call does not clear the outer scope.
     */
    @Test
    void reenteringSystemKeepsOuterScope() {
        TenantContext.runAsSystem(() -> {
            TenantContext.runAsSystem(() -> assertThat(TenantContext.isSystem()).isTrue());
            assertThat(TenantContext.isSystem()).isTrue();
        });
    }

    /**
     * Verifies switching to another tenant inside a tenant scope is refused, naming both tenants, and the outer scope
     * stays intact.
     */
    @Test
    void switchingToAnotherTenantFails() {
        TenantContext.runAs(TENANT_A, () -> {
            expectSwitchRefused(() -> TenantContext.runAs(TENANT_B, () -> { }),
                    String.format(SCOPE_TENANT_FORMAT, TENANT_A), String.format(SCOPE_TENANT_FORMAT, TENANT_B));
            assertThat(TenantContext.current()).isEqualTo(TENANT_A);
        });
    }

    /**
     * Verifies switching from a tenant to system is refused.
     */
    @Test
    void switchingFromTenantToSystemFails() {
        TenantContext.runAs(TENANT_A, () -> expectSwitchRefused(() -> TenantContext.callAsSystem(() -> RESULT),
                String.format(SCOPE_TENANT_FORMAT, TENANT_A), SCOPE_SYSTEM));
    }

    /**
     * Verifies switching from system to a tenant is refused, so system work must finish before tenant work starts.
     */
    @Test
    void switchingFromSystemToTenantFails() {
        TenantContext.runAsSystem(() -> {
            expectSwitchRefused(() -> TenantContext.callAs(TENANT_A, () -> RESULT),
                    SCOPE_SYSTEM, String.format(SCOPE_TENANT_FORMAT, TENANT_A));
            assertThat(TenantContext.isSystem()).isTrue();
        });
    }

    /**
     * Verifies a tenant set on one thread is not visible on another, so work handed to another thread needs its own
     * scope.
     *
     * @throws ExecutionException   when the other thread's task fails
     * @throws InterruptedException when interrupted while waiting
     */
    @Test
    void tenantIsNotVisibleOnAnotherThread() throws ExecutionException, InterruptedException {
        try (ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor()) {
            Optional<TenantId> seenElsewhere = TenantContext.callAs(TENANT_A, () -> CompletableFuture
                    .supplyAsync(TenantContext::currentIfPresent, executor)
                    .join());

            assertThat(seenElsewhere).isEmpty();
            assertThat(executor.submit(TenantContext::currentIfPresent).get()).isEmpty();
        }
    }

    /**
     * Verifies {@code runAs} and {@code callAs} reject a null tenant with {@code COMMON_VALIDATION_FAILED}.
     */
    @Test
    void nullTenantIsRejected() {
        expectValidationFailure(() -> TenantContext.runAs(null, () -> { }));
        expectValidationFailure(() -> TenantContext.callAs(null, () -> RESULT));
    }

    /**
     * Verifies every scope method rejects null work with {@code COMMON_VALIDATION_FAILED}.
     */
    @Test
    void nullWorkIsRejected() {
        expectValidationFailure(() -> TenantContext.runAs(TENANT_A, null));
        expectValidationFailure(() -> TenantContext.callAs(TENANT_A, null));
        expectValidationFailure(() -> TenantContext.runAsSystem(null));
        expectValidationFailure(() -> TenantContext.callAsSystem(null));
    }

    /**
     * Asserts {@code call} fails because a different scope is active, with the message naming both scopes.
     *
     * @param call   the call that tries to switch
     * @param active the description of the active scope
     * @param wanted the description of the scope the call asked for
     */
    private static void expectSwitchRefused(ThrowingCallable call, String active, String wanted) {
        assertThatThrownBy(call)
                .isInstanceOf(IllegalStateException.class)
                .hasMessage(String.format(MSG_TENANT_SWITCH, active, wanted));
    }

    /**
     * Asserts {@code call} fails with a {@code CrateoException} carrying {@code COMMON_VALIDATION_FAILED}.
     *
     * @param call the call with an invalid argument
     */
    private static void expectValidationFailure(ThrowingCallable call) {
        assertThatThrownBy(call)
                .isInstanceOfSatisfying(CrateoException.class,
                        e -> assertThat(e.errorCode()).isEqualTo(CommonErrorCode.VALIDATION_FAILED));
    }
}
