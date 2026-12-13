package com.crateo.platform.contracts;

import static com.crateo.platform.contracts.Constants.FIELD_BUSINESS_ID;
import static com.crateo.platform.contracts.event.EventConstants.FIELD_AGGREGATE_ID;
import static com.crateo.platform.contracts.event.EventConstants.FIELD_AGGREGATE_TYPE;
import static com.crateo.platform.contracts.event.EventConstants.FIELD_AGGREGATE_VERSION;
import static com.crateo.platform.contracts.event.EventConstants.FIELD_EVENT_ID;
import static com.crateo.platform.contracts.event.EventConstants.FIELD_EVENT_TYPE;
import static com.crateo.platform.contracts.event.EventConstants.FIELD_EVENT_VERSION;
import static com.crateo.platform.contracts.event.EventConstants.FIELD_OCCURRED_AT;
import static com.crateo.platform.contracts.event.EventConstants.FIELD_PAYLOAD;
import static com.crateo.platform.contracts.event.EventConstants.MIN_AGGREGATE_VERSION;
import static com.crateo.platform.contracts.event.EventConstants.MIN_EVENT_VERSION;
import static com.crateo.platform.contracts.idempotency.IdempotencyKeyConstants.MAX_IDEMPOTENCY_KEY_LENGTH;
import static com.crateo.platform.contracts.money.MoneyConstants.FIELD_CURRENCY;
import static com.crateo.platform.contracts.page.PageConstants.FIELD_CURSOR;
import static com.crateo.platform.contracts.page.PageConstants.FIELD_DIRECTION;
import static com.crateo.platform.contracts.page.PageConstants.FIELD_ITEMS;
import static com.crateo.platform.contracts.page.PageConstants.FIELD_SIZE;
import static com.crateo.platform.contracts.page.PageConstants.MAX_CURSOR_LENGTH;
import static com.crateo.platform.contracts.page.PageConstants.MAX_PAGE_SIZE;
import static com.crateo.platform.contracts.page.PageConstants.MIN_PAGE_SIZE;
import static org.assertj.core.api.Assertions.assertThat;

import com.crateo.platform.contracts.error.CommonErrorCode;
import com.crateo.platform.contracts.error.CrateoException;
import com.crateo.platform.contracts.error.ErrorCode;
import com.crateo.platform.contracts.error.ModuleCallException;
import com.crateo.platform.contracts.event.EventEnvelope;
import com.crateo.platform.contracts.id.Ids;
import com.crateo.platform.contracts.idempotency.IdempotencyKey;
import com.crateo.platform.contracts.money.Money;
import com.crateo.platform.contracts.page.CursorPage;
import com.crateo.platform.contracts.page.CursorPageRequest;
import com.crateo.platform.contracts.page.SortDirection;
import com.crateo.platform.contracts.tenant.TenantId;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Path;
import jakarta.validation.Valid;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.lang.annotation.Annotation;
import java.lang.reflect.Constructor;
import java.lang.reflect.RecordComponent;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import java.util.stream.StreamSupport;
import org.hibernate.validator.messageinterpolation.ParameterMessageInterpolator;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Named;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

/**
 * Checks the Jakarta Validation annotations on the contract types with Hibernate Validator, the implementation
 * Spring uses. It proves the annotations are well-formed (no unsupported type, every regex compiles) and that,
 * where Bean Validation does run (a {@code @Valid} request body or a {@code @Validated} port), they reject the same
 * arguments the {@code Guards} checks do. Static factory methods are not covered: Bean Validation ignores static
 * methods, so their annotations are documentation only.
 */
class ConstraintAnnotationsTest {

    private static final String NGN = "NGN";
    private static final String LOWER_CASE_CURRENCY = "ngn";
    private static final String KEY = "loc-1:prod-2";
    private static final String KEY_WITH_SPACE = "a b";
    private static final String CURSOR = "eyJpZCI6IjAxOTAifQ";
    private static final String CURSOR_CHARACTER = "x";
    private static final String ITEM = "item";
    private static final String EVENT_TYPE = "InvoiceIssued";
    private static final String AGGREGATE_TYPE = "Invoice";
    private static final String AGGREGATE_ID = "inv-1";
    private static final String PAYLOAD = "payload";
    private static final String DETAIL = "Order not found";
    private static final String DETAIL_PARAMETER = "detail";
    /** Record component of {@code TenantId} and {@code IdempotencyKey} that a violation is reported against. */
    private static final String FIELD_VALUE = "value";
    /** {@code CrateoException} constructor parameter that a violation is reported against. */
    private static final String FIELD_ERROR_CODE = "errorCode";
    private static final String EMPTY = "";
    private static final String BLANK = " ";
    private static final String VIOLATION_SEPARATOR = " ";
    private static final long AMOUNT = 1_250_000L;
    private static final long NO_AMOUNT = 0L;

