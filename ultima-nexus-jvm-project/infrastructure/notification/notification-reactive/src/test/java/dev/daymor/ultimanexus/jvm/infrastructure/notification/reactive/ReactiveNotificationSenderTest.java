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

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Flow;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import dev.daymor.ultimanexus.jvm.application.contract.http.HttpMethod;
import dev.daymor.ultimanexus.jvm.application.contract.http.HttpRequest;
import dev.daymor.ultimanexus.jvm.application.contract.http.HttpResponse;
import dev.daymor.ultimanexus.jvm.application.contract.http.ReactiveHttpClientPort;
import dev.daymor.ultimanexus.jvm.application.contract.notification.Notification;
import dev.daymor.ultimanexus.jvm.application.contract.notification.NotificationChannel;
import dev.daymor.ultimanexus.jvm.application.contract.notification.NotificationException;
import dev.daymor.ultimanexus.jvm.application.contract.notification.NotificationResult;
import dev.daymor.ultimanexus.jvm.infrastructure.notification.chat.ChatMessage;
import dev.daymor.ultimanexus.jvm.infrastructure.notification.push.PushMessage;
import dev.daymor.ultimanexus.jvm.infrastructure.notification.sms.SmsMessage;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;

/**
 * Unit tests for {@link ReactiveNotificationSender}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("ReactiveNotificationSender")
class ReactiveNotificationSenderTest {

    /** The logical service the provider endpoint is resolved from. */
    private static final String SERVICE = "chat";

    /** The path a message is posted to. */
    private static final String PATH = "/webhook";

    /** The originating address used by the SMS channel. */
    private static final String ORIGIN = "+15550001111";

    /** The recipient used across the tests. */
    private static final String RECIPIENT = "#deploys";

    /** The body used across the tests. */
    private static final String BODY = "Build 42 shipped";

    /** The status of a successful provider response. */
    private static final int OK = 200;

    /** The status of a failing provider response. */
    private static final int SERVER_ERROR = 500;

    /** The transport the sender issues its requests through. */
    @Mock
    private ReactiveHttpClientPort reactiveHttpClientPort;

    /** Captures the request the sender issued. */
    @Captor
    private ArgumentCaptor<HttpRequest> requestCaptor;

    @Test
    @DisplayName("should emit a delivered result when the provider accepts the send")
    void shouldEmitDeliveredResultWhenProviderAcceptsTheSend() {

        given(reactiveHttpClientPort.send(requestCaptor.capture(), eq(Void.class)))
            .willReturn(responseOf(HttpResponse.of(OK, null)));

        final List<NotificationResult> received = collect(sender().notify(notification(NotificationChannel.CHAT)));

        assertThat(received).singleElement()
            .satisfies(result -> assertThat(result.delivered()).isTrue())
            .satisfies(result -> assertThat(result.channel()).isEqualTo(NotificationChannel.CHAT));

        final HttpRequest request = requestCaptor.getValue();
        assertThat(request.method()).isEqualTo(HttpMethod.POST);
        assertThat(request.service()).isEqualTo(SERVICE);
        assertThat(request.path()).isEqualTo(PATH);
    }

    @Test
    @DisplayName("should emit a failed result rather than an error when the provider refuses the send")
    void shouldEmitFailedResultRatherThanErrorWhenProviderRefusesTheSend() {

        given(reactiveHttpClientPort.send(requestCaptor.capture(), eq(Void.class)))
            .willReturn(responseOf(HttpResponse.of(SERVER_ERROR, null)));

        final List<NotificationResult> received = collect(sender().notify(notification(NotificationChannel.CHAT)));

        assertThat(received).singleElement()
            .satisfies(result -> assertThat(result.delivered()).isFalse())
            .satisfies(result -> assertThat(result.detail()).contains(String.valueOf(SERVER_ERROR)));
    }

    @Test
    @DisplayName("should reuse the chat wire shape of the blocking backend")
    void shouldReuseTheChatWireShapeOfTheBlockingBackend() {

        given(reactiveHttpClientPort.send(requestCaptor.capture(), eq(Void.class)))
            .willReturn(responseOf(HttpResponse.of(OK, null)));

        collect(sender().notify(notification(NotificationChannel.CHAT)));

        assertThat(requestCaptor.getValue().body()).isInstanceOf(ChatMessage.class)
            .satisfies(body -> assertThat(((ChatMessage) body).channel()).isEqualTo(RECIPIENT));
    }

    @Test
    @DisplayName("should reuse the push wire shape of the blocking backend")
    void shouldReuseThePushWireShapeOfTheBlockingBackend() {

        given(reactiveHttpClientPort.send(requestCaptor.capture(), eq(Void.class)))
            .willReturn(responseOf(HttpResponse.of(OK, null)));

        collect(sender().notify(notification(NotificationChannel.PUSH)));

        assertThat(requestCaptor.getValue().body()).isInstanceOf(PushMessage.class)
            .satisfies(body -> assertThat(((PushMessage) body).token()).isEqualTo(RECIPIENT));
    }

    @Test
    @DisplayName("should send the configured origin number on the SMS channel")
    void shouldSendTheConfiguredOriginNumberOnTheSmsChannel() {

        given(reactiveHttpClientPort.send(requestCaptor.capture(), eq(Void.class)))
            .willReturn(responseOf(HttpResponse.of(OK, null)));

        collect(sender().notify(notification(NotificationChannel.SMS)));

        assertThat(requestCaptor.getValue().body()).isInstanceOf(SmsMessage.class)
            .satisfies(body -> assertThat(((SmsMessage) body).from()).isEqualTo(ORIGIN));
    }

    @Test
    @DisplayName("should refuse the mail channel since it does not travel over a provider REST API")
    void shouldRefuseTheMailChannelSinceItDoesNotTravelOverProviderRestApi() {

        final ReactiveNotificationSender sender = sender();
        final Notification mail = notification(NotificationChannel.MAIL);

        assertThatExceptionOfType(NotificationException.class).isThrownBy(() -> sender.notify(mail))
            .withMessageContaining("mail");
    }

    @Test
    @DisplayName("should signal an error to the subscriber when the transport fails")
    void shouldSignalErrorToSubscriberWhenTransportFails() {

        given(reactiveHttpClientPort.send(requestCaptor.capture(), eq(Void.class)))
            .willReturn(errorOf(new IllegalStateException("connection refused")));

        final AtomicReference<Throwable> failure = new AtomicReference<>();
        final List<NotificationResult> received = new ArrayList<>();

        sender().notify(notification(NotificationChannel.CHAT))
            .subscribe(new CollectingSubscriber<>(received, failure));

        assertThat(failure.get()).isInstanceOf(IllegalStateException.class);
        assertThat(received).isEmpty();
    }

    private ReactiveNotificationSender sender() {

        return new ReactiveNotificationSender(reactiveHttpClientPort, ProviderEndpoint.of(SERVICE, PATH, ORIGIN));
    }

    private static Notification notification(final NotificationChannel channel) {

        return new Notification(channel, List.of(RECIPIENT), null, BODY, null, List.of(), Map.of());
    }

    private static Flow.Publisher<HttpResponse<Void>> responseOf(final HttpResponse<Void> response) {

        return subscriber -> {

            subscriber.onSubscribe(new ImmediateSubscription());
            subscriber.onNext(response);
            subscriber.onComplete();
        };
    }

    private static Flow.Publisher<HttpResponse<Void>> errorOf(final Throwable failure) {

        return subscriber -> {

            subscriber.onSubscribe(new ImmediateSubscription());
            subscriber.onError(failure);
        };
    }

    private static List<NotificationResult> collect(final Flow.Publisher<NotificationResult> publisher) {

        final List<NotificationResult> received = new ArrayList<>();
        publisher.subscribe(new CollectingSubscriber<>(received, new AtomicReference<>()));
        return received;
    }

    /**
     * A subscription whose demand is irrelevant because the test
     * publishers emit their single item eagerly and synchronously.
     */
    private static final class ImmediateSubscription implements Flow.Subscription {

        @Override
        public void request(final long count) {

            // The test publisher has already emitted everything it will
        }

        @Override
        public void cancel() {

            // Nothing to cancel on an already-completed publisher
        }
    }

    /**
     * Collects every emitted item and the terminal error, so a test can
     * assert on what the sender signalled.
     *
     * @param received the items the publisher emitted, in order.
     * @param failure  the terminal error, when one was signalled.
     * @param <T>      the emitted item type.
     */
    private record CollectingSubscriber<T>(List<T> received, AtomicReference<Throwable> failure)
        implements Flow.Subscriber<T> {

        @Override
        public void onSubscribe(final Flow.Subscription subscription) {

            subscription.request(Long.MAX_VALUE);
        }

        @Override
        public void onNext(final T item) {

            received.add(item);
        }

        @Override
        public void onError(final Throwable throwable) {

            failure.set(throwable);
        }

        @Override
        public void onComplete() {

            // Nothing to record on normal completion
        }
    }
}
