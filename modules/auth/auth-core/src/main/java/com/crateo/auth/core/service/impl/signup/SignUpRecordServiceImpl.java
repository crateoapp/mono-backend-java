package com.crateo.auth.core.service.impl.signup;

import static com.crateo.auth.core.constant.signup.SignUpConstants.MSG_SIGN_UP_CLAIM_LOST;
import static com.crateo.auth.core.constant.user.UserConstants.ALL_LOCATIONS_ID;
import static com.crateo.platform.core.persistence.PersistenceConstants.NO_ROWS_CHANGED;

import com.crateo.auth.core.config.AuthTransactional;
import com.crateo.auth.core.entity.AppUser;
import com.crateo.auth.core.entity.Membership;
import com.crateo.auth.core.entity.MembershipRole;
import com.crateo.auth.core.entity.SignUp;
import com.crateo.auth.core.enums.SignUpStatus;
import com.crateo.auth.core.model.signup.NewSignUp;
import com.crateo.auth.core.model.signup.SignUpOpenedEvent;
import com.crateo.auth.core.repo.AppUserRepo;
import com.crateo.auth.core.repo.MembershipRepo;
import com.crateo.auth.core.repo.MembershipRoleRepo;
import com.crateo.auth.core.repo.SignUpRepo;
import com.crateo.auth.core.service.signup.SignUpRecordService;
import com.crateo.platform.contracts.id.Ids;
import com.crateo.platform.contracts.security.Role;
import java.time.Clock;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;

/**
 * The {@code SignUpRecordService} implementation; its behaviour, constraints and method documentation live on the
 * interface. The parent rows are flushed before their children ({@code saveAndFlush}), since the foreign keys
 * reference them by plain ID columns that Hibernate's insert ordering doesn't see.
 */
@Service
public class SignUpRecordServiceImpl implements SignUpRecordService {

    private static final Logger log = LoggerFactory.getLogger(SignUpRecordServiceImpl.class);

    private final Clock clock;
    private final SignUpRepo signUpRepo;
    private final AppUserRepo appUserRepo;
    private final MembershipRepo membershipRepo;
    private final MembershipRoleRepo membershipRoleRepo;
    private final ApplicationEventPublisher eventPublisher;

    /**
     * Creates the service.
     *
     * @param clock              the clock that stamps each row
     * @param signUpRepo         the sign-up rows
     * @param appUserRepo        the user rows
     * @param membershipRepo     the membership rows
     * @param membershipRoleRepo the membership role rows
     * @param eventPublisher     publishes {@code SignUpOpenedEvent} inside the opening transaction
     */
    public SignUpRecordServiceImpl(
            Clock clock,
            SignUpRepo signUpRepo,
            AppUserRepo appUserRepo,
            MembershipRepo membershipRepo,
            MembershipRoleRepo membershipRoleRepo,
            ApplicationEventPublisher eventPublisher
    ) {
        this.clock = clock;
        this.signUpRepo = signUpRepo;
        this.appUserRepo = appUserRepo;
        this.membershipRepo = membershipRepo;
        this.membershipRoleRepo = membershipRoleRepo;
        this.eventPublisher = eventPublisher;
    }

    @Override
    @AuthTransactional
    public Optional<UUID> open(NewSignUp newSignUp) {
        if (appUserRepo.existsByEmail(newSignUp.identity().email())) {
            return Optional.empty();
        }
        Instant now = clock.instant();
        UUID userId = Ids.newId();
        UUID signUpId = Ids.newId();
        UUID businessId = Ids.newId();
        appUserRepo.saveAndFlush(new AppUser(userId, now, newSignUp.identity(), newSignUp.passwordHash()));
        signUpRepo.save(new SignUp(signUpId, now, userId, businessId, newSignUp.businessName()));
        eventPublisher.publishEvent(new SignUpOpenedEvent(signUpId));
        log.info("Opened sign-up {} for business {} ({})", signUpId, businessId, newSignUp.businessName());
        return Optional.of(userId);
    }

    @Override
    @AuthTransactional
    public SignUpStatus createOwner(SignUp signUp) {
        Instant now = clock.instant();
        UUID membershipId = Ids.newId();
        membershipRepo.saveAndFlush(new Membership(membershipId, signUp.getBusinessId(), signUp.getUserId(), now));
        membershipRoleRepo.save(new MembershipRole(Ids.newId(), membershipId, signUp.getBusinessId(),
                ALL_LOCATIONS_ID, Role.OWNER));
        SignUpStatus membershipCreated = advance(signUp, SignUpStatus.LOCATION_CREATED,
                SignUpStatus.MEMBERSHIP_CREATED);
        log.info("Created Owner membership {} of business {} for sign-up {}", membershipId, signUp.getBusinessId(),
                signUp.getId());
        return membershipCreated;
    }

    @Override
    public SignUpStatus advance(SignUp signUp, SignUpStatus from, SignUpStatus to) {
        int changed = signUpRepo.advance(signUp.getId(), to.name(), clock.instant(), from.name(), signUp.getAttempts());
        if (changed == NO_ROWS_CHANGED) {
            throw new IllegalStateException(String.format(MSG_SIGN_UP_CLAIM_LOST, signUp.getId(), to));
        }
        return to;
    }
}
