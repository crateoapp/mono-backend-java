package com.crateo.inventory.core.model.transfer;

import static com.crateo.inventory.core.InventoryTestFixtures.assertValidationFailure;
import static com.crateo.platform.contracts.Constants.FIELD_LOCATION_ID;
import static com.crateo.platform.contracts.Constants.MSG_REQUIRED;
import static com.crateo.platform.core.persistence.PersistenceConstants.FIELD_PAGE_REQUEST;
import static org.assertj.core.api.Assertions.assertThat;

import com.crateo.inventory.core.enums.TransferStatus;
import com.crateo.platform.contracts.id.Ids;
import com.crateo.platform.contracts.page.CursorPageRequest;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@code TransferQuery}: the arguments its constructor refuses; the status is optional.
 */
class TransferQueryTest {

    private static final UUID LOCATION_ID = Ids.newId();

    /**
     * Verifies a query is accepted with and without a status.
     */
    @Test
    void statusIsOptional() {
        assertThat(new TransferQuery(LOCATION_ID, null, CursorPageRequest.first()).status()).isNull();
        assertThat(new TransferQuery(LOCATION_ID, TransferStatus.SENT, CursorPageRequest.first()).status())
                .isEqualTo(TransferStatus.SENT);
    }

    /**
     * Verifies a {@code null} location or page is rejected naming it.
     */
    @Test
    @SuppressWarnings("DataFlowIssue")
    void rejectsInvalidArguments() {
        assertValidationFailure(() -> new TransferQuery(null, null, CursorPageRequest.first()),
                String.format(MSG_REQUIRED, FIELD_LOCATION_ID));
        assertValidationFailure(() -> new TransferQuery(LOCATION_ID, null, null),
                String.format(MSG_REQUIRED, FIELD_PAGE_REQUEST));
    }
}
