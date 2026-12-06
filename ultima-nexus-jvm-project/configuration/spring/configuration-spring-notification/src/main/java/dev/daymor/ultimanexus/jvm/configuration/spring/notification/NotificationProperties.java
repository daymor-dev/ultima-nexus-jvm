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

import org.jspecify.annotations.Nullable;
import org.springframework.boot.context.properties.ConfigurationProperties;

import dev.daymor.ultimanexus.jvm.application.contract.notification.NotificationChannel;

/**
 * Runtime configuration for the framework's notification channels, bound
 * from {@code ultima-nexus.notification.*}.
 *
 * <p>
 * Which notification a write sends is decided in the application's own
 * code; these properties govern only the channel backends and their
 * per-environment details. Each channel has its own subsection, so
 * enabling mail never touches the configuration of another channel. A
 * backend is registered only when its channel is configured and the
 * application has not supplied a port of its own, so an alternative
 * implementation always takes precedence.
 * </p>
 *
 * {@snippet lang=properties :
 * # application.properties
 * spring.mail.host=smtp.example.com
 * spring.mail.port=587
 * ultima-nexus.notification.mail.from=no-reply@example.com
 * }
 *
 * @param  mail the mail channel's details, or {@code null} when the
 *              mail channel is not configured.
 * @author      Malcolm Rozé
 * @see         NotificationChannel
 * @since       0.9.0
 */
@ConfigurationProperties(prefix = "ultima-nexus.notification")
public record NotificationProperties(@Nullable Mail mail) {

    /**
     * Details of the mail channel.
     *
     * <p>
     * The server connection itself is Spring's own
     * {@code spring.mail.*} configuration; only what the framework adds
     * on top of it lives here. The origin address is configured rather
     * than set per notification, because a mail server accepts only the
     * senders it is authorised for.
     * </p>
     *
     * @param  from the address every mail notification is sent from.
     * @author      Malcolm Rozé
     * @since       0.9.0
     */
    public record Mail(@Nullable String from) {

    }
}
