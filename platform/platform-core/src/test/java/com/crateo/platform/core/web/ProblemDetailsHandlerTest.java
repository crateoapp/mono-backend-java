package com.crateo.platform.core.web;

import static com.crateo.platform.contracts.Constants.MSG_BLANK;
import static com.crateo.platform.core.web.ProblemConstants.DETAIL_INTERNAL_ERROR;
import static com.crateo.platform.core.web.ProblemConstants.DETAIL_INVALID_REQUEST;
import static com.crateo.platform.core.web.ProblemConstants.DETAIL_UNREADABLE_BODY;
import static com.crateo.platform.core.web.ProblemConstants.FIELD_UNNAMED;
import static com.crateo.platform.core.web.ProblemConstants.MSG_INVALID_VALUE;
import static com.crateo.platform.core.web.ProblemConstants.MSG_ONE_OF;
import static com.crateo.platform.core.web.ProblemConstants.PROBLEM_CODE;
import static com.crateo.platform.core.web.ProblemConstants.PROBLEM_ERRORS;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.crateo.platform.contracts.Guards;
import com.crateo.platform.contracts.error.CommonErrorCode;
import com.crateo.platform.contracts.error.CrateoException;
import com.crateo.platform.contracts.error.ModuleCallException;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.Path;
import jakarta.validation.Valid;
import jakarta.validation.Validator;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import org.apache.commons.lang3.StringUtils;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.TypeMismatchException;
import org.springframework.core.MethodParameter;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.mock.http.MockHttpInputMessage;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.validation.BeanPropertyBindingResult;
import org.springframework.validation.FieldError;
import org.springframework.validation.beanvalidation.LocalValidatorFactoryBean;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.context.request.ServletWebRequest;
import tools.jackson.databind.exc.InvalidFormatException;

/**
 * Tests {@code ProblemDetailsHandler} through Spring MVC with a test-only controller that triggers each failure.
 * Every response must be an RFC 9457 problem with a stable {@code code} and the request path as {@code instance},
 * and must never echo rejected values or internal messages.
 */
class ProblemDetailsHandlerTest {

    private static final String CRATEO_PATH = "/test/crateo";
    private static final String MODULE_DOWN_PATH = "/test/module-down";
    private static final String BODY_PATH = "/test/body";
    private static final String PARAM_PATH = "/test/param";
    private static final String QUERY_PATH = "/test/query";
    private static final String SORT_DIR_PARAM = "sortDir";
    private static final String SORT_DIRECTION_NAMES = "ASC, DESC";
    private static final String GUARDED_PATH = "/test/guarded";
    private static final String VIOLATION_PATH = "/test/violation";
    private static final String UNEXPECTED_PATH = "/test/unexpected";
    private static final String BODY_AND_PARAM_PATH = "/test/body-and-param";
    private static final String SIZE_PARAM = "size";
    private static final String INVALID_SIZE = "0";
    private static final String VALID_SIZE = "1";
    private static final String BODY_METHOD = "body";
    private static final String OBJECT_NAME = "body";
    private static final String GLOBAL_ERROR_CODE = "inconsistent";
    private static final String GLOBAL_ERROR_MESSAGE = "name and quantity do not match";
    private static final String FIELD_ERROR_MESSAGE = "must not be blank";
    private static final String FIELD_NAME = "name";
    private static final String FIELD_QUANTITY = "quantity";
    private static final String FIELD_VALUE = "value";
    private static final String SECRET_NAME = "secret-customer-name";
    private static final String CONFLICT_DETAIL = "Product SKU-1 already exists";
    private static final String MODULE_DOWN_DETAIL = "Inventory is unavailable";
    private static final String INTERNAL_MESSAGE = "connection string jdbc:mysql://internal-host";
    private static final String INVALID_BODY = "{\"name\":\"   \",\"quantity\":0}";
    private static final String SECRET_BODY = "{\"name\":\"" + SECRET_NAME + "\",\"quantity\":0}";
    private static final String MALFORMED_BODY = "{\"name\":";
    private static final String UNKNOWN_SHADE = "MAUVE";
    private static final String UNKNOWN_SHADE_JSON = "\"" + UNKNOWN_SHADE + "\"";
    private static final String UNKNOWN_SHADE_BODY = "{\"items\":[{\"shade\":" + UNKNOWN_SHADE_JSON + "}]}";
    private static final String TEXT_QUANTITY_BODY = "{\"name\":\"a\",\"quantity\":\"many\"}";
    private static final String SHADE_FIELD_PATH = "items[0].shade";
    private static final String SHADE_NAMES = "LIGHT, DARK";
    private static final String SHADES_PATH = "/test/shades";
    private static final String SHADE_PATH = "/test/shade";
    private static final String JSON_FIRST_ERROR_MESSAGE = "$.errors[0].message";
    private static final String BLANK_GUARDED_BODY = "{\"value\":\"   \"}";
    private static final String PLAIN_TEXT = "plain text";
    private static final int MIN_QUANTITY = 1;
    private static final int MIN_SIZE = 1;
    private static final int INVALID_QUANTITY = 0;

