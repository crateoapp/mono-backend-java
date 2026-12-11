package com.crateo.notification.core.config;

import static com.crateo.notification.core.NotificationTestFixtures.PROPERTIES;
import static com.crateo.notification.core.NotificationTestFixtures.properties;
import static com.crateo.notification.core.constant.EmailConstants.DEFAULT_EMAIL_FROM_ADDRESS;
import static com.crateo.notification.core.constant.EmailConstants.DEFAULT_EMAIL_FROM_NAME;
import static org.assertj.core.api.Assertions.assertThat;

import jakarta.mail.internet.InternetAddress;
import java.util.Map;
import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@code NotificationConfiguration}'s sender address: built from the settings, with a display name
 * that may hold any character.
 */
class NotificationConfigurationTest {

    private static final String FROM_NAME_SETTING = "email.from-name";
    private static final String NON_ASCII_NAME = "Crateo Ọjà";

    private final NotificationConfiguration notificationConfiguration = new NotificationConfiguration();

    /**
     * Verifies the default sender is {@code DEFAULT_EMAIL_FROM_ADDRESS} with the name {@code DEFAULT_EMAIL_FROM_NAME}.
     *
     * @throws Exception never; the name is encoded as UTF-8
     */
    @Test
    void defaultSender() throws Exception {
        InternetAddress from = notificationConfiguration.notificationEmailFrom(PROPERTIES);

        assertThat(from.getAddress()).isEqualTo(DEFAULT_EMAIL_FROM_ADDRESS);
        assertThat(from.getPersonal()).isEqualTo(DEFAULT_EMAIL_FROM_NAME);
    }

    /**
     * Verifies a display name outside ASCII is kept, since it is encoded as UTF-8.
     *
     * @throws Exception never; the name is encoded as UTF-8
     */
    @Test
    void keepsNonAsciiName() throws Exception {
        InternetAddress from = notificationConfiguration.notificationEmailFrom(
                properties(Map.of(FROM_NAME_SETTING, NON_ASCII_NAME)));

        assertThat(from.getPersonal()).isEqualTo(NON_ASCII_NAME);
    }
}
