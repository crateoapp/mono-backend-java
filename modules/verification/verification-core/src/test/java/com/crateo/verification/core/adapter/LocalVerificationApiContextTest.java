package com.crateo.verification.core.adapter;

import static com.crateo.platform.contracts.Constants.SHA_256_BYTES;
import static com.crateo.platform.core.CoreConstants.MODE_LOCAL;
import static com.crateo.verification.core.VerificationTestFixtures.CLOCK;
import static com.crateo.verification.core.VerificationTestFixtures.PROPERTIES;
import static com.crateo.verification.core.VerificationTestFixtures.TOKEN_HASH;
import static com.crateo.verification.core.VerificationTestFixtures.inviteCommand;
import static com.crateo.verification.core.VerificationTestFixtures.resetCommand;
import static com.crateo.verification.core.VerificationTestFixtures.startCommand;
import static com.crateo.verification.core.constant.VerificationConstants.VERIFICATION_MODE_PROPERTY;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;

import com.crateo.notification.api.NotificationApi;
import com.crateo.notification.api.enums.EmailTemplate;
import com.crateo.platform.contracts.id.Ids;
import com.crateo.platform.core.idempotency.CommandIdempotency;
import com.crateo.verification.api.VerificationApi;
import com.crateo.verification.api.dto.command.StartEmailVerificationCommand;
import com.crateo.verification.api.dto.command.StartInviteCommand;
import com.crateo.verification.api.dto.command.StartPasswordResetCommand;
import com.crateo.verification.core.component.VerificationTokens;
import com.crateo.verification.core.repo.VerificationChallengeRepo;
import com.crateo.verification.core.service.ChallengeEmailService;
import com.crateo.verification.core.service.VerificationChallengeService;
import com.crateo.verification.core.service.impl.ChallengeEmailServiceImpl;
import com.crateo.verification.core.service.impl.VerificationChallengeServiceImpl;
import jakarta.validation.ConstraintViolationException;
import java.util.Arrays;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.aop.support.AopUtils;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.boot.validation.autoconfigure.ValidationAutoConfiguration;

/**
 * Tests {@code LocalVerificationApi} and the two services as Spring builds them: the adapter is registered only in
 * {@code local} mode, and each bean checks its arguments through method validation before any work starts, including
 * the length of the token hash that only the Jakarta constraint expresses.
 */
class LocalVerificationApiContextTest {

    private static final String MODE_REMOTE = "remote";
    private static final String PROPERTY_FORMAT = "%s=%s";

