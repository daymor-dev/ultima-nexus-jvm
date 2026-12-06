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

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.application.contract.http.HttpRequest;
import dev.daymor.ultimanexus.jvm.application.contract.http.HttpResponse;
import dev.daymor.ultimanexus.jvm.application.contract.http.ReactiveHttpClientPort;
import dev.daymor.ultimanexus.jvm.application.contract.notification.Notification;
import dev.daymor.ultimanexus.jvm.application.contract.notification.NotificationResult;
import dev.daymor.ultimanexus.jvm.application.contract.notification.ReactiveNotificationPort;

/**
 * Delivers a notification reactively through a provider's REST API.
 *
 * <p>
 * The reactive peer of the provider-REST channel backends. It owns no
 * transport of its own — the request goes out through the framework's
 * {@link ReactiveHttpClientPort}, so a reactive write never blocks a
 * thread waiting on a provider, and the timeouts, retries, and
 * circuit-breaking configured for that client apply unchanged.
 * </p>
 *
 * <p>
 * The publisher emits exactly one result and then completes: a send is
 * fire-and-confirm, so there is no intermediate state between submitted
 * and accepted for a backend to report. A refusal the provider can
 * attribute is emitted as a failed result rather than signalled as an
 * error, matching the blocking contract; only a transport error the
 * backend cannot attribute reaches the subscriber as an error signal.
 * </p>
 *
 * <p>
 * Only the first recipient is addressed per send. Providers accept one
 * destination per request, and fanning out reactively would mean
 * choosing a concurrency and failure-combination policy on the caller's
 * behalf, so a notification to several recipients is submitted as one
 * send each by the caller that owns that decision.
 * </p>
 *
 * {@snippet :
 *
 * ReactiveNotificationPort port
 *     = new ReactiveNotificationSender(reactiveHttpClientPort, ProviderEndpoint.of("chat", "/webhook"));
 *
 * Flow.Publisher<NotificationResult> result
 *     = port.notify(Notification.of(NotificationChannel.CHAT, "#deploys", "Deploy", "Build 42 shipped"));
 * }
 *
 * @author Malcolm Rozé
 * @see    ReactiveNotificationPort
 * @see    NotificationRequestFactory
 * @since  0.9.0
 */
public final class ReactiveNotificationSender implements ReactiveNotificationPort {

    /** The lowest HTTP status that is not a success. */
    private static final int FIRST_NON_SUCCESS_STATUS = 300;

    /** The transport the provider request is issued through. */
    private final ReactiveHttpClientPort reactiveHttpClientPort;

    /** Where the request is sent and who it is sent as. */
    private final ProviderEndpoint endpoint;

    /**
     * Creates a backend sending through the given provider endpoint.
     *
     * @param reactiveHttpClientPort the transport the request is issued
     *                               through, never {@code null}.
     * @param endpoint               where the request is sent and who it
     *                               is sent as, never {@code null}.
     */
    public ReactiveNotificationSender(
        final ReactiveHttpClientPort reactiveHttpClientPort, final ProviderEndpoint endpoint) {

        this.reactiveHttpClientPort = Objects.requireNonNull(reactiveHttpClientPort, "reactiveHttpClientPort");
        this.endpoint = Objects.requireNonNull(endpoint, "endpoint");
    }

    @Override
    public Flow.Publisher<NotificationResult> notify(final Notification notification) {

        Objects.requireNonNull(notification, "notification");

        final String recipient = notification.recipients().getFirst();
        final HttpRequest request = NotificationRequestFactory.requestFor(notification, recipient, endpoint);

        return subscriber -> reactiveHttpClientPort.send(request, Void.class)
            .subscribe(new ResultSubscriber(subscriber, notification, recipient));
    }

    /**
     * Translates the single HTTP response of a send into the single
     * notification result its subscriber is waiting for.
     */
    private static final class ResultSubscriber implements Flow.Subscriber<HttpResponse<Void>> {

        /** The subscriber awaiting the outcome of the send. */
        private final Flow.Subscriber<? super NotificationResult> target;

        /** The notification being delivered. */
        private final Notification notification;

        /** The recipient this send addressed. */
        private final String recipient;

        /** The outcome derived from the response, if one arrived. */
        private @Nullable NotificationResult outcome;

        private ResultSubscriber(
            final Flow.Subscriber<? super NotificationResult> target, final Notification notification,
            final String recipient) {

            this.target = target;
            this.notification = notification;
            this.recipient = recipient;
        }

        @Override
        public void onSubscribe(final Flow.Subscription subscription) {

            target.onSubscribe(subscription);
        }

        @Override
        public void onNext(final HttpResponse<Void> response) {

            outcome = toResult(response);
        }

        @Override
        public void onError(final Throwable throwable) {

            target.onError(throwable);
        }

        @Override
        public void onComplete() {

            if (outcome != null) {

                target.onNext(outcome);
            }
            target.onComplete();
        }

        private NotificationResult toResult(final HttpResponse<Void> response) {

            if (response.status() >= FIRST_NON_SUCCESS_STATUS) {

                return NotificationResult.failed(notification.channel(),
                    "The provider answered with status " + response.status() + " for recipient '" + recipient + "'");
            }
            return NotificationResult.delivered(notification.channel(), null);
        }
    }
}