    private static final String JSON_STATUS = "$.status";
    private static final String JSON_CODE = "$.code";
    private static final String JSON_DETAIL = "$.detail";
    private static final String JSON_INSTANCE = "$.instance";
    private static final String JSON_ERROR_FIELDS = "$.errors[*].field";
    private static final String JSON_FIRST_ERROR_FIELD = "$.errors[0].field";

    private static LocalValidatorFactoryBean validator;
    private static MockMvc mvc;

    /**
     * Builds Spring MVC around the test controller with the handler as its only advice and Bean Validation enabled.
     */
    @BeforeAll
    static void setUp() {
        validator = new LocalValidatorFactoryBean();
        validator.afterPropertiesSet();
        mvc = MockMvcBuilders.standaloneSetup(new TestController(validator))
                .setControllerAdvice(new ProblemDetailsHandler())
                .setValidator(validator)
                .build();
    }

    /**
     * Closes the validator factory.
     */
    @AfterAll
    static void tearDown() {
        validator.close();
    }

    /**
     * Verifies a {@code CrateoException} keeps its own status, {@code code} and detail, with the request path as
     * {@code instance}.
     *
     * @throws Exception when the request fails
     */
    @Test
    void crateoExceptionKeepsItsCode() throws Exception {
        expectProblem(mvc.perform(get(CRATEO_PATH)), CommonErrorCode.CONFLICT, CONFLICT_DETAIL, CRATEO_PATH);
    }

    /**
     * Verifies a {@code ModuleCallException} is reported as {@code COMMON_MODULE_UNAVAILABLE}.
     *
     * @throws Exception when the request fails
     */
    @Test
    void moduleCallExceptionIsModuleUnavailable() throws Exception {
        expectProblem(mvc.perform(get(MODULE_DOWN_PATH)), CommonErrorCode.MODULE_UNAVAILABLE, MODULE_DOWN_DETAIL,
                MODULE_DOWN_PATH);
    }

    /**
     * Verifies an invalid {@code @Valid} body lists every invalid field under {@code errors}.
     *
     * @throws Exception when the request fails
     */
    @Test
    void invalidBodyListsFieldErrors() throws Exception {
        expectProblem(postJson(BODY_PATH, INVALID_BODY), CommonErrorCode.VALIDATION_FAILED, DETAIL_INVALID_REQUEST,
                BODY_PATH)
                .andExpect(jsonPath(JSON_ERROR_FIELDS, containsInAnyOrder(FIELD_NAME, FIELD_QUANTITY)));
    }

    /**
     * Verifies the rejected value never appears in a validation response, since it may be personal data.
     *
     * @throws Exception when the request fails
     */
    @Test
    void validationResponseNeverEchoesRejectedValue() throws Exception {
        postJson(BODY_PATH, SECRET_BODY)
                .andExpect(status().isBadRequest())
                .andExpect(content().string(not(containsString(SECRET_NAME))));
    }

    /**
     * Verifies an invalid controller parameter is reported against the parameter's name.
     *
     * @throws Exception when the request fails
     */
    @Test
    void invalidParameterIsNamed() throws Exception {
        expectProblem(mvc.perform(get(PARAM_PATH).param(SIZE_PARAM, INVALID_SIZE)), CommonErrorCode.VALIDATION_FAILED,
                DETAIL_INVALID_REQUEST, PARAM_PATH)
                .andExpect(jsonPath(JSON_FIRST_ERROR_FIELD).value(SIZE_PARAM));
    }

