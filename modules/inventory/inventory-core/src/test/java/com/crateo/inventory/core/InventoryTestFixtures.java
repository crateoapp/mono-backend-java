package com.crateo.inventory.core;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import com.crateo.inventory.api.dto.command.CreateDefaultLocationCommand;
import com.crateo.inventory.core.entity.Location;
import com.crateo.inventory.core.enums.LocationType;
import com.crateo.platform.contracts.error.CommonErrorCode;
import com.crateo.platform.contracts.error.CrateoException;
import com.crateo.platform.contracts.id.Ids;
import com.crateo.platform.contracts.idempotency.IdempotencyKey;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.UUID;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;

/**
 * Shared values and helpers for InventoryModule's tests: a fixed clock, location and command builders, and an
 * assertion for {@code CrateoException} validation failures.
 */
public final class InventoryTestFixtures {

    public static final Instant NOW = Instant.parse("2026-12-11T10:00:00Z");
    public static final Clock CLOCK = Clock.fixed(NOW, ZoneOffset.UTC);
    public static final String BRANCH_NAME = "Ikeja shop";
    public static final String BLANK = "  ";
    public static final long VERSION = 0L;

    /**
     * Not instantiable.
     */
    private InventoryTestFixtures() {
    }

    /**
     * Builds a new active {@code BRANCH} named {@code BRANCH_NAME} for {@code businessId}, created at {@code NOW}.
     *
     * @param businessId the business
     * @return the location
     */
    public static Location branch(UUID businessId) {
        return new Location(Ids.newId(), NOW, Ids.newId(), businessId, LocationType.BRANCH, BRANCH_NAME);
    }

    /**
     * Builds a valid command with a fresh key, business and creator.
     *
     * @return the command
     */
    public static CreateDefaultLocationCommand createDefaultLocationCommand() {
        return new CreateDefaultLocationCommand(IdempotencyKey.of(Ids.newId()), Ids.newId(), Ids.newId());
    }

    /**
     * Asserts {@code call} fails with {@code COMMON_VALIDATION_FAILED} and {@code detail}.
     *
     * @param call   the call expected to fail
     * @param detail the expected message
     */
    public static void assertValidationFailure(ThrowingCallable call, String detail) {
        Throwable thrown = catchThrowable(call);
        assertThat(thrown).isInstanceOf(CrateoException.class).hasMessage(detail);
        assertThat(((CrateoException) thrown).errorCode()).isEqualTo(CommonErrorCode.VALIDATION_FAILED);
    }
}