    private final ChallengeEmailService challengeEmailService = mock(ChallengeEmailService.class);
    private final VerificationChallengeService verificationChallengeService = mock(VerificationChallengeService.class);
    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(ValidationAutoConfiguration.class))
            .withUserConfiguration(LocalVerificationApi.class)
            .withBean(ChallengeEmailService.class, () -> challengeEmailService)
            .withBean(VerificationChallengeService.class, () -> verificationChallengeService);

    /**
     * Verifies the adapter is the {@code VerificationApi} when no mode is set, and is a CGLIB proxy, which
     * {@code @Validated} needs.
     */
    @Test
    void registeredByDefault() {
        runner.run(context -> assertThat(AopUtils.isCglibProxy(context.getBean(VerificationApi.class))).isTrue());
    }

    /**
     * Verifies the adapter is registered in {@code local} mode.
     */
    @Test
    void registeredInLocalMode() {
        runner.withPropertyValues(String.format(PROPERTY_FORMAT, VERIFICATION_MODE_PROPERTY, MODE_LOCAL))
                .run(context -> assertThat(context).hasSingleBean(VerificationApi.class));
    }

    /**
     * Verifies the adapter stays out of the context in any other mode, where a remote client takes its place.
     */
    @Test
    void absentInOtherModes() {
        runner.withPropertyValues(String.format(PROPERTY_FORMAT, VERIFICATION_MODE_PROPERTY, MODE_REMOTE))
                .run(context -> assertThat(context).doesNotHaveBean(VerificationApi.class));
    }

    /**
     * Verifies each port method rejects a {@code null} argument through method validation, before either service
     * runs.
     */
    @Test
    @SuppressWarnings("DataFlowIssue")
    void portRejectsNullArguments() {
        runner.run(context -> {
            VerificationApi verificationApi = context.getBean(VerificationApi.class);

            assertThatThrownBy(() -> verificationApi.startEmailVerification(null))
                    .isInstanceOf(ConstraintViolationException.class);
            assertThatThrownBy(() -> verificationApi.startAccountExistsVerification(null))
                    .isInstanceOf(ConstraintViolationException.class);
            assertThatThrownBy(() -> verificationApi.startPasswordReset(null))
                    .isInstanceOf(ConstraintViolationException.class);
            assertThatThrownBy(() -> verificationApi.usePasswordReset(null))
                    .isInstanceOf(ConstraintViolationException.class);
            assertThatThrownBy(() -> verificationApi.startInvite(null))
                    .isInstanceOf(ConstraintViolationException.class);
            assertThatThrownBy(() -> verificationApi.useInvite(null))
                    .isInstanceOf(ConstraintViolationException.class);
            assertThatThrownBy(() -> verificationApi.verifyEmail(null))
                    .isInstanceOf(ConstraintViolationException.class);
            assertThatThrownBy(() -> verificationApi.checkToken(null))
                    .isInstanceOf(ConstraintViolationException.class);
            assertThatThrownBy(() -> verificationApi.checkInvite(null))
                    .isInstanceOf(ConstraintViolationException.class);
            verifyNoInteractions(challengeEmailService, verificationChallengeService);
        });
    }

    /**
     * Verifies {@code VerificationChallengeServiceImpl} rejects {@code null} arguments and a token hash one byte off
     * {@code SHA_256_BYTES} through method validation, before any work starts.
     */
    @Test
    @SuppressWarnings("DataFlowIssue")
    void challengeServiceRejectsInvalidArguments() {
        CommandIdempotency commandIdempotency = mock(CommandIdempotency.class);
        VerificationChallengeRepo verificationChallengeRepo = mock(VerificationChallengeRepo.class);
        UUID challengeId = Ids.newId();
        StartEmailVerificationCommand command = startCommand(Ids.newId());
        StartPasswordResetCommand resetCommand = resetCommand(Ids.newId());
        StartInviteCommand inviteCommand = inviteCommand(Ids.newId());
        byte[] shortHash = Arrays.copyOf(TOKEN_HASH, SHA_256_BYTES - 1);
        byte[] longHash = Arrays.copyOf(TOKEN_HASH, SHA_256_BYTES + 1);
        new ApplicationContextRunner()
                .withConfiguration(AutoConfigurations.of(ValidationAutoConfiguration.class))
                .withBean(VerificationChallengeServiceImpl.class, () -> new VerificationChallengeServiceImpl(CLOCK,
                        PROPERTIES, verificationChallengeRepo, commandIdempotency))
                .run(context -> {
                    VerificationChallengeService proxiedService = context.getBean(VerificationChallengeService.class);

                    assertThatThrownBy(() -> proxiedService.issueEmailVerification(null, command, TOKEN_HASH))
                            .isInstanceOf(ConstraintViolationException.class);
                    assertThatThrownBy(() -> proxiedService.issueEmailVerification(challengeId, null, TOKEN_HASH))
                            .isInstanceOf(ConstraintViolationException.class);
                    assertThatThrownBy(() -> proxiedService.issueEmailVerification(challengeId, command, null))
                            .isInstanceOf(ConstraintViolationException.class);
                    assertThatThrownBy(() -> proxiedService.issueEmailVerification(challengeId, command, shortHash))
                            .isInstanceOf(ConstraintViolationException.class);
                    assertThatThrownBy(() -> proxiedService.issueEmailVerification(challengeId, command, longHash))
                            .isInstanceOf(ConstraintViolationException.class);
                    assertThatThrownBy(() -> proxiedService.issuePasswordReset(null, resetCommand, TOKEN_HASH))
                            .isInstanceOf(ConstraintViolationException.class);
                    assertThatThrownBy(() -> proxiedService.issuePasswordReset(challengeId, null, TOKEN_HASH))
                            .isInstanceOf(ConstraintViolationException.class);
                    assertThatThrownBy(() -> proxiedService.issuePasswordReset(challengeId, resetCommand, shortHash))
                            .isInstanceOf(ConstraintViolationException.class);
                    assertThatThrownBy(() -> proxiedService.issueInvite(null, inviteCommand, TOKEN_HASH))
                            .isInstanceOf(ConstraintViolationException.class);
                    assertThatThrownBy(() -> proxiedService.issueInvite(challengeId, null, TOKEN_HASH))
                            .isInstanceOf(ConstraintViolationException.class);
                    assertThatThrownBy(() -> proxiedService.issueInvite(challengeId, inviteCommand, shortHash))
                            .isInstanceOf(ConstraintViolationException.class);
                    assertThatThrownBy(() -> proxiedService.verifyEmail(null))
                            .isInstanceOf(ConstraintViolationException.class);
                    assertThatThrownBy(() -> proxiedService.usePasswordReset(null))
                            .isInstanceOf(ConstraintViolationException.class);
                    assertThatThrownBy(() -> proxiedService.useInvite(null))
                            .isInstanceOf(ConstraintViolationException.class);
                    assertThatThrownBy(() -> proxiedService.check(null))
                            .isInstanceOf(ConstraintViolationException.class);
                    assertThatThrownBy(() -> proxiedService.checkInvite(null))
                            .isInstanceOf(ConstraintViolationException.class);
                    verifyNoInteractions(commandIdempotency, verificationChallengeRepo);
                });
    }

    /**
     * Verifies {@code ChallengeEmailServiceImpl} rejects a {@code null} command or template through method
     * validation, before a token is generated.
     */
    @Test
    @SuppressWarnings("DataFlowIssue")
    void emailServiceRejectsNullArguments() {
        StartEmailVerificationCommand command = startCommand(Ids.newId());
        VerificationTokens verificationTokens = mock(VerificationTokens.class);
        new ApplicationContextRunner()
                .withConfiguration(AutoConfigurations.of(ValidationAutoConfiguration.class))
                .withBean(ChallengeEmailServiceImpl.class, () -> new ChallengeEmailServiceImpl(PROPERTIES,
                        mock(NotificationApi.class), verificationTokens, verificationChallengeService))
                .run(context -> {
                    ChallengeEmailService proxiedService = context.getBean(ChallengeEmailService.class);

                    assertThatThrownBy(() -> proxiedService.startEmailVerification(null,
                            EmailTemplate.EMAIL_VERIFICATION))
                            .isInstanceOf(ConstraintViolationException.class);
                    assertThatThrownBy(() -> proxiedService.startEmailVerification(command, null))
                            .isInstanceOf(ConstraintViolationException.class);
                    assertThatThrownBy(() -> proxiedService.startPasswordReset(null))
                            .isInstanceOf(ConstraintViolationException.class);
                    assertThatThrownBy(() -> proxiedService.startInvite(null))
                            .isInstanceOf(ConstraintViolationException.class);
                    verifyNoInteractions(verificationTokens, verificationChallengeService);
                });
    }
}