    /**
     * Verifies that when method validation covers an invalid {@code @Valid} body (because another parameter has a
     * constraint), each invalid field of the body is listed by its field name, not the parameter name.
     *
     * @throws Exception when the request fails
     */
    @Test
    void invalidBodyUnderMethodValidationListsFieldErrors() throws Exception {
        ResultActions result = mvc.perform(post(BODY_AND_PARAM_PATH).param(SIZE_PARAM, VALID_SIZE)
                .contentType(MediaType.APPLICATION_JSON).content(INVALID_BODY));

        expectProblem(result, CommonErrorCode.VALIDATION_FAILED, DETAIL_INVALID_REQUEST, BODY_AND_PARAM_PATH)
                .andExpect(jsonPath(JSON_ERROR_FIELDS, containsInAnyOrder(FIELD_NAME, FIELD_QUANTITY)));
    }

    /**
     * Verifies an error on the whole body rather than one field (e.g. a class-level constraint) is reported against
     * the body's object name, with its message.
     *
     * @throws Exception when the test method cannot be found
     */
    @Test
    void globalBodyErrorIsReportedAgainstObjectName() throws Exception {
        BeanPropertyBindingResult errors = bindingResult();
        errors.reject(GLOBAL_ERROR_CODE, GLOBAL_ERROR_MESSAGE);

        assertThat(violationsOf(invalidBody(errors)))
                .containsExactly(new FieldViolation(OBJECT_NAME, GLOBAL_ERROR_MESSAGE));
    }

    /**
     * Verifies a field error without a message gets the fixed {@code MSG_INVALID_VALUE} instead of an empty one.
     *
     * @throws Exception when the test method cannot be found
     */
    @Test
    void fieldErrorWithoutMessageGetsFixedMessage() throws Exception {
        BeanPropertyBindingResult errors = bindingResult();
        errors.addError(new FieldError(OBJECT_NAME, FIELD_NAME, null));

        assertThat(violationsOf(invalidBody(errors)))
                .containsExactly(new FieldViolation(FIELD_NAME, MSG_INVALID_VALUE));
    }

    /**
     * Verifies a query parameter naming no constant of its enum is a field error listing the allowed values, never
     * echoing the rejected value or the converter's message.
     *
     * @throws Exception when the request fails
     */
    @Test
    void unknownEnumQueryValueListsAllowedValues() throws Exception {
        expectProblem(mvc.perform(get(QUERY_PATH).param(SORT_DIR_PARAM, UNKNOWN_SHADE)),
                CommonErrorCode.VALIDATION_FAILED, DETAIL_INVALID_REQUEST, QUERY_PATH)
                .andExpect(jsonPath(JSON_FIRST_ERROR_FIELD).value(SORT_DIR_PARAM))
                .andExpect(jsonPath(JSON_FIRST_ERROR_MESSAGE).value(String.format(MSG_ONE_OF, SORT_DIRECTION_NAMES)))
                .andExpect(content().string(not(containsString(UNKNOWN_SHADE))));
    }

    /**
     * Verifies a query parameter that can't be converted to a number gets {@code MSG_INVALID_VALUE}, never the
     * rejected value.
     *
     * @throws Exception when the request fails
     */
    @Test
    void unconvertibleQueryValueGetsFixedMessage() throws Exception {
        expectProblem(mvc.perform(get(QUERY_PATH).param(SIZE_PARAM, SECRET_NAME)), CommonErrorCode.VALIDATION_FAILED,
                DETAIL_INVALID_REQUEST, QUERY_PATH)
                .andExpect(jsonPath(JSON_FIRST_ERROR_FIELD).value(SIZE_PARAM))
                .andExpect(jsonPath(JSON_FIRST_ERROR_MESSAGE).value(MSG_INVALID_VALUE))
                .andExpect(content().string(not(containsString(SECRET_NAME))));
    }

    /**
     * Verifies a query parameter that breaks its constraint is reported against its field.
     *
     * @throws Exception when the request fails
     */
    @Test
    void outOfRangeQueryValueIsNamed() throws Exception {
        expectProblem(mvc.perform(get(QUERY_PATH).param(SIZE_PARAM, INVALID_SIZE)), CommonErrorCode.VALIDATION_FAILED,
                DETAIL_INVALID_REQUEST, QUERY_PATH)
                .andExpect(jsonPath(JSON_FIRST_ERROR_FIELD).value(SIZE_PARAM));
    }

