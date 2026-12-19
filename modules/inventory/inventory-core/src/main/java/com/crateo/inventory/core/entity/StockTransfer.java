package com.crateo.inventory.core.entity;

import static com.crateo.inventory.core.constant.stock.StockConstants.FIELD_REQUEST;
import static com.crateo.inventory.core.constant.transfer.TransferConstants.ATTRIBUTE_TRANSFER;
import static com.crateo.inventory.core.constant.transfer.TransferConstants.COLUMN_FROM_LOCATION_ID;
import static com.crateo.inventory.core.constant.transfer.TransferConstants.COLUMN_NOTE;
import static com.crateo.inventory.core.constant.transfer.TransferConstants.COLUMN_RECEIVED_AT;
import static com.crateo.inventory.core.constant.transfer.TransferConstants.COLUMN_RECEIVED_BY;
import static com.crateo.inventory.core.constant.transfer.TransferConstants.COLUMN_SENT_AT;
import static com.crateo.inventory.core.constant.transfer.TransferConstants.COLUMN_SENT_BY;
import static com.crateo.inventory.core.constant.transfer.TransferConstants.COLUMN_TO_LOCATION_ID;
import static com.crateo.inventory.core.constant.transfer.TransferConstants.FIELD_RECEIVED_QTY;
import static com.crateo.inventory.core.constant.transfer.TransferConstants.TABLE_STOCK_TRANSFER;
import static com.crateo.platform.contracts.Constants.FIELD_BUSINESS_ID;
import static com.crateo.platform.contracts.Constants.FIELD_USER_ID;
import static com.crateo.platform.core.persistence.PersistenceConstants.COLUMN_BUSINESS_ID;
import static com.crateo.platform.core.persistence.PersistenceConstants.COLUMN_ID;
import static com.crateo.platform.core.persistence.PersistenceConstants.COLUMN_STATUS;
import static com.crateo.platform.core.persistence.PersistenceConstants.COLUMN_VERSION;
import static com.crateo.platform.core.persistence.PersistenceConstants.ENUM_COLUMN_LENGTH;
import static com.crateo.platform.core.persistence.PersistenceConstants.FIELD_ID;
import static com.crateo.platform.core.persistence.PersistenceConstants.FIELD_NOW;

import com.crateo.inventory.core.enums.TransferStatus;
import com.crateo.inventory.core.model.transfer.NewTransferLine;
import com.crateo.inventory.core.model.transfer.SendTransferCommand;
import com.crateo.platform.contracts.Guards;
import com.crateo.platform.core.persistence.AssignedIdEntity;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.hibernate.annotations.TenantId;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

/**
 * Stock sent from one location to another, mapped to {@code stock_transfer}: in transit ({@code SENT}) until the
 * destination receives it. The status is stored as the {@code TransferStatus} name. Its lines hold what was sent, at
 * what cost, and what arrived.
 */
@Entity
@Table(name = TABLE_STOCK_TRANSFER)
public class StockTransfer extends AssignedIdEntity {

    @Id
    @Column(name = COLUMN_ID, nullable = false, updatable = false)
    private UUID id;

    @TenantId
    @Column(name = COLUMN_BUSINESS_ID, nullable = false, updatable = false)
    private UUID businessId;

    @Column(name = COLUMN_FROM_LOCATION_ID, nullable = false, updatable = false)
    private UUID fromLocationId;

    @Column(name = COLUMN_TO_LOCATION_ID, nullable = false, updatable = false)
    private UUID toLocationId;

    @Column(name = COLUMN_STATUS, nullable = false, length = ENUM_COLUMN_LENGTH)
    private String status;

    @Column(name = COLUMN_NOTE, updatable = false)
    private @Nullable String note;

    @Column(name = COLUMN_SENT_BY, nullable = false, updatable = false)
    private UUID sentBy;

    @Column(name = COLUMN_SENT_AT, nullable = false, updatable = false)
    private Instant sentAt;

    @Column(name = COLUMN_RECEIVED_BY)
    private @Nullable UUID receivedBy;

    @Column(name = COLUMN_RECEIVED_AT)
    private @Nullable Instant receivedAt;

    @Version
    @Column(name = COLUMN_VERSION, nullable = false)
    private long version;

    @SuppressWarnings("FieldMayBeFinal")
    @OneToMany(mappedBy = ATTRIBUTE_TRANSFER, cascade = CascadeType.PERSIST)
    private List<StockTransferLine> lines = new ArrayList<>();

    /**
     * Required by JPA.
     */
    protected StockTransfer() {
    }

