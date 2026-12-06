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

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.boot.test.context.runner.ReactiveWebApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.JavaMailSenderImpl;

import dev.daymor.ultimanexus.jvm.application.contract.notification.Notification;
import dev.daymor.ultimanexus.jvm.application.contract.notification.NotificationChannel;
import dev.daymor.ultimanexus.jvm.application.contract.notification.NotificationPort;
import dev.daymor.ultimanexus.jvm.application.contract.notification.NotificationResult;
import dev.daymor.ultimanexus.jvm.application.contract.notification.ReactiveNotificationPort;
import dev.daymor.ultimanexus.jvm.infrastructure.notification.mail.MailNotificationSender;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Boot-context test proving the notification auto-config registers the
 * mail backend when the channel is configured, binds its properties, and
 * backs off when the application supplies its own port.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class NotificationAutoConfigTest {

    /** The configured origin address used across the tests. */
    private static final String FROM = "no-reply@example.com";

    /** The property naming the mail channel's origin address. */
    private static final String FROM_PROPERTY = "ultima-nexus.notification.mail.from=" + FROM;

    /** Boot-context runner with a mail transport and the notification auto-config. */
    private final ApplicationContextRunner runner
        = new ApplicationContextRunner().withBean(JavaMailSender.class, JavaMailSenderImpl::new)
            .withConfiguration(AutoConfigurations.of(NotificationAutoConfig.class));

    @Test
    void shouldRegisterMailBackendWhenChannelIsConfigured() {

        runner.withPropertyValues(FROM_PROPERTY)
            .run(context -> assertThat(context.getBean(NotificationPort.class))
                .isInstanceOf(MailNotificationSender.class));
    }

    @Test
    void shouldBindTheConfiguredOriginAddress() {

        runner.withPropertyValues(FROM_PROPERTY)
            .run(context -> assertThat(context.getBean(NotificationProperties.class).mail())
                .isEqualTo(new NotificationProperties.Mail(FROM)));
    }

    @Test
    void shouldRegisterLoggingPortWhenChannelIsNotConfigured() {

        runner.run(context -> assertThat(context.getBean(NotificationPort.class))
            .isNotInstanceOf(MailNotificationSender.class));
    }

    @Test
    void shouldReportNotDeliveredFromLoggingPortWhenChannelIsNotConfigured() {

        runner.run(context -> assertThat(context.getBean(NotificationPort.class)
            .notify(Notification.of(NotificationChannel.MAIL, "user@example.com", "hi", "body"))
            .delivered()).isFalse());
    }

    @Test
    void shouldBackOffWhenApplicationDeclaresOwnPort() {

        runner.withPropertyValues(FROM_PROPERTY)
            .withUserConfiguration(CustomPortConfig.class)
            .run(context -> assertThat(context).hasSingleBean(NotificationPort.class).hasBean("customPort"));
    }

    @Test
    void shouldRegisterLoggingPortWhenNoMailTransportAvailable() {

        new ApplicationContextRunner().withConfiguration(AutoConfigurations.of(NotificationAutoConfig.class))
            .withPropertyValues(FROM_PROPERTY)
            .run(context -> assertThat(context.getBean(NotificationPort.class))
                .isNotInstanceOf(MailNotificationSender.class));
    }

    private static NotificationResult accept(final Notification notification) {

        return NotificationResult.delivered(notification.channel(), null);
    }

    /**
     * Supplies an application-owned notification port so the auto-config
     * has something to back off from.
     *
     * @author Malcolm Rozé
     * @since  0.9.0
     */
    @Test
    @DisplayName("Should register the reactive port on a reactive application")
    void shouldRegisterReactivePortOnReactiveApplication() {

        // A contract with no reachable implementation is the same as no contract: this framework
        // shipped ReactiveNotificationPort and the module implementing it with nothing registering
        // either, so an application injecting it simply found no bean.
        new ReactiveWebApplicationContextRunner().withBean(JavaMailSender.class, JavaMailSenderImpl::new)
            .withConfiguration(AutoConfigurations.of(NotificationAutoConfig.class))
            .withPropertyValues(FROM_PROPERTY)
            .run(context -> assertThat(context).hasSingleBean(ReactiveNotificationPort.class));
    }

    @Test
    @DisplayName("Should register no reactive port on a servlet application")
    void shouldRegisterNoReactivePortOnServletApplication() {

        // A servlet application injects the blocking port directly; offloading there would add a
        // thread hand-off that buys nothing.
        runner.withPropertyValues(FROM_PROPERTY)
            .run(context -> assertThat(context).doesNotHaveBean(ReactiveNotificationPort.class));
    }

    @Test
    @DisplayName("Should delegate the reactive port to the application's own notification port")
    void shouldDelegateReactivePortToTheApplicationPort() {

        // The reactive port must wrap whichever blocking port won, not re-decide the backend.
        new ReactiveWebApplicationContextRunner().withBean(JavaMailSender.class, JavaMailSenderImpl::new)
            .withConfiguration(AutoConfigurations.of(NotificationAutoConfig.class))
            .withUserConfiguration(CustomPortConfig.class)
            .run(context -> {

                assertThat(context).hasSingleBean(ReactiveNotificationPort.class);
                assertThat(context.getBean(NotificationPort.class))
                    .isSameAs(context.getBean(CustomPortConfig.class).customPort());
            });
    }

    @Configuration(proxyBeanMethods = false)
    static class CustomPortConfig {

        /**
         * Returns the application's own notification port.
         *
         * @return the custom port.
         */
        @Bean
        NotificationPort customPort() {

            return NotificationAutoConfigTest::accept;
        }
    }
}
