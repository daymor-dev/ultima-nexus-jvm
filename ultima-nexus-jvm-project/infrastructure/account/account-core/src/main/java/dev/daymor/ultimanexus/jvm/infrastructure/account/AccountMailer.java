/*
 * Copyright (C) 2026 daymor.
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

package dev.daymor.ultimanexus.jvm.infrastructure.account;

import java.util.Objects;

import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

import dev.daymor.ultimanexus.jvm.application.contract.account.AccountMail;
import dev.daymor.ultimanexus.jvm.application.contract.account.AccountMailComposer;
import dev.daymor.ultimanexus.jvm.application.contract.account.ComposedMail;
import dev.daymor.ultimanexus.jvm.application.contract.notification.Notification;
import dev.daymor.ultimanexus.jvm.application.contract.notification.NotificationChannel;
import dev.daymor.ultimanexus.jvm.application.contract.notification.NotificationPort;
import dev.daymor.ultimanexus.jvm.application.contract.notification.ReactiveNotificationPort;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;

/**
 * Words a mail with the {@link AccountMailComposer} and sends it through the framework's notification port.
 *
 * <p>
 * A mail the transport reports as not delivered fails the flow that sent it; the failure names the channel, never
 * the address.
 * </p>
 *
 * {@snippet :
 *
 * AccountMailer mailer = AccountMailer.blocking(new EnglishAccountMailComposer(), notificationPort);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class AccountMailer {

    /** The name of the port argument. */
    private static final String PORT = "port";

    /** Words the mails. */
    private final AccountMailComposer composer;

    /** Sends them. */
    private final ReactiveNotificationPort port;

    /**
     * Creates the mailer over a reactive notification port.
     *
     * @param composer words each mail.
     * @param port     sends the notification.
     */
    public AccountMailer(final AccountMailComposer composer, final ReactiveNotificationPort port) {

        this.composer = Objects.requireNonNull(composer, "composer");
        this.port = Objects.requireNonNull(port, PORT);
    }

    /**
     * Creates the mailer over a blocking notification port, called off the caller's thread.
     *
     * {@snippet :
     *
     * AccountMailer mailer = AccountMailer.blocking(composer, notificationPort);
     * }
     *
     * @param  composer words each mail.
     * @param  port     sends the notification.
     * @return          a mailer that calls the port on the bounded elastic scheduler.
     */
    public static AccountMailer blocking(final AccountMailComposer composer, final NotificationPort port) {

        Objects.requireNonNull(port, PORT);

        return new AccountMailer(composer, notification -> ReactorFlow
            .toFlow(Mono.fromCallable(() -> port.notify(notification)).subscribeOn(Schedulers.boundedElastic())));
    }

    Mono<Void> send(final AccountMail mail) {

        return Mono.defer(() -> {

            final ComposedMail composed = composer.compose(mail);
            final Notification notification
                = Notification.of(NotificationChannel.MAIL, mail.address(), composed.subject(), composed.textBody());

            return ReactorFlow.toMono(port.notify(notification));
        }).flatMap(result -> {

            if (result.delivered()) {

                return Mono.empty();
            }
            return Mono
                .error(new IllegalStateException("The " + result.channel() + " notification was not delivered."));
        });
    }
}