    /**
     * Creates a transfer in transit without lines; add them with {@code addLine} before saving.
     *
     * @param id         the primary key (UUIDv7)
     * @param businessId the business, the tenant
     * @param command    the locations, user and note
     * @param sentAt     when it was sent
     * @throws com.crateo.platform.contracts.error.CrateoException with {@code COMMON_VALIDATION_FAILED} when an
     *                                                             argument is null
     */
    public StockTransfer(
            @NotNull UUID id,
            @NotNull UUID businessId,
            @NotNull @Valid SendTransferCommand command,
            @NotNull Instant sentAt
    ) {
        Guards.requireNonNull(id, FIELD_ID);
        Guards.requireNonNull(businessId, FIELD_BUSINESS_ID);
        Guards.requireNonNull(command, FIELD_REQUEST);
        Guards.requireNonNull(sentAt, FIELD_NOW);
        this.id = id;
        this.businessId = businessId;
        this.fromLocationId = command.fromLocationId();
        this.toLocationId = command.toLocationId();
        this.status = TransferStatus.SENT.name();
        this.note = command.note();
        this.sentBy = command.userId();
        this.sentAt = sentAt;
    }

    /**
     * Adds a line to the transfer.
     *
     * @param lineId the line's primary key (UUIDv7)
     * @param line   the product, quantity and cost
     * @throws com.crateo.platform.contracts.error.CrateoException with {@code COMMON_VALIDATION_FAILED} when an
     *                                                             argument is null
     */
    public void addLine(@NotNull UUID lineId, @NotNull @Valid NewTransferLine line) {
        lines.add(new StockTransferLine(lineId, this, line));
    }

    /**
     * Marks the transfer received, and records how much of each line arrived; the version moves on when the change
     * is flushed.
     *
     * @param userId         the user who received it
     * @param at             when it was received
     * @param receivedByLine the base units that arrived, by product; a line missing here arrived in full
     * @throws com.crateo.platform.contracts.error.CrateoException with {@code COMMON_VALIDATION_FAILED} when an
     *                                                             argument is null or a line received more than was
     *                                                             sent
     */
    public void markReceived(
            @NotNull UUID userId,
            @NotNull Instant at,
            @NotNull Map<UUID, Long> receivedByLine
    ) {
        Guards.requireNonNull(userId, FIELD_USER_ID);
        Guards.requireNonNull(at, FIELD_NOW);
        Guards.requireNonNull(receivedByLine, FIELD_RECEIVED_QTY);
        lines.forEach(line -> line.receive(receivedByLine.getOrDefault(line.getProductId(), line.getQtyBaseSent())));
        this.status = TransferStatus.RECEIVED.name();
        this.receivedBy = userId;
        this.receivedAt = at;
    }

    @Override
    public @NonNull UUID getId() {
        return id;
    }

    /**
     * Returns the business.
     *
     * @return the {@code businessId}
     */
    public UUID getBusinessId() {
        return businessId;
    }

    /**
     * Returns the location the stock left.
     *
     * @return the {@code fromLocationId}
     */
    public UUID getFromLocationId() {
        return fromLocationId;
    }

    /**
     * Returns the location the stock goes to.
     *
     * @return the {@code toLocationId}
     */
    public UUID getToLocationId() {
        return toLocationId;
    }

    /**
     * Returns where the transfer stands.
     *
     * @return the {@code status} as a {@code TransferStatus}
     */
    public TransferStatus getStatus() {
        return TransferStatus.valueOf(status);
    }

    /**
     * Returns the note for the receiver.
     *
     * @return the {@code note}, or {@code null} when none was given
     */
    public @Nullable String getNote() {
        return note;
    }

    /**
     * Returns the user who sent it.
     *
     * @return the {@code sentBy}
     */
    public UUID getSentBy() {
        return sentBy;
    }

    /**
     * Returns when it was sent.
     *
     * @return the {@code sentAt}
     */
    public Instant getSentAt() {
        return sentAt;
    }

    /**
     * Returns the user who received it.
     *
     * @return the {@code receivedBy}, or {@code null} while in transit
     */
    public @Nullable UUID getReceivedBy() {
        return receivedBy;
    }

    /**
     * Returns when it was received.
     *
     * @return the {@code receivedAt}, or {@code null} while in transit
     */
    public @Nullable Instant getReceivedAt() {
        return receivedAt;
    }

    /**
     * Returns the number of changes made to the transfer.
     *
     * @return the {@code version}
     */
    public long getVersion() {
        return version;
    }

    /**
     * Returns the lines.
     *
     * @return an unmodifiable view of the lines
     */
    public List<StockTransferLine> getLines() {
        return List.copyOf(lines);
    }
}
