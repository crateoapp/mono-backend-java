package com.crateo.platform.core.idempotency;

import static com.crateo.platform.contracts.idempotency.IdempotencyKeyConstants.FIELD_IDEMPOTENCY_KEY;
import static com.crateo.platform.core.CoreConstants.FIELD_CLOCK;
import static com.crateo.platform.core.CoreConstants.FIELD_JSON_MAPPER;
import static com.crateo.platform.core.CoreConstants.FIELD_REPOSITORY;
import static com.crateo.platform.core.CoreConstants.FIELD_WORK;
import static com.crateo.platform.core.idempotency.IdempotencyConstants.FIELD_OPERATION;
import static com.crateo.platform.core.idempotency.IdempotencyConstants.FIELD_REQUEST;
import static com.crateo.platform.core.idempotency.IdempotencyConstants.FIELD_REQUEST_HASHER;
import static com.crateo.platform.core.idempotency.IdempotencyConstants.FIELD_RESULT_TYPE;
import static com.crateo.platform.core.idempotency.IdempotencyConstants.MAX_OPERATION_LENGTH;
import static com.crateo.platform.core.idempotency.IdempotencyConstants.MSG_IDEMPOTENCY_KEY_REUSED;
import static com.crateo.platform.core.idempotency.IdempotencyConstants.MSG_IDEMPOTENCY_RESPONSE_MISSING;

import com.crateo.platform.contracts.Guards;
import com.crateo.platform.contracts.error.CommonErrorCode;
import com.crateo.platform.contracts.error.CrateoException;
import com.crateo.platform.contracts.idempotency.IdempotencyKey;
import com.crateo.platform.core.persistence.ModuleTransactions;
import com.crateo.platform.core.tenant.TenantContext;
import com.crateo.platform.core.retention.AbstractRetainedRecords;
import com.crateo.platform.core.retention.RetainedTable;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.security.MessageDigest;
import java.time.Clock;
import java.util.Optional;
import java.util.function.BiFunction;
import java.util.function.Supplier;
import javax.sql.DataSource;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.validation.annotation.Validated;
import tools.jackson.databind.json.JsonMapper;

/**
 * Makes a module's commands idempotent: the first call with a given tenant, operation and {@code IdempotencyKey}
 * runs the work and stores its result in the module's {@code idempotency_record} table; every later call with the
 * same request returns that stored result without running the work again. One instance per module that takes
 * commands, built by {@code IdempotencyFactory}; the SQL lives in {@code IdempotencyRecordRepository}.
 *
 * <p>Call it inside the module's transaction, around the whole command. The record is claimed first, so a concurrent
 * duplicate waits for the first call's transaction and then replays its result; if the transaction rolls back
 * (including when the work throws), the record goes too and a retry runs normally. Failures are never stored.
 *
 * <p>{@code @Validated}: Spring checks the method constraints through a proxy, so this stays a plain non-final class.
 * The constructor is called with {@code new}, so its constraints are documentation and the {@code Guards} checks
 * enforce them.
 */
@Validated
public class CommandIdempotency extends AbstractRetainedRecords {

    private static final Logger log = LoggerFactory.getLogger(CommandIdempotency.class);

    private final JsonMapper jsonMapper;
    private final RequestHasher requestHasher;
    private final Clock clock;
    private final IdempotencyRecordRepository idempotencyRecordRepository;

