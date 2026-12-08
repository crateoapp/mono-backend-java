package com.crateo.platform.core.testsupport;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.crateo.platform.contracts.error.CommonErrorCode;
import com.crateo.platform.contracts.error.CrateoException;
import java.util.function.Supplier;
import javax.sql.DataSource;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * Helpers shared by the unit tests of the platform's JDBC features (outbox, processed events, command idempotency):
 * running code as if inside a module's transaction without a database, and asserting a validation failure.
 */
public final class TestSupport {

    /**
     * Not instantiable.
     */
    private TestSupport() {
    }

    /**
     * Runs {@code work} as the module's transaction manager would leave the thread: a real transaction active and
     * {@code dataSource} bound to it. Restores the thread afterwards, even when {@code work} throws.
     *
     * @param dataSource the pool the transaction is bound to
     * @param work       the work
     * @param <T>        the result type
     * @return what {@code work} returned
     */
    public static <T> T inTransactionOf(DataSource dataSource, Supplier<T> work) {
        TransactionSynchronizationManager.setActualTransactionActive(true);
        TransactionSynchronizationManager.bindResource(dataSource, new Object());
        try {
            return work.get();
        } finally {
            TransactionSynchronizationManager.unbindResource(dataSource);
            TransactionSynchronizationManager.setActualTransactionActive(false);
        }
    }

    /**
     * Asserts {@code call} fails with a {@code CrateoException} carrying {@code COMMON_VALIDATION_FAILED}.
     *
     * @param call the call with an invalid argument
     */
    public static void expectValidationFailure(ThrowingCallable call) {
        assertThatThrownBy(call)
                .isInstanceOfSatisfying(CrateoException.class,
                        e -> assertThat(e.errorCode()).isEqualTo(CommonErrorCode.VALIDATION_FAILED));
    }
}
