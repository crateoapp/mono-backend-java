package com.crateo.storage.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import com.crateo.platform.contracts.error.CommonErrorCode;
import com.crateo.platform.contracts.error.CrateoException;
import com.crateo.platform.contracts.id.Ids;
import com.crateo.platform.contracts.idempotency.IdempotencyKey;
import java.util.UUID;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;

/**
 * Values and assertions shared by storage-api's tests.
 */
public final class StorageApiTestFixtures {

    public static final IdempotencyKey KEY = IdempotencyKey.of(Ids.newId());
    public static final UUID BUSINESS_ID = Ids.newId();
    public static final UUID FILE_ID = Ids.newId();
    public static final UUID STORED_BY = Ids.newId();
    public static final byte[] CONTENT = {1, 2, 3};
    public static final String CONTENT_TYPE = "image/png";
    public static final String BLANK = "   ";

    /**
     * Not instantiable.
     */
    private StorageApiTestFixtures() {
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