    /**
     * Creates the command idempotency of {@code module}; only {@code IdempotencyFactory} calls this.
     *
     * @param module                      the module, e.g. {@code inventory}
     * @param dataSource                  the module's pool, whose transaction every record must join
     * @param idempotencyRecordRepository reads and writes {@code idempotency_record} on {@code dataSource}
     * @param jsonMapper                  stores and reads back results
     * @param requestHasher               fingerprints requests
     * @param clock                       gives {@code created_at}
     * @throws CrateoException with {@code COMMON_VALIDATION_FAILED} when {@code module} is blank or any other argument
     *                         is null
     */
    CommandIdempotency(@NotBlank String module, @NotNull DataSource dataSource,
                       @NotNull IdempotencyRecordRepository idempotencyRecordRepository,
                       @NotNull JsonMapper jsonMapper, @NotNull RequestHasher requestHasher, @NotNull Clock clock) {
        super(module, dataSource, RetainedTable.IDEMPOTENCY_RECORD);
        Guards.requireNonNull(idempotencyRecordRepository, FIELD_REPOSITORY);
        Guards.requireNonNull(jsonMapper, FIELD_JSON_MAPPER);
        Guards.requireNonNull(requestHasher, FIELD_REQUEST_HASHER);
        Guards.requireNonNull(clock, FIELD_CLOCK);
        this.idempotencyRecordRepository = idempotencyRecordRepository;
        this.jsonMapper = jsonMapper;
        this.requestHasher = requestHasher;
        this.clock = clock;
    }

    /**
     * Runs {@code work} once per tenant, {@code operation} and {@code key}: checks the arguments, that a transaction of
     * this module is active and that a tenant is set, then claims the record. On the first call it runs {@code work},
     * stores its result as JSON and returns it. On a repeat with the same {@code request} it returns the stored result,
     * read back as {@code resultType}, without running {@code work}.
     *
     * @param operation  the command's stable name, e.g. {@code inventory.issue-stock}
     * @param key        the command's idempotency key
     * @param request    the command; a repeat must be equal to it
     * @param resultType the result's class, used to read a stored result back
     * @param work       the command's work, run at most once per key
     * @param <R>        the result type, a record or other JSON-serialisable value
     * @return the result of the first call
     * @throws CrateoException       with {@code COMMON_VALIDATION_FAILED} when {@code operation} is blank or
     *                               longer than its column, or another argument is null; with
     *                               {@code COMMON_IDEMPOTENCY_KEY_REUSED} when {@code key} was already used for
     *                               {@code operation} with a different request
     * @throws IllegalStateException when no transaction of this module is active, or no tenant is set
     */
    public <R extends @Nullable Object> R call(@NotBlank @Size(max = MAX_OPERATION_LENGTH) String operation,
                                               @NotNull IdempotencyKey key, @NotNull Object request,
                                               @NotNull Class<R> resultType, @NotNull Supplier<R> work) {
        requireValid(operation, key, request);
        Guards.requireNonNull(resultType, FIELD_RESULT_TYPE);
        Guards.requireNonNull(work, FIELD_WORK);
        return execute(operation, key, request, work, (id, stored) -> replay(id, stored, resultType));
    }

    /**
     * Runs {@code work}, which returns nothing, once per tenant, {@code operation} and {@code key}, with the same
     * checks and rules as {@code call}: the first call runs {@code work} and stores JSON {@code null} as the response;
     * a repeat with the same {@code request} returns without running it.
     *
     * @param operation the command's stable name, e.g. {@code inventory.release-reservation}
     * @param key       the command's idempotency key
     * @param request   the command; a repeat must be equal to it
     * @param work      the command's work, run at most once per key
     * @throws CrateoException       with {@code COMMON_VALIDATION_FAILED} when {@code operation} is blank or
     *                               longer than its column, or another argument is null; with
     *                               {@code COMMON_IDEMPOTENCY_KEY_REUSED} when {@code key} was already used for
     *                               {@code operation} with a different request
     * @throws IllegalStateException when no transaction of this module is active, or no tenant is set
     */
    public void run(@NotBlank @Size(max = MAX_OPERATION_LENGTH) String operation, @NotNull IdempotencyKey key,
                    @NotNull Object request, @NotNull Runnable work) {
        requireValid(operation, key, request);
        Guards.requireNonNull(work, FIELD_WORK);
        this.<@Nullable Void>execute(operation, key, request, () -> {
            work.run();
            return null;
        }, (id, stored) -> null);
    }

