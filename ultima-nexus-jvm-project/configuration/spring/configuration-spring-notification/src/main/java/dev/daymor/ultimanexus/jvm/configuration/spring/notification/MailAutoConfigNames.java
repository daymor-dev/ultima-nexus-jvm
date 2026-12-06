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

/**
 * Name of the auto-configuration that registers the mail sender.
 *
 * <p>
 * Held as a string rather than a class literal because it lives in an optional
 * module: referencing the type would make this configuration fail to load for
 * every application that sends no mail.
 * </p>
 *
 * <p>
 * Ordering after it is what makes a {@code @ConditionalOnBean} on the mail sender
 * work at all. Evaluated earlier it finds nothing, and the mail channel stays
 * silently unconfigured while every property is set — measured on a running
 * application, where a notification was dropped with a warning that suggested a
 * missing module rather than an ordering problem.
 * </p>
 *
 * {@snippet :
 *
 * @AutoConfiguration(afterName = MailAutoConfigNames.MAIL_SENDER)
 * class MyMailConfig {}
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class MailAutoConfigNames {

    /** Spring Boot's mail-sender auto-configuration. */
    public static final String MAIL_SENDER = "org.springframework.boot.mail.autoconfigure.MailSenderAutoConfiguration";

    private MailAutoConfigNames() {

        // Not instantiable
    }
}