    private static ValidatorFactory factory;
    private static Validator validator;

    /**
     * A request body holding contract types, validated in cascade the way a controller's {@code @Valid} does.
     *
     * @param price the price
     * @param key   the idempotency key
     */
    private record PriceRequest(@Valid @NotNull Money price, @Valid @NotNull IdempotencyKey key) {
    }

    /**
     * Builds the validator once. {@code ParameterMessageInterpolator} avoids needing an Expression Language
     * implementation on the test classpath.
     */
    @BeforeAll
    static void createValidator() {
        factory = Validation.byDefaultProvider().configure()
                .messageInterpolator(new ParameterMessageInterpolator())
                .buildValidatorFactory();
        validator = factory.getValidator();
    }

    /**
     * Closes the validator factory.
     */
    @AfterAll
    static void closeValidator() {
        factory.close();
    }

    /**
     * Verifies valid instances of every annotated type, including a cascaded request body, have no violations.
     *
     * @param instance the valid instance
     */
    @ParameterizedTest
    @MethodSource("validInstances")
    void validInstancesHaveNoViolations(Object instance) {
        assertThat(validator.validate(instance)).isEmpty();
    }

    /**
     * Lists one valid instance of each annotated type.
     *
     * @return the instances
     */
    static Stream<Object> validInstances() {
        return Stream.of(
                Money.of(AMOUNT, NGN),
                TenantId.of(Ids.newId()),
                IdempotencyKey.of(KEY),
                CursorPageRequest.first(),
                CursorPageRequest.after(CURSOR, MAX_PAGE_SIZE),
                CursorPage.of(List.of(ITEM), CURSOR),
                new EventEnvelope<>(Ids.newId(), EVENT_TYPE, MIN_EVENT_VERSION, Instant.now(), Ids.newId(),
                        AGGREGATE_TYPE, AGGREGATE_ID, MIN_AGGREGATE_VERSION, null, null, PAYLOAD),
                new PriceRequest(Money.of(AMOUNT, NGN), IdempotencyKey.of(Ids.newId())));
    }

    /**
     * Verifies invalid constructor arguments produce exactly the expected violations, checked from the annotations
     * alone without calling the constructor.
     *
     * @param constructor the constructor under test
     * @param arguments   the invalid arguments
     * @param expected    the expected violations, each as {@code parameter Annotation}
     */
    @ParameterizedTest(name = "{0}")
    @MethodSource("invalidConstructorArguments")
    void invalidConstructorArgumentsAreReported(Constructor<?> constructor, Object[] arguments, Set<String> expected) {
        Set<String> actual = describe(validator.forExecutables().validateConstructorParameters(constructor, arguments));

        assertThat(actual).isEqualTo(expected);
    }

