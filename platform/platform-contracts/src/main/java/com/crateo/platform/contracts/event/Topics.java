package com.crateo.platform.contracts.event;

import static com.crateo.platform.contracts.event.EventConstants.FIELD_EVENT;
import static com.crateo.platform.contracts.event.EventConstants.FIELD_EVENT_VERSION;
import static com.crateo.platform.contracts.event.EventConstants.FIELD_MODULE;
import static com.crateo.platform.contracts.event.EventConstants.KEBAB_CASE;
import static com.crateo.platform.contracts.event.EventConstants.KEBAB_CASE_REGEX;
import static com.crateo.platform.contracts.event.EventConstants.MIN_EVENT_VERSION;
import static com.crateo.platform.contracts.event.EventConstants.TOPIC_FORMAT;

import com.crateo.platform.contracts.Guards;
import com.crateo.platform.contracts.error.CrateoException;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

/**
 * Builds Kafka topic names in the one allowed format: {@code crateo.<module>.<event>.v<n>}.
 */
public final class Topics {

    /**
     * Prevents instantiation of this utility class.
     */
    private Topics() {
    }

    /**
     * Builds a topic name, e.g. {@code name("order", "invoice-issued", 1)} returns
     * {@code crateo.order.invoice-issued.v1}.
     *
     * @param module  the producing module, lower-case kebab-case
     * @param event   the event name, lower-case kebab-case
     * @param version the event schema version, at least {@code 1}
     * @return the topic name
     * @throws CrateoException with {@code COMMON_VALIDATION_FAILED} when {@code module} or {@code event}
     *                         is blank or not kebab-case, or {@code version} is below {@code 1}
     */
    public static String name(
            @NotBlank @Pattern(regexp = KEBAB_CASE_REGEX) String module,
            @NotBlank @Pattern(regexp = KEBAB_CASE_REGEX) String event,
            @Min(MIN_EVENT_VERSION) int version
    ) {
        Guards.requireNotBlank(module, FIELD_MODULE);
        Guards.requireNotBlank(event, FIELD_EVENT);
        Guards.requireMatches(module, KEBAB_CASE, FIELD_MODULE);
        Guards.requireMatches(event, KEBAB_CASE, FIELD_EVENT);
        Guards.requireAtLeast(version, MIN_EVENT_VERSION, FIELD_EVENT_VERSION);
        return String.format(TOPIC_FORMAT, module, event, version);
    }
}
