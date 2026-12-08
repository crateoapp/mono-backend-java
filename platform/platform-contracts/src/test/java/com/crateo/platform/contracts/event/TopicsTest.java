package com.crateo.platform.contracts.event;

import static com.crateo.platform.contracts.Constants.MSG_AT_LEAST;
import static com.crateo.platform.contracts.Constants.MSG_BLANK;
import static com.crateo.platform.contracts.Constants.MSG_INVALID_FORMAT;
import static com.crateo.platform.contracts.CrateoAssertions.assertValidationFailure;
import static com.crateo.platform.contracts.event.EventConstants.FIELD_EVENT;
import static com.crateo.platform.contracts.event.EventConstants.FIELD_EVENT_VERSION;
import static com.crateo.platform.contracts.event.EventConstants.FIELD_MODULE;
import static com.crateo.platform.contracts.event.EventConstants.MIN_EVENT_VERSION;
import static com.crateo.platform.contracts.event.EventConstants.TOPIC_FORMAT;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;

import java.time.Duration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Unit tests for {@code Topics}: the {@code crateo.<module>.<event>.v<n>} format, kebab-case validation of both
 * names, and the regex staying linear on very long input (the SonarQube stack-overflow finding).
 */
class TopicsTest {

    private static final String MODULE = "order";
    private static final String EVENT = "invoice-issued";
    private static final int VERSION = 2;
    private static final String KEBAB_SEGMENT = "ab-";
    private static final String KEBAB_TAIL = "ab";
    private static final String TRAILING_HYPHEN = "-";
    private static final int LONG_INPUT_REPEATS = 50_000;
    private static final Duration LINEAR_TIME_LIMIT = Duration.ofSeconds(2);

    /**
     * Verifies {@code name} builds the topic from the module, event and version.
     */
    @Test
    void buildsTopicName() {
        assertThat(Topics.name(MODULE, EVENT, VERSION)).isEqualTo(String.format(TOPIC_FORMAT, MODULE, EVENT, VERSION));
    }

    /**
     * Verifies kebab-case names, including digits and several segments, are accepted.
     *
     * @param event the event name
     */
    @ParameterizedTest
    @ValueSource(strings = {"x", "invoice-issued", "stock-movement-posted", "po2-received", "v2"})
    void acceptsKebabCase(String event) {
        assertThat(Topics.name(MODULE, event, MIN_EVENT_VERSION)).contains(event);
    }

    /**
     * Verifies event names that are not lower kebab case are rejected with {@code MSG_INVALID_FORMAT}.
     *
     * @param event the invalid event name
     */
    @ParameterizedTest
    @ValueSource(strings = {"Invoice-issued", "1invoice", "-invoice", "invoice-", "invoice--issued",
        "invoice_issued", "invoice.issued", "invoice issued"})
    void rejectsNonKebabEvent(String event) {
        assertValidationFailure(() -> Topics.name(MODULE, event, MIN_EVENT_VERSION),
                String.format(MSG_INVALID_FORMAT, FIELD_EVENT));
    }

    /**
     * Verifies a module name that is not lower kebab case is rejected with {@code MSG_INVALID_FORMAT}.
     *
     * @param module the invalid module name
     */
    @ParameterizedTest
    @ValueSource(strings = {"Order", "order.core", "order_"})
    void rejectsNonKebabModule(String module) {
        assertValidationFailure(() -> Topics.name(module, EVENT, MIN_EVENT_VERSION),
                String.format(MSG_INVALID_FORMAT, FIELD_MODULE));
    }

    /**
     * Verifies a blank module is rejected with {@code MSG_BLANK} before any format check.
     *
     * @param module the blank module
     */
    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" "})
    void rejectsBlankModule(String module) {
        assertValidationFailure(() -> Topics.name(module, EVENT, MIN_EVENT_VERSION),
                String.format(MSG_BLANK, FIELD_MODULE));
    }

    /**
     * Verifies a blank event is rejected with {@code MSG_BLANK} before any format check.
     *
     * @param event the blank event
     */
    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" "})
    void rejectsBlankEvent(String event) {
        assertValidationFailure(() -> Topics.name(MODULE, event, MIN_EVENT_VERSION),
                String.format(MSG_BLANK, FIELD_EVENT));
    }

    /**
     * Verifies a version below {@code MIN_EVENT_VERSION} is rejected with {@code MSG_AT_LEAST}.
     */
    @Test
    void rejectsVersionBelowMinimum() {
        int version = MIN_EVENT_VERSION - 1;

        assertValidationFailure(() -> Topics.name(MODULE, EVENT, version),
                String.format(MSG_AT_LEAST, FIELD_EVENT_VERSION, MIN_EVENT_VERSION, version));
    }

    /**
     * Regression test: a very long valid kebab-case name is accepted without a {@code StackOverflowError}.
     */
    @Test
    void longValidNameDoesNotOverflowStack() {
        String event = KEBAB_SEGMENT.repeat(LONG_INPUT_REPEATS) + KEBAB_TAIL;

        String topic = assertTimeoutPreemptively(LINEAR_TIME_LIMIT,
                () -> Topics.name(MODULE, event, MIN_EVENT_VERSION));

        assertThat(topic).contains(event);
    }

    /**
     * Regression test: a very long name that fails only at its last character is rejected quickly, without
     * catastrophic backtracking or a {@code StackOverflowError}.
     */
    @Test
    void longInvalidNameFailsFast() {
        String event = KEBAB_SEGMENT.repeat(LONG_INPUT_REPEATS) + KEBAB_TAIL + TRAILING_HYPHEN;

        assertTimeoutPreemptively(LINEAR_TIME_LIMIT, () -> assertValidationFailure(
                () -> Topics.name(MODULE, event, MIN_EVENT_VERSION), String.format(MSG_INVALID_FORMAT, FIELD_EVENT)));
    }
}