    /**
     * Verifies a binding failure that wraps no type mismatch gets {@code MSG_INVALID_VALUE}, not its own message.
     *
     * @throws Exception when the test method cannot be found
     */
    @Test
    void bindingFailureWithoutTypeMismatchGetsFixedMessage() throws Exception {
        BeanPropertyBindingResult errors = bindingResult();
        errors.addError(new FieldError(OBJECT_NAME, FIELD_NAME, SECRET_NAME, true, null, null, INTERNAL_MESSAGE));

        assertThat(violationsOf(invalidBody(errors)))
                .containsExactly(new FieldViolation(FIELD_NAME, MSG_INVALID_VALUE));
    }

    /**
     * Verifies a type mismatch with no known target type gets {@code MSG_INVALID_VALUE}.
     *
     * @throws Exception when the test method cannot be found
     */
    @Test
    void typeMismatchWithoutTargetTypeGetsFixedMessage() throws Exception {
        FieldError error = new FieldError(OBJECT_NAME, FIELD_NAME, SECRET_NAME, true, null, null, INTERNAL_MESSAGE);
        error.wrap(new TypeMismatchException(SECRET_NAME, null));
        BeanPropertyBindingResult errors = bindingResult();
        errors.addError(error);

        assertThat(violationsOf(invalidBody(errors)))
                .containsExactly(new FieldViolation(FIELD_NAME, MSG_INVALID_VALUE));
    }

    /**
     * Verifies a constraint violation whose property path has no named node (e.g. a class-level constraint) is
     * reported against {@code FIELD_UNNAMED}.
     */
    @Test
    void violationWithoutNamedPathIsUnnamed() {
        ResponseEntity<ProblemDetail> response = handleViolation(violation(null, FIELD_ERROR_MESSAGE));

        assertThat(violationsOf(response)).containsExactly(new FieldViolation(FIELD_UNNAMED, FIELD_ERROR_MESSAGE));
    }

    /**
     * Verifies a constraint violation with a blank message gets the fixed {@code MSG_INVALID_VALUE}.
     */
    @Test
    void violationWithBlankMessageGetsFixedMessage() {
        ResponseEntity<ProblemDetail> response = handleViolation(violation(FIELD_NAME, StringUtils.SPACE));

        assertThat(violationsOf(response)).containsExactly(new FieldViolation(FIELD_NAME, MSG_INVALID_VALUE));
    }

    /**
     * Verifies a contract type's guard that rejects a value during JSON reading is reported with its own message,
     * not a generic parse error.
     *
     * @throws Exception when the request fails
     */
    @Test
    void guardFailureInsideBodyIsReportedAsIs() throws Exception {
        expectProblem(postJson(GUARDED_PATH, BLANK_GUARDED_BODY), CommonErrorCode.VALIDATION_FAILED,
                String.format(MSG_BLANK, FIELD_VALUE), GUARDED_PATH);
    }

    /**
     * Verifies malformed JSON gets a fixed detail, never the parser's message (the case that crashed when the null
     * fallback was missing).
     *
     * @throws Exception when the request fails
     */
    @Test
    void malformedBodyGetsFixedDetail() throws Exception {
        expectProblem(postJson(BODY_PATH, MALFORMED_BODY), CommonErrorCode.VALIDATION_FAILED, DETAIL_UNREADABLE_BODY,
                BODY_PATH);
    }

    /**
     * Verifies an unknown enum value inside a list is a field error at its indexed path listing the allowed values,
     * never echoing the rejected value.
     *
     * @throws Exception when the request fails
     */
    @Test
    void unknownEnumValueListsAllowedValues() throws Exception {
        expectProblem(postJson(SHADES_PATH, UNKNOWN_SHADE_BODY), CommonErrorCode.VALIDATION_FAILED,
                DETAIL_INVALID_REQUEST, SHADES_PATH)
                .andExpect(jsonPath(JSON_FIRST_ERROR_FIELD).value(SHADE_FIELD_PATH))
                .andExpect(jsonPath(JSON_FIRST_ERROR_MESSAGE).value(String.format(MSG_ONE_OF, SHADE_NAMES)))
                .andExpect(content().string(not(containsString(UNKNOWN_SHADE))));
    }

