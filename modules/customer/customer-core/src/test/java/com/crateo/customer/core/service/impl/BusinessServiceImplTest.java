package com.crateo.customer.core.service.impl;

import static com.crateo.customer.core.CustomerTestFixtures.BUSINESS_NAME;
import static com.crateo.customer.core.CustomerTestFixtures.CLOCK;
import static com.crateo.customer.core.CustomerTestFixtures.NOW;
import static com.crateo.customer.core.CustomerTestFixtures.createBusinessCommand;
import static com.crateo.customer.core.constant.BusinessConstants.DEFAULT_CURRENCY;
import static com.crateo.customer.core.constant.BusinessConstants.OPERATION_CREATE_BUSINESS;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.crateo.customer.api.dto.command.CreateBusinessCommand;
import com.crateo.customer.api.dto.result.CreateBusinessResult;
import com.crateo.customer.core.entity.Business;
import com.crateo.customer.core.repo.BusinessRepo;
import com.crateo.platform.core.idempotency.CommandIdempotency;
import java.util.function.Supplier;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.stubbing.OngoingStubbing;

/**
 * Unit tests for {@code BusinessServiceImpl}: the first call stores the business through {@code CommandIdempotency};
 * a repeat returns the stored result without touching the repository.
 */
class BusinessServiceImplTest {

    private static final String PADDED_NAME = "  " + BUSINESS_NAME + "  ";
    private static final int WORK_ARGUMENT = 4;

    private final BusinessRepo businessRepo = mock(BusinessRepo.class);
    private final CommandIdempotency commandIdempotency = mock(CommandIdempotency.class);
    private final BusinessServiceImpl businessServiceImpl =
            new BusinessServiceImpl(CLOCK, businessRepo, commandIdempotency);

    /**
     * Verifies the first call runs the work under {@code OPERATION_CREATE_BUSINESS} and the command's key, saves the
     * business with the trimmed name, {@code NGN}, the creator and the clock's time, and returns its ID.
     */
    @Test
    void firstCallSavesTheBusiness() {
        CreateBusinessCommand command = createBusinessCommand(PADDED_NAME);
        stubIdempotency(command).thenAnswer(invocation -> invocation.<Supplier<?>>getArgument(WORK_ARGUMENT).get());

        CreateBusinessResult result = businessServiceImpl.create(command);

        ArgumentCaptor<Business> saved = ArgumentCaptor.forClass(Business.class);
        verify(businessRepo).save(saved.capture());
        Business business = saved.getValue();
        assertThat(result).isEqualTo(new CreateBusinessResult(command.businessId()));
        assertThat(business.getId()).isEqualTo(command.businessId());
        assertThat(business.getName()).isEqualTo(BUSINESS_NAME);
        assertThat(business.getCurrency()).isEqualTo(DEFAULT_CURRENCY);
        assertThat(business.getCreatedBy()).isEqualTo(command.createdBy());
        assertThat(business.getCreatedAt()).isEqualTo(NOW);
    }

    /**
     * Verifies a repeat returns the result {@code CommandIdempotency} stored and never saves a second business.
     */
    @Test
    void repeatReturnsStoredResultWithoutSaving() {
        CreateBusinessCommand command = createBusinessCommand(BUSINESS_NAME);
        CreateBusinessResult stored = new CreateBusinessResult(command.businessId());
        stubIdempotency(command).thenReturn(stored);

        CreateBusinessResult result = businessServiceImpl.create(command);

        assertThat(result).isSameAs(stored);
        verifyNoInteractions(businessRepo);
    }

    /**
     * Starts stubbing {@code CommandIdempotency.call} for exactly this command's operation, key, request and result
     * type, so a call with anything else returns {@code null} and fails the test.
     *
     * @param command the command
     * @return the stubbing to complete
     */
    private OngoingStubbing<CreateBusinessResult> stubIdempotency(CreateBusinessCommand command) {
        return when(commandIdempotency.call(eq(OPERATION_CREATE_BUSINESS), eq(command.idempotencyKey()), eq(command),
                eq(CreateBusinessResult.class), any()));
    }
}
