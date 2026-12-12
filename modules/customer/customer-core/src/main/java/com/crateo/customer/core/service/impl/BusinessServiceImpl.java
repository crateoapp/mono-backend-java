package com.crateo.customer.core.service.impl;

import static com.crateo.customer.core.constant.BusinessConstants.DEFAULT_CURRENCY;
import static com.crateo.customer.core.constant.BusinessConstants.DETAIL_BUSINESS_NOT_FOUND;
import static com.crateo.customer.core.constant.BusinessConstants.OPERATION_CREATE_BUSINESS;
import static com.crateo.customer.core.constant.CustomerConstants.CUSTOMER_COMMAND_IDEMPOTENCY;

import com.crateo.customer.api.dto.command.CreateBusinessCommand;
import com.crateo.customer.api.dto.query.BusinessQuery;
import com.crateo.customer.api.dto.result.BusinessResult;
import com.crateo.customer.core.config.CustomerTransactional;
import com.crateo.customer.core.entity.Business;
import com.crateo.customer.core.repo.BusinessRepo;
import com.crateo.customer.core.service.BusinessService;
import com.crateo.platform.contracts.error.CommonErrorCode;
import com.crateo.platform.contracts.error.CrateoException;
import com.crateo.platform.core.idempotency.CommandIdempotency;
import java.time.Clock;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;

/**
 * The {@code BusinessService} implementation; its behaviour, constraints and method documentation live on the
 * interface.
 */
@Service
public class BusinessServiceImpl implements BusinessService {

    private static final Logger log = LoggerFactory.getLogger(BusinessServiceImpl.class);

    private final Clock clock;
    private final BusinessRepo businessRepo;
    private final CommandIdempotency commandIdempotency;

    /**
     * Creates the service.
     *
     * @param clock              the clock that stamps each business
     * @param businessRepo       the business rows
     * @param commandIdempotency the customer module's command idempotency
     */
    public BusinessServiceImpl(
            Clock clock,
            BusinessRepo businessRepo,
            @Qualifier(CUSTOMER_COMMAND_IDEMPOTENCY) CommandIdempotency commandIdempotency
    ) {
        this.businessRepo = businessRepo;
        this.commandIdempotency = commandIdempotency;
        this.clock = clock;
    }

    @Override
    @CustomerTransactional
    public BusinessResult create(CreateBusinessCommand command) {
        return commandIdempotency.call(OPERATION_CREATE_BUSINESS, command.idempotencyKey(), command,
                BusinessResult.class, () -> {
                    String name = command.name().trim();
                    businessRepo.save(new Business(command.businessId(), clock.instant(), command.createdBy(),
                            DEFAULT_CURRENCY, name));
                    log.info("Created business {} ({}) for user {}", command.businessId(), name,
                            command.createdBy());
                    return new BusinessResult(command.businessId(), name);
                });
    }

    @Override
    @CustomerTransactional(readOnly = true)
    public BusinessResult get(BusinessQuery query) {
        return businessRepo.findResultById(query.businessId())
                .orElseThrow(() -> new CrateoException(CommonErrorCode.NOT_FOUND,
                        String.format(DETAIL_BUSINESS_NOT_FOUND, query.businessId())));
    }
}
