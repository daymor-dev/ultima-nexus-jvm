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

package dev.daymor.ultimanexus.jvm.infrastructure.notification.sms;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import dev.daymor.ultimanexus.jvm.application.contract.http.HttpClientException;
import dev.daymor.ultimanexus.jvm.application.contract.http.HttpClientPort;
import dev.daymor.ultimanexus.jvm.application.contract.http.HttpMethod;
import dev.daymor.ultimanexus.jvm.application.contract.http.HttpRequest;
import dev.daymor.ultimanexus.jvm.application.contract.http.HttpResponse;
import dev.daymor.ultimanexus.jvm.application.contract.notification.Notification;
import dev.daymor.ultimanexus.jvm.application.contract.notification.NotificationChannel;
import dev.daymor.ultimanexus.jvm.application.contract.notification.NotificationException;
import dev.daymor.ultimanexus.jvm.application.contract.notification.NotificationResult;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.BDDMockito.times;
import static org.mockito.BDDMockito.willThrow;

/**
 * Unit tests for {@link SmsNotificationSender}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("SmsNotificationSender")
class SmsNotificationSenderTest {

    /** The logical service the provider endpoint is resolved from. */
    private static final String SERVICE = "twilio";

    /** The path a message is posted to. */
    private static final String PATH = "/Messages.json";

    /** The originating number messages are sent from. */
    private static final String FROM = "+15550001111";

    /** The destination number used across the tests. */
    private static final String RECIPIENT = "+15557654321";

    /** A second destination number, used for the fan-out tests. */
    private static final String OTHER_RECIPIENT = "+15559998888";

    /** The body used across the tests. */
    private static final String BODY = "Order 42 shipped";

    /** The subject used by the prefixing test. */
    private static final String SUBJECT = "Shipping update";

    /** The status of a successful provider response. */
    private static final int CREATED = 201;

    /** The status of a failing provider response. */
    private static final int SERVER_ERROR = 500;

    /** The transport the sender issues its requests through. */
    @Mock
    private HttpClientPort httpClientPort;

    /** Captures the requests the sender issued. */
    @Captor
    private ArgumentCaptor<HttpRequest> requestCaptor;

    /** The sender under test. */
    private SmsNotificationSender sender;

    @BeforeEach
    void setUp() {

        sender = new SmsNotificationSender(httpClientPort, SERVICE, PATH, FROM);
    }

    @Test
    @DisplayName("should post the message to the configured provider endpoint")
    void shouldPostTheMessageToTheConfiguredProviderEndpoint() {

        given(httpClientPort.send(requestCaptor.capture(), eq(Void.class))).willReturn(HttpResponse.of(CREATED, null));

        final NotificationResult result = sender.notify(notification(BODY, RECIPIENT));

        assertThat(result.delivered()).isTrue();
        assertThat(result.channel()).isEqualTo(NotificationChannel.SMS);

        final HttpRequest request = requestCaptor.getValue();
        assertThat(request.method()).isEqualTo(HttpMethod.POST);
        assertThat(request.service()).isEqualTo(SERVICE);
        assertThat(request.path()).isEqualTo(PATH);
        assertThat(request.body()).isEqualTo(new SmsMessage(FROM, RECIPIENT, BODY));
    }

    @Test
    @DisplayName("should prefix the subject onto the body since a text message carries no subject")
    void shouldPrefixTheSubjectOntoTheBody() {

        given(httpClientPort.send(requestCaptor.capture(), eq(Void.class))).willReturn(HttpResponse.of(CREATED, null));

        final Notification withSubject = Notification.of(NotificationChannel.SMS, RECIPIENT, SUBJECT, BODY);

        sender.notify(withSubject);

        final SmsMessage message = (SmsMessage) requestCaptor.getValue().body();
        assertThat(message.body()).contains(SUBJECT).contains(BODY).startsWith(SUBJECT);
    }

    @Test
    @DisplayName("should address each recipient in its own request")
    void shouldAddressEachRecipientInItsOwnRequest() {

        given(httpClientPort.send(requestCaptor.capture(), eq(Void.class))).willReturn(HttpResponse.of(CREATED, null));

        final NotificationResult result = sender.notify(notification(BODY, RECIPIENT, OTHER_RECIPIENT));

        assertThat(result.delivered()).isTrue();
        then(httpClientPort).should(times(2)).send(any(HttpRequest.class), eq(Void.class));
        assertThat(requestCaptor.getAllValues()).extracting(request -> ((SmsMessage) request.body()).to())
            .containsExactly(RECIPIENT, OTHER_RECIPIENT);
    }

    @Test
    @DisplayName("should report a failed result when the provider answers with a non-success status")
    void shouldReportTheFailedResultWhenTheProviderAnswersWithNonSuccessStatus() {

        given(httpClientPort.send(requestCaptor.capture(), eq(Void.class)))
            .willReturn(HttpResponse.of(SERVER_ERROR, null));

        final NotificationResult result = sender.notify(notification(BODY, RECIPIENT));

        assertThat(result.delivered()).isFalse();
        assertThat(result.detail()).contains(String.valueOf(SERVER_ERROR)).contains(RECIPIENT);
    }

    @Test
    @DisplayName("should not report delivery when a later recipient is refused")
    void shouldNotReportDeliveryWhenLaterRecipientIsRefused() {

        given(httpClientPort.send(requestCaptor.capture(), eq(Void.class))).willReturn(HttpResponse.of(CREATED, null))
            .willReturn(HttpResponse.of(SERVER_ERROR, null));

        final NotificationResult result = sender.notify(notification(BODY, RECIPIENT, OTHER_RECIPIENT));

        assertThat(result.delivered()).isFalse();
        assertThat(result.detail()).contains(OTHER_RECIPIENT);
    }

    @Test
    @DisplayName("should translate a transport failure into a notification exception")
    void shouldTranslateTheTransportFailureIntoNotificationException() {

        willThrow(new HttpClientException("connection refused")).given(httpClientPort)
            .send(requestCaptor.capture(), eq(Void.class));

        final Notification notification = notification(BODY, RECIPIENT);

        assertThatExceptionOfType(NotificationException.class).isThrownBy(() -> sender.notify(notification))
            .withMessageContaining(RECIPIENT)
            .withCauseInstanceOf(HttpClientException.class);
    }

    private static Notification notification(final String body, final String... recipients) {

        return new Notification(NotificationChannel.SMS, List.of(recipients), null, body, null, List.of(), Map.of());
    }
}
