package com.crateo.notification.core.config;

import static com.crateo.notification.core.constant.EmailConstants.NOTIFICATION_EMAIL_FROM;
import static com.crateo.notification.core.constant.EmailConstants.TEMPLATE_PREFIX;
import static com.crateo.notification.core.constant.EmailConstants.TEXT_TEMPLATE_PATTERN;

import jakarta.mail.internet.InternetAddress;
import java.io.UnsupportedEncodingException;
import java.nio.charset.StandardCharsets;
import java.util.Set;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.thymeleaf.ITemplateEngine;
import org.thymeleaf.TemplateEngine;
import org.thymeleaf.templatemode.TemplateMode;
import org.thymeleaf.templateresolver.ClassLoaderTemplateResolver;

/**
 * Wires NotificationModule's email beans: its settings, the Thymeleaf engine that renders email templates, and the
 * sender's address.
 */
@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(NotificationProperties.class)
public class NotificationConfiguration {

    /**
     * Creates the engine that renders email templates from the classpath, under {@code templates/email/}. A name
     * ending {@code .txt} is read in TEXT mode; any other in HTML mode, which escapes every value it writes. Templates
     * are parsed once and cached; a missing one fails when it is first rendered.
     *
     * @return the template engine
     */
    @Bean
    ITemplateEngine notificationTemplateEngine() {
        ClassLoaderTemplateResolver resolver = new ClassLoaderTemplateResolver();
        resolver.setPrefix(TEMPLATE_PREFIX);
        resolver.setTemplateMode(TemplateMode.HTML);
        resolver.setTextTemplateModePatterns(Set.of(TEXT_TEMPLATE_PATTERN));
        resolver.setCharacterEncoding(StandardCharsets.UTF_8.name());
        resolver.setCheckExistence(true);
        resolver.setCacheable(true);
        TemplateEngine engine = new TemplateEngine();
        engine.setTemplateResolver(resolver);
        return engine;
    }

    /**
     * Creates the sender of every email, from {@code crateo.notification.email.from-address} and {@code from-name}.
     * Built once at startup, so a bad value stops the app instead of failing every send.
     *
     * @param properties the notification settings
     * @return the sender's address with its display name
     * @throws UnsupportedEncodingException never in practice, since the name is encoded as UTF-8
     */
    @Bean(name = NOTIFICATION_EMAIL_FROM)
    InternetAddress notificationEmailFrom(NotificationProperties properties) throws UnsupportedEncodingException {
        NotificationProperties.Email email = properties.email();
        return new InternetAddress(email.fromAddress(), email.fromName(), StandardCharsets.UTF_8.name());
    }
}
