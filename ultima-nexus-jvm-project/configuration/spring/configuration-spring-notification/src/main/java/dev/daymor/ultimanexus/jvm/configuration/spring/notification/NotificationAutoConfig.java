/*
 * Copyright (C) 2025 daymor.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package dev.daymor.ultimanexus.jvm.configuration.spring.notification;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.mail.javamail.JavaMailSender;

import dev.daymor.ultimanexus.jvm.application.contract.notification.Notification;
import dev.daymor.ultimanexus.jvm.application.contract.notification.NotificationPort;
import dev.daymor.ultimanexus.jvm.application.contract.notification.NotificationResult;
import dev.daymor.ultimanexus.jvm.application.contract.notification.ReactiveNotificationPort;
import dev.daymor.ultimanexus.jvm.infrastructure.notification.mail.MailNotificationSender;
import dev.daymor.ultimanexus.jvm.infrastructure.notification.reactive.OffloadingReactiveNotificationSender;

/**
 * Spring Boot auto-configuration that wires the framework's notification
 * channel backends.
 *
 * <p>
 * Registers the mail backend as the {@link NotificationPort} when the
 * mail channel is configured, so an application that sends notifications
 * has a port to inject without declaring one. The bean is conditional on
 * the absence of an application-supplied port, so a different channel
 * backend or a custom implementation transparently takes over by
 * declaring its own {@code NotificationPort}.
 * </p>
 *
 * <p>
 * The backend is registered only when a {@link JavaMailSender} bean is
 * available and an origin address is configured. An application that
 * does not send mail therefore gets no mail backend rather than a failed
 * context, and one that configures the channel without an origin address
 * is told what is missing instead of failing at the first send.
 * </p>
 *
 * <p>
 * When no channel backend and no application-supplied port is present, a
 * logging port is registered instead, so an entity that declares a
 * notification send starts and runs without a configured backend. That
 * port delivers nothing and logs a warning for every send, so the missing
 * backend is visible rather than silent — the application chooses a real
 * backend by putting its module on the classpath and configuring it.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    NotificationProperties
 * @since  0.9.0
 */
@AutoConfiguration(afterName = MailAutoConfigNames.MAIL_SENDER)
@ConditionalOnClass(JavaMailSender.class)
@EnableConfigurationProperties(NotificationProperties.class)
public class NotificationAutoConfig {

    /**
     * Registers the mail backend as the default notification port over
     * the application's configured mail transport.
     *
     * @param  javaMailSender the application's configured mail
     *                        transport.
     * @param  properties     the bound
     *                        {@code ultima-nexus.notification.*}
     *                        properties.
     * @return                the default notification port.
     */
    @Bean
    @ConditionalOnBean(JavaMailSender.class)
    @ConditionalOnMissingBean
    @ConditionalOnProperty(prefix = "ultima-nexus.notification.mail", name = "from")
    public NotificationPort ultimaNexusMailNotificationPort(
        final JavaMailSender javaMailSender, final NotificationProperties properties) {

        final NotificationProperties.Mail mail = properties.mail();

        if (mail == null || mail.from() == null) {

            throw new IllegalStateException(
                "The mail notification channel requires an origin address in 'ultima-nexus.notification.mail.from'");
        }
        return new MailNotificationSender(javaMailSender, mail.from());
    }

    /**
     * Registers the logging port used when no channel backend and no
     * application-supplied port is present, so a notification send starts
     * and runs without a configured backend.
     *
     * @return the logging notification port.
     */
    @Bean
    @ConditionalOnMissingBean(NotificationPort.class)
    public NotificationPort ultimaNexusLoggingNotificationPort() {

        return new LoggingNotificationPort();
    }

    /**
     * Registers the reactive notification port over whichever blocking
     * port is in force, so a reactive application has one to inject.
     *
     * <p>
     * The {@link NotificationPort} it delegates to is injected rather than
     * asserted with a bean condition: within one auto-configuration class
     * a {@code @ConditionalOnBean} is evaluated before the sibling
     * {@code @Bean} methods have registered anything, so conditioning on
     * the port meant this bean was skipped on exactly the applications
     * that needed it. Injecting it instead makes the dependency an
     * ordering constraint the container resolves, and the port is always
     * present because this class registers a logging fallback when
     * nothing else does. Registered only on a reactive application: a
     * servlet application injects the blocking port directly and gains
     * nothing from the indirection.
     * </p>
     *
     * <p>
     * The channels whose providers speak REST have a genuinely
     * non-blocking sender and should use it. This bean exists for the
     * ones that do not — SMTP above all, whose client API is synchronous
     * — where the alternative is a reactive application blocking an
     * event-loop thread on the send.
     * </p>
     *
     * @param  notificationPort the blocking port to delegate to.
     * @return                  the reactive notification port.
     */
    @Bean
    @ConditionalOnMissingBean(ReactiveNotificationPort.class)
    @ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.REACTIVE)
    public ReactiveNotificationPort ultimaNexusReactiveNotificationPort(final NotificationPort notificationPort) {

        return new OffloadingReactiveNotificationSender(notificationPort);
    }

    /**
     * The notification port used when nothing else provides one. It
     * delivers nowhere and logs a warning for each send, so an entity that
     * declares a notification send runs while the missing backend stays
     * visible in the logs rather than silent.
     *
     * @author Malcolm Rozé
     * @since  0.9.0
     */
    private static final class LoggingNotificationPort implements NotificationPort {

        /** Logs the undelivered send. */
        private static final Logger LOG = LoggerFactory.getLogger(LoggingNotificationPort.class);

        @Override
        public NotificationResult notify(final Notification notification) {

            if (LOG.isWarnEnabled()) {

                LOG.warn(
                    "No notification backend is configured; dropping a {} notification to {} recipient(s). "
                        + "Add a channel backend module and configure it to deliver notifications.",
                    notification.channel(), notification.recipients().size());
            }
            return NotificationResult.failed(notification.channel(), "No notification backend is configured");
        }
    }
}
