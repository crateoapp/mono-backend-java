package com.crateo.platform.core.tenant;

import static com.crateo.platform.core.CoreConstants.FIELD_WORK;
import static com.crateo.platform.core.tenant.TenantConstants.FIELD_TENANT;
import static com.crateo.platform.core.tenant.TenantConstants.MSG_NO_TENANT;
import static com.crateo.platform.core.tenant.TenantConstants.MSG_SYSTEM_SCOPE_HAS_NO_TENANT;
import static com.crateo.platform.core.tenant.TenantConstants.MSG_TENANT_SWITCH;
import static com.crateo.platform.core.tenant.TenantConstants.SCOPE_SYSTEM;
import static com.crateo.platform.core.tenant.TenantConstants.SCOPE_TENANT_FORMAT;

import com.crateo.platform.contracts.Guards;
import com.crateo.platform.contracts.error.CrateoException;
import com.crateo.platform.contracts.tenant.TenantId;
import jakarta.validation.constraints.NotNull;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Supplier;
import org.jspecify.annotations.Nullable;

/**
 * The tenant (business) the current thread works for. Code only ever runs inside a scope: {@code runAs} for one
 * tenant, or {@code runAsSystem} for the few flows that have no tenant yet or must see every tenant (sign-in lookups,
 * sign-up before the business exists, recovery jobs listing businesses). Outside a scope there is no tenant and
 * {@code current()} fails fast, as does Hibernate for any {@code @TenantId} entity.
 *
 * <p>Scopes always clear themselves, even when the work throws, so a tenant never leaks to the next task on a pooled
 * or virtual thread. Re-entering the same scope is allowed; switching to a different one inside a scope is not, since
 * a mid-request switch is how data leaks between businesses.
 *
 * <p>A system scope is the Hibernate root tenant: no tenant filter applies, and an entity saved there keeps the
 * {@code business_id} the code set. One saved with no {@code business_id} would get {@code SYSTEM_TENANT_ID}, so write
 * tenant data inside {@code runAs} and use the system scope for reads.
 *
 * <p>The value lives in a {@code ThreadLocal}, so it is not passed to other threads ({@code @Async},
 * {@code CompletableFuture}); start a new scope there. Static methods are never validated by Spring, so the
 * constraints are documentation and the {@code Guards} checks enforce them.
 */
public final class TenantContext {

    /** Empty ({@code get()} returns {@code null}) outside any scope. */
    private static final ThreadLocal<@Nullable Scope> CURRENT = new ThreadLocal<>();

    /**
     * Not instantiable.
     */
    private TenantContext() {
    }

    /**
     * Runs {@code work} as {@code tenant}, then restores the previous state, even when {@code work} throws.
     *
     * @param tenant the tenant to work for
     * @param work   the work
     * @throws CrateoException       with {@code COMMON_VALIDATION_FAILED} when {@code tenant} or {@code work} is null
     * @throws IllegalStateException when already running as a different tenant or as system
     */
    public static void runAs(@NotNull TenantId tenant, @NotNull Runnable work) {
        Guards.requireNonNull(tenant, FIELD_TENANT);
        Guards.requireNonNull(work, FIELD_WORK);
        runIn(new TenantScope(tenant), work);
    }

    /**
     * Runs {@code work} as {@code tenant} and returns its result, then restores the previous state, even when
     * {@code work} throws.
     *
     * @param tenant the tenant to work for
     * @param work   the work
     * @param <T>    the result type
     * @return what {@code work} returned
     * @throws CrateoException       with {@code COMMON_VALIDATION_FAILED} when {@code tenant} or {@code work} is null
     * @throws IllegalStateException when already running as a different tenant or as system
     */
    public static <T extends @Nullable Object> T callAs(@NotNull TenantId tenant, @NotNull Supplier<T> work) {
        Guards.requireNonNull(tenant, FIELD_TENANT);
        Guards.requireNonNull(work, FIELD_WORK);
        return callIn(new TenantScope(tenant), work);
    }