    /**
     * Lists invalid argument sets per constructor with the violations each must produce.
     *
     * @return named constructors, arguments and expected violations
     * @throws NoSuchMethodException if a constructor signature changes
     */
    static Stream<Arguments> invalidConstructorArguments() throws NoSuchMethodException {
        Constructor<?> crateoException = CrateoException.class.getConstructor(ErrorCode.class, String.class);
        Constructor<?> crateoExceptionWithCause =
                CrateoException.class.getConstructor(ErrorCode.class, String.class, Throwable.class);
        Constructor<?> moduleCallException = ModuleCallException.class.getConstructor(String.class, Throwable.class);

        return Stream.of(
                invalid("Money blank currency", canonical(Money.class), new Object[] {NO_AMOUNT, EMPTY},
                        violation(FIELD_CURRENCY, NotBlank.class), violation(FIELD_CURRENCY, Pattern.class)),
                invalid("Money lower-case currency", canonical(Money.class),
                        new Object[] {NO_AMOUNT, LOWER_CASE_CURRENCY}, violation(FIELD_CURRENCY, Pattern.class)),
                invalid("TenantId null", canonical(TenantId.class), new Object[] {null},
                        violation(FIELD_VALUE, NotNull.class)),
                invalid("IdempotencyKey too long with a space", canonical(IdempotencyKey.class),
                        new Object[] {KEY_WITH_SPACE.repeat(MAX_IDEMPOTENCY_KEY_LENGTH)},
                        violation(FIELD_VALUE, Size.class), violation(FIELD_VALUE, Pattern.class)),
                invalid("CursorPageRequest long cursor and size too small", canonical(CursorPageRequest.class),
                        new Object[] {CURSOR_CHARACTER.repeat(MAX_CURSOR_LENGTH + 1), MIN_PAGE_SIZE - 1,
                            SortDirection.DESC},
                        violation(FIELD_CURSOR, Size.class), violation(FIELD_SIZE, Min.class)),
                invalid("CursorPageRequest size too large and no direction", canonical(CursorPageRequest.class),
                        new Object[] {null, MAX_PAGE_SIZE + 1, null}, violation(FIELD_SIZE, Max.class),
                        violation(FIELD_DIRECTION, NotNull.class)),
                invalid("CursorPage null items", canonical(CursorPage.class), new Object[] {null, null},
                        violation(FIELD_ITEMS, NotNull.class)),
                invalid("EventEnvelope every field invalid", canonical(EventEnvelope.class),
                        new Object[] {null, BLANK, MIN_EVENT_VERSION - 1, null, null, EMPTY, BLANK,
                            MIN_AGGREGATE_VERSION - 1, null, null, null},
                        violation(FIELD_EVENT_ID, NotNull.class), violation(FIELD_EVENT_TYPE, NotBlank.class),
                        violation(FIELD_EVENT_VERSION, Min.class), violation(FIELD_OCCURRED_AT, NotNull.class),
                        violation(FIELD_BUSINESS_ID, NotNull.class), violation(FIELD_AGGREGATE_TYPE, NotBlank.class),
                        violation(FIELD_AGGREGATE_ID, NotBlank.class), violation(FIELD_AGGREGATE_VERSION, Min.class),
                        violation(FIELD_PAYLOAD, NotNull.class)),
                invalid("CrateoException null code and blank detail", crateoException, new Object[] {null, BLANK},
                        violation(FIELD_ERROR_CODE, NotNull.class), violation(DETAIL_PARAMETER, NotBlank.class)),
                invalid("CrateoException null cause is allowed", crateoExceptionWithCause,
                        new Object[] {CommonErrorCode.CONFLICT, DETAIL, null}),
                invalid("ModuleCallException empty detail", moduleCallException, new Object[] {EMPTY, null},
                        violation(DETAIL_PARAMETER, NotBlank.class)));
    }

    /**
     * Builds one named invalid-arguments case.
     *
     * @param name        the case name shown in the test report
     * @param constructor the constructor under test
     * @param arguments   the arguments
     * @param expected    the expected violations; none means the arguments are valid
     * @return the test arguments
     */
    private static Arguments invalid(String name, Constructor<?> constructor, Object[] arguments, String... expected) {
        return Arguments.of(Named.of(name, constructor), arguments, Set.of(expected));
    }

    /**
     * Finds the canonical constructor of {@code recordType}.
     *
     * @param recordType the record class
     * @return its canonical constructor
     * @throws NoSuchMethodException if {@code recordType} is not a record
     */
    private static Constructor<?> canonical(Class<?> recordType) throws NoSuchMethodException {
        Class<?>[] types = Arrays.stream(recordType.getRecordComponents())
                .map(RecordComponent::getType)
                .toArray(Class<?>[]::new);
        return recordType.getDeclaredConstructor(types);
    }

    /**
     * Describes an expected violation as {@code parameter Annotation}.
     *
     * @param parameter  the parameter name
     * @param constraint the constraint annotation type
     * @return the description
     */
    private static String violation(String parameter, Class<? extends Annotation> constraint) {
        return parameter + VIOLATION_SEPARATOR + constraint.getSimpleName();
    }

    /**
     * Describes each actual violation the same way as {@code violation}, using the last node of its path.
     *
     * @param violations the violations reported by the validator
     * @param <T>        the validated type
     * @return the descriptions
     */
    private static <T> Set<String> describe(Set<ConstraintViolation<T>> violations) {
        return violations.stream()
                .map(found -> violation(lastNodeName(found.getPropertyPath()),
                        found.getConstraintDescriptor().getAnnotation().annotationType()))
                .collect(Collectors.toSet());
    }

    /**
     * Returns the name of the last node of {@code path}, i.e. the parameter or field that failed.
     *
     * @param path the violation path
     * @return the last node's name
     */
    private static String lastNodeName(Path path) {
        return StreamSupport.stream(path.spliterator(), false)
                .reduce((first, second) -> second)
                .map(Path.Node::getName)
                .orElseThrow();
    }
}
