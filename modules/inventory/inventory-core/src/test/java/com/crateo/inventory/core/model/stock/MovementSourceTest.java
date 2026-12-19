package com.crateo.inventory.core.model.stock;

import static com.crateo.inventory.core.InventoryTestFixtures.assertValidationFailure;
import static com.crateo.inventory.core.constant.stock.StockConstants.FIELD_SOURCE_ID;
import static com.crateo.inventory.core.constant.stock.StockConstants.FIELD_SOURCE_TYPE;
import static com.crateo.platform.contracts.Constants.MSG_REQUIRED;
import static org.assertj.core.api.Assertions.assertThat;

import com.crateo.inventory.core.enums.SourceType;
import com.crateo.platform.contracts.id.Ids;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@code MovementSource}: the arguments its constructor refuses.
 */
class MovementSourceTest {

    private static final UUID ID = Ids.newId();

    /**
     * Verifies a source keeps its type and document.
     */
    @Test
    void keepsTheDocument() {
        MovementSource source = new MovementSource(SourceType.TRANSFER, ID);

        assertThat(source.type()).isEqualTo(SourceType.TRANSFER);
        assertThat(source.id()).isEqualTo(ID);
    }

    /**
     * Verifies a {@code null} type or document is rejected naming it.
     */
    @Test
    @SuppressWarnings("DataFlowIssue")
    void rejectsInvalidArguments() {
        assertValidationFailure(() -> new MovementSource(null, ID),
                String.format(MSG_REQUIRED, FIELD_SOURCE_TYPE));
        assertValidationFailure(() -> new MovementSource(SourceType.TRANSFER, null),
                String.format(MSG_REQUIRED, FIELD_SOURCE_ID));
    }
}
