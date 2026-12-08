package com.crateo.platform.core.outbox;

import static com.crateo.platform.core.CoreConstants.FIELD_CURRENT_ACTOR;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.crateo.platform.contracts.error.CommonErrorCode;
import com.crateo.platform.contracts.error.CrateoException;
import com.crateo.platform.contracts.event.DomainEvent;
import com.crateo.platform.core.actor.CurrentActor;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Objects;
import java.util.function.Supplier;
import javax.sql.DataSource;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.jspecify.annotations.Nullable;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.support.StaticListableBeanFactory;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * Shared values and helpers for the outbox unit tests: a fixed clock, a sample event, a way to run code as if inside
 * a module's transaction without a database, and the {@code CurrentActor} provider in its two states.
 */
final class OutboxTestFixtures {

    static final String MODULE = "inventory";
    static final Instant NOW = Instant.parse("2026-12-08T09:14:03.120Z");
    static final Clock CLOCK = Clock.fixed(NOW, ZoneOffset.UTC);
    static final String TOPIC = "crateo.inventory.stock-counted.v1";
    static final String EVENT_TYPE = "StockCounted";
    static final String AGGREGATE_TYPE = "StockBalance";
    static final String AGGREGATE_ID = "0193f1c2-location:0193f1c2-product";
    static final int EVENT_VERSION = 1;
    static final long COUNTED = 42L;
    static final String CONSUMER = "report.stock-counted";

    /**
     * Not instantiable.
     */
    private OutboxTestFixtures() {
    }

    /**
     * Returns a valid sample event.
     *
     * @return the event
     */
    static StockCounted event() {
        return new StockCounted(TOPIC, EVENT_TYPE, AGGREGATE_TYPE, AGGREGATE_ID, COUNTED);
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
    static <T> T inTransactionOf(DataSource dataSource, Supplier<T> work) {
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
     * Returns the {@code CurrentActor} provider Spring would inject: holding {@code actor}, or empty when it is
     * {@code null} (no {@code CurrentActor} bean, as before the security PR).
     *
     * @param actor the actor bean, or {@code null} for none
     * @return the provider
     */
    static ObjectProvider<CurrentActor> actorProvider(@Nullable CurrentActor actor) {
        StaticListableBeanFactory beans = new StaticListableBeanFactory();
        if (Objects.nonNull(actor)) {
            beans.addBean(FIELD_CURRENT_ACTOR, actor);
        }
        return beans.getBeanProvider(CurrentActor.class);
    }

    /**
     * Asserts {@code call} fails with a {@code CrateoException} carrying {@code COMMON_VALIDATION_FAILED}.
     *
     * @param call the call with an invalid argument
     */
    static void expectValidationFailure(ThrowingCallable call) {
        assertThatThrownBy(call)
                .isInstanceOfSatisfying(CrateoException.class,
                        e -> assertThat(e.errorCode()).isEqualTo(CommonErrorCode.VALIDATION_FAILED));
    }

    /**
     * A sample event whose routing fields can be set, so tests can make each one invalid.
     *
     * @param topic         the topic
     * @param eventType     the event type
     * @param aggregateType the aggregate type
     * @param aggregateId   the aggregate ID
     * @param counted       a payload field, to prove the payload is serialised
     */
    record StockCounted(String topic, String eventType, String aggregateType, String aggregateId, long counted)
            implements DomainEvent {

        @Override
        public int eventVersion() {
            return EVENT_VERSION;
        }
    }
}