    /**
     * Verifies an unknown enum value that is the whole body is reported against {@code FIELD_UNNAMED}.
     *
     * @throws Exception when the request fails
     */
    @Test
    void unknownEnumBodyIsUnnamed() throws Exception {
        expectProblem(postJson(SHADE_PATH, UNKNOWN_SHADE_JSON), CommonErrorCode.VALIDATION_FAILED,
                DETAIL_INVALID_REQUEST, SHADE_PATH)
                .andExpect(jsonPath(JSON_FIRST_ERROR_FIELD).value(FIELD_UNNAMED));
    }

    /**
     * Verifies a badly formatted value of a type other than an enum still gets the fixed unreadable-body detail.
     *
     * @throws Exception when the request fails
     */
    @Test
    void badNumberGetsFixedDetail() throws Exception {
        expectProblem(postJson(BODY_PATH, TEXT_QUANTITY_BODY), CommonErrorCode.VALIDATION_FAILED,
                DETAIL_UNREADABLE_BODY, BODY_PATH);
    }

    /**
     * Verifies a bad-format error with no target type, which a real request cannot produce, gets the fixed
     * unreadable-body detail.
     */
    @Test
    void badFormatWithoutTargetTypeGetsFixedDetail() {
        InvalidFormatException invalid = new InvalidFormatException(null, INTERNAL_MESSAGE, UNKNOWN_SHADE, null);
        HttpMessageNotReadableException exception = new HttpMessageNotReadableException(INTERNAL_MESSAGE, invalid,
                new MockHttpInputMessage(new byte[0]));
        ServletWebRequest request = new ServletWebRequest(
                new MockHttpServletRequest(HttpMethod.POST.name(), BODY_PATH));

        ResponseEntity<Object> response = new ProblemDetailsHandler().handleHttpMessageNotReadable(exception,
                new HttpHeaders(), HttpStatus.BAD_REQUEST, request);

        assertThat(response).isNotNull();
        assertThat(response.getBody()).isInstanceOf(ProblemDetail.class);
        assertThat(((ProblemDetail) response.getBody()).getDetail()).isEqualTo(DETAIL_UNREADABLE_BODY);
    }

    /**
     * Verifies a {@code ConstraintViolationException} from a validated service lists the violated properties.
     *
     * @throws Exception when the request fails
     */
    @Test
    void constraintViolationListsProperties() throws Exception {
        expectProblem(mvc.perform(get(VIOLATION_PATH)), CommonErrorCode.VALIDATION_FAILED, DETAIL_INVALID_REQUEST,
                VIOLATION_PATH)
                .andExpect(jsonPath(JSON_ERROR_FIELDS, containsInAnyOrder(FIELD_NAME, FIELD_QUANTITY)));
    }

    /**
     * Verifies an unexpected exception becomes {@code COMMON_INTERNAL_ERROR} with a fixed detail, never its message.
     *
     * @throws Exception when the request fails
     */
    @Test
    void unexpectedExceptionHidesItsMessage() throws Exception {
        expectProblem(mvc.perform(get(UNEXPECTED_PATH)), CommonErrorCode.INTERNAL_ERROR, DETAIL_INTERNAL_ERROR,
                UNEXPECTED_PATH)
                .andExpect(content().string(not(containsString(INTERNAL_MESSAGE))));
    }

    /**
     * Verifies Spring's own 405 gets a {@code code} and keeps its {@code Allow} header.
     *
     * @throws Exception when the request fails
     */
    @Test
    void methodNotAllowedGetsCodeAndAllowHeader() throws Exception {
        mvc.perform(delete(CRATEO_PATH))
                .andExpect(status().isMethodNotAllowed())
                .andExpect(header().string(HttpHeaders.ALLOW, HttpMethod.GET.name()))
                .andExpect(jsonPath(JSON_CODE).value(CommonErrorCode.METHOD_NOT_ALLOWED.code()))
                .andExpect(jsonPath(JSON_INSTANCE).value(CRATEO_PATH));
    }

    /**
     * Verifies Spring's own 415 gets the {@code COMMON_UNSUPPORTED_MEDIA_TYPE} code.
     *
     * @throws Exception when the request fails
     */
    @Test
    void unsupportedMediaTypeGetsCode() throws Exception {
        mvc.perform(post(BODY_PATH).contentType(MediaType.TEXT_PLAIN).content(PLAIN_TEXT))
                .andExpect(status().isUnsupportedMediaType())
                .andExpect(jsonPath(JSON_CODE).value(CommonErrorCode.UNSUPPORTED_MEDIA_TYPE.code()));
    }

