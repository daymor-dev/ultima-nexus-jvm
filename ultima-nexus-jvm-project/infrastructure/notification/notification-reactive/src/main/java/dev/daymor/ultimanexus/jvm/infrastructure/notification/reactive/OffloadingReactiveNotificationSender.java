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

package dev.daymor.ultimanexus.jvm.infrastructure.notification.reactive;

import java.util.Objects;
import java.util.concurrent.Flow;

import reactor.core.publisher.Mono;
import reactor.core.scheduler.Scheduler;
import reactor.core.scheduler.Schedulers;

import dev.daymor.ultimanexus.jvm.application.contract.notification.Notification;
import dev.daymor.ultimanexus.jvm.application.contract.notification.NotificationPort;
import dev.daymor.ultimanexus.jvm.application.contract.notification.NotificationResult;
import dev.daymor.ultimanexus.jvm.application.contract.notification.ReactiveNotificationPort;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;

/**
 * Fulfils the reactive notification contract over a blocking channel backend.
 *
 * <p>
 * Some channels have no non-blocking client to speak to. SMTP is the clearest
 * case: the mail backend sends through a {@code JavaMailSender}, whose API is
 * synchronous, and no reactive peer of it exists to delegate to. Without this
 * adapter a reactive application either finds no
 * {@link ReactiveNotificationPort} bean at all, or injects the blocking port
 * and blocks an event-loop thread on the provider — which stalls every other
 * request that loop is carrying.
 * </p>
 *
 * <p>
 * The send is therefore wrapped and moved off the event loop rather than made
 * non-blocking: {@code Mono.fromCallable} defers the blocking call until
 * subscription, and {@code subscribeOn} places it on a scheduler meant for
 * blocking work. This is the documented way to call a blocking dependency from
 * a reactive pipeline; it is not a way to make that dependency faster, and a
 * channel that does have a reactive client should use
 * {@link ReactiveNotificationSender} instead.
 * </p>
 *
 * {@snippet :
 *
 * ReactiveNotificationPort port = new OffloadingReactiveNotificationSender(mailNotificationPort);
 *
 * Flow.Publisher<NotificationResult> result = port
 *     .notify(Notification.of(NotificationChannel.MAIL, "someone@example.com", "Confirm", "Your code is 123456"));
 * }
 *
 * @author Malcolm Rozé
 * @see    ReactiveNotificationPort
 * @see    ReactiveNotificationSender
 * @since  0.9.0
 */
public final class OffloadingReactiveNotificationSender implements ReactiveNotificationPort {

    /** The blocking backend the send is delegated to. */
    private final NotificationPort delegate;

    /** The scheduler the blocking send runs on. */
    private final Scheduler scheduler;

    /**
     * Creates a sender that offloads onto the shared scheduler Reactor
     * provides for blocking work.
     *
     * @param notificationPort the blocking backend to delegate to.
     */
    public OffloadingReactiveNotificationSender(final NotificationPort notificationPort) {

        this(notificationPort, Schedulers.boundedElastic());
    }

    /**
     * Creates a sender that offloads onto the given scheduler.
     *
     * @param notificationPort  the blocking backend to delegate to.
     * @param blockingScheduler the scheduler the blocking send runs on. It
     *                          must be one intended for blocking work; the
     *                          parallel scheduler would move the stall rather
     *                          than contain it.
     */
    public OffloadingReactiveNotificationSender(
        final NotificationPort notificationPort, final Scheduler blockingScheduler) {

        this.delegate = Objects.requireNonNull(notificationPort, "notificationPort");
        this.scheduler = Objects.requireNonNull(blockingScheduler, "blockingScheduler");
    }

    @Override
    public Flow.Publisher<NotificationResult> notify(final Notification notification) {

        Objects.requireNonNull(notification, "notification");

        return ReactorFlow.toFlow(Mono.fromCallable(() -> delegate.notify(notification)).subscribeOn(scheduler));
    }
}