    /**
     * Checks the arguments every call shares.
     *
     * @param operation the operation
     * @param key       the idempotency key
     * @param request   the request
     * @throws CrateoException with {@code COMMON_VALIDATION_FAILED} when {@code operation} is blank or too long, or
     *                         {@code key} or {@code request} is null
     */
    private static void requireValid(String operation, IdempotencyKey key, Object request) {
        Guards.requireNotBlank(operation, FIELD_OPERATION);
        Guards.requireMaxLength(operation, MAX_OPERATION_LENGTH, FIELD_OPERATION);
        Guards.requireNonNull(key, FIELD_IDEMPOTENCY_KEY);
        Guards.requireNonNull(request, FIELD_REQUEST);
    }

    /**
     * The flow {@code call} and {@code run} share, after their argument checks: checks the transaction and tenant,
     * hashes {@code request} and claims the record. On the first call it runs {@code work}, stores its result and
     * returns it; on a repeat it checks the stored request matches and returns what {@code onRepeat} makes of the
     * stored record, without running {@code work}.
     *
     * @param operation the operation
     * @param key       the idempotency key
     * @param request   the request
     * @param work      the command's work
     * @param onRepeat  turns the stored record into the result of a repeat
     * @param <R>       the result type
     * @return the result
     * @throws CrateoException       with {@code COMMON_IDEMPOTENCY_KEY_REUSED} when the stored request differs
     * @throws IllegalStateException when no transaction of this module is active, or no tenant is set
     */
    private <R extends @Nullable Object> R execute(String operation, IdempotencyKey key, Object request,
                                                   Supplier<R> work, BiFunction<RecordId, StoredRecord, R> onRepeat) {
        ModuleTransactions.requireActive(module(), dataSource());
        RecordId id = new RecordId(TenantContext.current(), operation, key);
        byte[] requestHash = requestHasher.hash(request);
        if (claim(id, requestHash)) {
            R result = work.get();
            idempotencyRecordRepository.storeResponse(id, jsonMapper.writeValueAsString(result));
            return result;
        }
        return onRepeat.apply(id, requireSameRequest(id, requestHash));
    }

    /**
     * Claims the record for this call, logging when the key was already used.
     *
     * @param id          the record's key
     * @param requestHash the request's hash
     * @return {@code true} when this is the first call, {@code false} for a repeat
     */
    private boolean claim(RecordId id, byte[] requestHash) {
        boolean claimed = idempotencyRecordRepository.claim(id, requestHash, clock.instant());
        if (!claimed) {
            log.debug("Replaying {} for key {} in {}", id.operation(), id.key(), module());
        }
        return claimed;
    }

    /**
     * Reads the existing record and checks it was made for the same request. A different request is logged as a
     * warning: the client reused a key, a bug that can hide a double submission.
     *
     * @param id          the record's key
     * @param requestHash this request's hash
     * @return the stored record
     * @throws CrateoException with {@code COMMON_IDEMPOTENCY_KEY_REUSED} when the stored request differs
     */
    private StoredRecord requireSameRequest(RecordId id, byte[] requestHash) {
        StoredRecord stored = idempotencyRecordRepository.find(id);
        if (!MessageDigest.isEqual(stored.requestHash(), requestHash)) {
            log.atWarn().setMessage("Idempotency key {} reused for {} with a different request in {}")
                    .addArgument(id::key).addArgument(id::operation).addArgument(this::module)
                    .log();
            throw new CrateoException(CommonErrorCode.IDEMPOTENCY_KEY_REUSED,
                    String.format(MSG_IDEMPOTENCY_KEY_REUSED, id.key(), id.operation()));
        }
        return stored;
    }

    /**
     * Returns the stored result of a repeat, read back as {@code resultType}.
     *
     * @param id         the record's key, for the message
     * @param stored     the stored record
     * @param resultType the result's class
     * @param <R>        the result type
     * @return the stored result
     * @throws IllegalStateException when the record has no response, which only a manual edit can cause
     */
    private <R extends @Nullable Object> R replay(RecordId id, StoredRecord stored, Class<R> resultType) {
        String response = Optional.ofNullable(stored.response()).orElseThrow(() -> new IllegalStateException(
                String.format(MSG_IDEMPOTENCY_RESPONSE_MISSING, id.operation(), id.key())));
        return jsonMapper.readValue(response, resultType);
    }
}