    /**
     * Sends {@code json} to {@code path}.
     *
     * @param path the request path
     * @param json the body
     * @return the result
     * @throws Exception when the request fails
     */
    private static ResultActions postJson(String path, String json) throws Exception {
        return mvc.perform(post(path).contentType(MediaType.APPLICATION_JSON).content(json));
    }

    /**
     * Creates an empty binding result for a {@code Body} named {@code OBJECT_NAME}.
     *
     * @return the binding result
     */
    private static BeanPropertyBindingResult bindingResult() {
        return new BeanPropertyBindingResult(new Body(FIELD_NAME, MIN_QUANTITY), OBJECT_NAME);
    }

    /**
     * Passes a {@code MethodArgumentNotValidException} with {@code errors} for the test controller's body parameter
     * straight to the handler, for errors a real request cannot produce.
     *
     * @param errors the binding errors
     * @return the handler's response
     * @throws NoSuchMethodException when the test controller's body method is missing
     */
    private static @Nullable ResponseEntity<Object> invalidBody(BeanPropertyBindingResult errors)
            throws NoSuchMethodException {
        MethodParameter parameter = new MethodParameter(
                TestController.class.getDeclaredMethod(BODY_METHOD, Body.class), 0);
        ServletWebRequest request = new ServletWebRequest(
                new MockHttpServletRequest(HttpMethod.POST.name(), BODY_PATH));
        return new ProblemDetailsHandler().handleMethodArgumentNotValid(
                new MethodArgumentNotValidException(parameter, errors), new HttpHeaders(), HttpStatus.BAD_REQUEST,
                request);
    }

    /**
     * Passes a {@code ConstraintViolationException} holding {@code violation} straight to the handler.
     *
     * @param violation the violation
     * @return the handler's response
     */
    private static ResponseEntity<ProblemDetail> handleViolation(ConstraintViolation<Object> violation) {
        return new ProblemDetailsHandler().handleConstraintViolation(
                new ConstraintViolationException(Set.of(violation)),
                new MockHttpServletRequest(HttpMethod.GET.name(), VIOLATION_PATH));
    }

    /**
     * Mocks a constraint violation whose property path is one node named {@code name}, with {@code message}.
     *
     * @param name    the node name; {@code null} for an unnamed node
     * @param message the violation message
     * @return the violation
     */
    @SuppressWarnings("unchecked")
    private static ConstraintViolation<Object> violation(@Nullable String name, String message) {
        Path.Node node = mock(Path.Node.class);
        when(node.getName()).thenReturn(name);
        Path path = mock(Path.class);
        when(path.iterator()).thenAnswer(invocation -> List.of(node).iterator());
        ConstraintViolation<Object> violation = mock(ConstraintViolation.class);
        when(violation.getPropertyPath()).thenReturn(path);
        when(violation.getMessage()).thenReturn(message);
        return violation;
    }

    /**
     * Returns the {@code errors} of the problem in {@code response}, asserting the body is a validation problem.
     *
     * @param response the handler's response
     * @return the listed violations
     */
    private static List<Object> violationsOf(@Nullable ResponseEntity<?> response) {
        assertThat(response).isNotNull();
        ProblemDetail problem = (ProblemDetail) response.getBody();
        assertThat(problem).isNotNull();
        assertThat(problem.getProperties()).containsEntry(PROBLEM_CODE, CommonErrorCode.VALIDATION_FAILED.code());
        Object errors = Objects.requireNonNull(problem.getProperties()).get(PROBLEM_ERRORS);
        assertThat(errors).isInstanceOf(List.class);
        return List.copyOf((List<?>) Objects.requireNonNull(errors));
    }