    /**
     * Runs {@code work} as system (no tenant, every tenant visible), then restores the previous state, even when
     * {@code work} throws.
     *
     * @param work the work
     * @throws CrateoException       with {@code COMMON_VALIDATION_FAILED} when {@code work} is null
     * @throws IllegalStateException when already running as a tenant
     */
    public static void runAsSystem(@NotNull Runnable work) {
        Guards.requireNonNull(work, FIELD_WORK);
        runIn(SystemScope.INSTANCE, work);
    }

    /**
     * Runs {@code work} as system (no tenant, every tenant visible) and returns its result, then restores the
     * previous state, even when {@code work} throws.
     *
     * @param work the work
     * @param <T>  the result type
     * @return what {@code work} returned
     * @throws CrateoException       with {@code COMMON_VALIDATION_FAILED} when {@code work} is null
     * @throws IllegalStateException when already running as a tenant
     */
    public static <T extends @Nullable Object> T callAsSystem(@NotNull Supplier<T> work) {
        Guards.requireNonNull(work, FIELD_WORK);
        return callIn(SystemScope.INSTANCE, work);
    }

    /**
     * Returns the tenant the current thread works for.
     *
     * @return the current tenant
     * @throws IllegalStateException when no scope is active, or when running as system
     */
    public static TenantId current() {
        Scope scope = CURRENT.get();
        if (Objects.isNull(scope)) {
            throw new IllegalStateException(MSG_NO_TENANT);
        }
        if (scope instanceof TenantScope(TenantId tenant)) {
            return tenant;
        }
        throw new IllegalStateException(MSG_SYSTEM_SCOPE_HAS_NO_TENANT);
    }

    /**
     * Returns the tenant the current thread works for, if any; empty outside a scope and when running as system.
     *
     * @return the current tenant, or empty
     */
    public static Optional<TenantId> currentIfPresent() {
        return CURRENT.get() instanceof TenantScope(TenantId tenant) ? Optional.of(tenant) : Optional.empty();
    }

    /**
     * Returns whether the current thread runs as system.
     *
     * @return {@code true} inside {@code runAsSystem}
     */
    public static boolean isSystem() {
        return CURRENT.get() instanceof SystemScope;
    }

    /**
     * Runs {@code work} inside {@code scope}, with the same rules as {@code callIn}.
     *
     * @param scope the scope to run in
     * @param work  the work
     * @throws IllegalStateException when a different scope is already active
     */
    private static void runIn(Scope scope, Runnable work) {
        callIn(scope, () -> {
            work.run();
            return Boolean.TRUE;
        });
    }

    /**
     * Runs {@code work} inside {@code scope}: refuses a switch from a different active scope, enters the scope, runs
     * the work and, when this call entered it, clears it again in a {@code finally} block.
     *
     * @param scope the scope to run in
     * @param work  the work
     * @param <T>   the result type
     * @return what {@code work} returned
     * @throws IllegalStateException when a different scope is already active
     */
    private static <T extends @Nullable Object> T callIn(Scope scope, Supplier<T> work) {
        Scope active = CURRENT.get();
        if (Objects.nonNull(active) && !active.equals(scope)) {
            throw new IllegalStateException(String.format(MSG_TENANT_SWITCH, active.describe(), scope.describe()));
        }
        if (Objects.nonNull(active)) {
            return work.get();
        }
        CURRENT.set(scope);
        try {
            return work.get();
        } finally {
            CURRENT.remove();
        }
    }

    /**
     * What the current thread runs as.
     */
    private sealed interface Scope permits TenantScope, SystemScope {

        /**
         * Describes the scope for error messages, e.g. {@code tenant 0190...} or {@code system}.
         *
         * @return the description
         */
        String describe();
    }

    /**
     * Running as one tenant.
     *
     * @param tenant the tenant
     */
    private record TenantScope(TenantId tenant) implements Scope {

        @Override
        public String describe() {
            return String.format(SCOPE_TENANT_FORMAT, tenant);
        }
    }

    /**
     * Running as system: no tenant, every tenant visible.
     */
    private enum SystemScope implements Scope {
        INSTANCE;

        @Override
        public String describe() {
            return SCOPE_SYSTEM;
        }
    }
}
