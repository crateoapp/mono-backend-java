package com.crateo.customer.api.event;

import static com.crateo.customer.api.CustomerApiConstants.AGGREGATE_BUSINESS;
import static com.crateo.customer.api.CustomerApiConstants.BUSINESS_LOGO_CHANGED_VERSION;
import static com.crateo.customer.api.CustomerApiConstants.EVENT_BUSINESS_LOGO_CHANGED;
import static com.crateo.customer.api.CustomerApiConstants.TOPIC_BUSINESS_LOGO_CHANGED;
import static com.crateo.platform.contracts.Constants.FIELD_BUSINESS_ID;
import static com.crateo.platform.contracts.Constants.MSG_REQUIRED;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import com.crateo.platform.contracts.error.CommonErrorCode;
import com.crateo.platform.contracts.error.CrateoException;
import com.crateo.platform.contracts.id.Ids;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@code BusinessLogoChanged}: the event's routing metadata, a removed logo, and the argument its
 * constructor refuses.
 */
class BusinessLogoChangedTest {

    private static final UUID BUSINESS_ID = Ids.newId();

    /**
     * Verifies the event keeps its logo and is routed by its business: type, version, aggregate and topic come from
     * {@code CustomerApiConstants}, the aggregate ID is the business ID.
     */
    @Test
    void describesItsRouting() {
        UUID logoFileId = Ids.newId();

        BusinessLogoChanged event = new BusinessLogoChanged(BUSINESS_ID, logoFileId);

        assertThat(event.logoFileId()).isEqualTo(logoFileId);
        assertThat(event.eventType()).isEqualTo(EVENT_BUSINESS_LOGO_CHANGED);
        assertThat(event.eventVersion()).isEqualTo(BUSINESS_LOGO_CHANGED_VERSION);
        assertThat(event.aggregateType()).isEqualTo(AGGREGATE_BUSINESS);
        assertThat(event.aggregateId()).isEqualTo(BUSINESS_ID.toString());
        assertThat(event.topic()).isEqualTo(TOPIC_BUSINESS_LOGO_CHANGED);
    }

    /**
     * Verifies a removed logo is announced with no file.
     */
    @Test
    void acceptsARemovedLogo() {
        BusinessLogoChanged event = new BusinessLogoChanged(BUSINESS_ID, null);

        assertThat(event.logoFileId()).isNull();
    }

    /**
     * Verifies a {@code null} business is rejected with {@code COMMON_VALIDATION_FAILED} and {@code MSG_REQUIRED}.
     */
    @Test
    @SuppressWarnings("DataFlowIssue")
    void rejectsNullBusiness() {
        Throwable thrown = catchThrowable(() -> new BusinessLogoChanged(null, null));

        assertThat(thrown).isInstanceOf(CrateoException.class)
                .hasMessage(String.format(MSG_REQUIRED, FIELD_BUSINESS_ID));
        assertThat(((CrateoException) thrown).errorCode()).isEqualTo(CommonErrorCode.VALIDATION_FAILED);
    }
}