    /**
     * Asserts the response is the problem for {@code errorCode} with {@code detail} at {@code path}.
     *
     * @param result    the response
     * @param errorCode the expected code and status
     * @param detail    the expected detail
     * @param path      the expected {@code instance}
     * @return the result, for further assertions
     * @throws Exception when reading the response fails
     */
    private static ResultActions expectProblem(ResultActions result, CommonErrorCode errorCode, String detail,
                                               String path) throws Exception {
        return result
                .andExpect(status().is(errorCode.httpStatus()))
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath(JSON_STATUS).value(errorCode.httpStatus()))
                .andExpect(jsonPath(JSON_CODE).value(errorCode.code()))
                .andExpect(jsonPath(JSON_DETAIL).value(detail))
                .andExpect(jsonPath(JSON_INSTANCE).value(path));
    }

    /**
     * A request body with constraints, for the {@code @Valid} and constraint-violation cases.
     *
     * @param name     must not be blank
     * @param quantity must be at least one
     */
    record Body(@NotBlank String name, @Min(MIN_QUANTITY) int quantity) {
    }

    /**
     * An enum read from a request body.
     */
    enum Shade { LIGHT, DARK }

    /**
     * A list entry holding an enum.
     *
     * @param shade the shade
     */
    record ShadeItem(Shade shade) {
    }

    /**
     * A body with a list of enum-holding entries, for the nested-path case.
     *
     * @param items the entries
     */
    record Shades(List<ShadeItem> items) {
    }

    /**
     * A contract-style type whose own guard rejects a blank value while JSON is being read.
     *
     * @param value must not be blank
     */
    record Guarded(String value) {

        /**
         * Rejects a blank {@code value} with {@code COMMON_VALIDATION_FAILED}, as contract types do.
         *
         * @param value the value
         */
        Guarded {
            Guards.requireNotBlank(value, FIELD_VALUE);
        }
    }

    /**
     * Test-only endpoints, one per failure.
     */
    @RestController
    static class TestController {

        private final Validator validator;

        /**
         * Creates the controller.
         *
         * @param validator used to produce a real {@code ConstraintViolationException}
         */
        TestController(Validator validator) {
            this.validator = validator;
        }

        /**
         * Throws a {@code CrateoException}.
         */
        @GetMapping(CRATEO_PATH)
        void crateo() {
            throw new CrateoException(CommonErrorCode.CONFLICT, CONFLICT_DETAIL);
        }

        /**
         * Throws a {@code ModuleCallException}.
         */
        @GetMapping(MODULE_DOWN_PATH)
        void moduleDown() {
            throw new ModuleCallException(MODULE_DOWN_DETAIL, null);
        }

        /**
         * Accepts a validated body.
         *
         * @param body the body
         */
        @PostMapping(BODY_PATH)
        void body(@Valid @RequestBody Body body) {
            /* Never reached with invalid input. */
        }

        /**
         * Accepts paging query parameters bound into a validated object.
         *
         * @param query the cursor, size and direction
         */
        @GetMapping(QUERY_PATH)
        void query(@Valid @ModelAttribute CursorPageReq query) {
            /* Never reached with invalid input. */
        }

        /**
         * Accepts a constrained parameter.
         *
         * @param size must be at least one
         */
        @GetMapping(PARAM_PATH)
        void param(@RequestParam @Min(MIN_SIZE) int size) {
            /* Never reached with invalid input. */
        }

        /**
         * Accepts a validated body next to a constrained parameter, so Spring validates the body through method
         * validation instead of the argument resolver.
         *
         * @param body the body
         * @param size must be at least one
         */
        @PostMapping(BODY_AND_PARAM_PATH)
        void bodyAndParam(@Valid @RequestBody Body body, @RequestParam @Min(MIN_SIZE) int size) {
            /* Never reached with invalid input. */
        }

        /**
         * Accepts a body whose type guards itself.
         *
         * @param guarded the body
         */
        @PostMapping(GUARDED_PATH)
        void guarded(@RequestBody Guarded guarded) {
            /* Never reached with invalid input. */
        }

        /**
         * Accepts a list of enum-holding entries.
         *
         * @param shades the body
         */
        @PostMapping(SHADES_PATH)
        void shades(@RequestBody Shades shades) {
            /* Never reached with invalid input. */
        }

        /**
         * Accepts a bare enum as the body.
         *
         * @param shade the body
         */
        @PostMapping(SHADE_PATH)
        void shade(@RequestBody Shade shade) {
            /* Never reached with invalid input. */
        }

        /**
         * Throws the {@code ConstraintViolationException} a validated service would.
         */
        @GetMapping(VIOLATION_PATH)
        void violation() {
            throw new ConstraintViolationException(validator.validate(new Body(StringUtils.EMPTY, INVALID_QUANTITY)));
        }

        /**
         * Throws an exception no handler claims, with an internal message.
         */
        @GetMapping(UNEXPECTED_PATH)
        void unexpected() {
            throw new IllegalStateException(INTERNAL_MESSAGE);
        }
    }
}
