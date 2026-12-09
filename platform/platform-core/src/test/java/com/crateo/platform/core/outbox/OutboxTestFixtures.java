package com.crateo.platform.core.outbox;

import com.crateo.platform.contracts.event.DomainEvent;
import com.crateo.platform.core.actor.CurrentActor;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Objects;
import org.jspecify.annotations.Nullable;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.support.StaticListableBeanFactory;

/**
 * Shared values for the outbox unit tests: a fixed clock, a sample event and the {@code CurrentActor} provider in its
 * two states. Helpers shared with other packages are in {@code TestSupport}.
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
    /** Name the {@code CurrentActor} bean is registered under in {@code actorProvider}. */
    private static final String CURRENT_ACTOR_BEAN = "currentActor";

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
     * Returns the {@code CurrentActor} provider Spring would inject: holding {@code currentActor}, or empty when
     * it is {@code null} (no {@code CurrentActor} bean, as before the security PR).
     *
     * @param currentActor the actor bean, or {@code null} for none
     * @return the provider
     */
    static ObjectProvider<CurrentActor> actorProvider(@Nullable CurrentActor currentActor) {
        StaticListableBeanFactory beans = new StaticListableBeanFactory();
        if (Objects.nonNull(currentActor)) {
            beans.addBean(CURRENT_ACTOR_BEAN, currentActor);
        }
        return beans.getBeanProvider(CurrentActor.class);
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
