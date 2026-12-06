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

package dev.daymor.ultimanexus.jvm.infrastructure.notification.push;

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
import dev.daymor.ultimanexus.jvm.application.contract.notification.NotificationAttachment;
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
 * Unit tests for {@link PushNotificationSender}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("PushNotificationSender")
class PushNotificationSenderTest {

    /** The logical service the provider endpoint is resolved from. */
    private static final String SERVICE = "push";

    /** The path a message is posted to. */
    private static final String PATH = "/messages:send";

    /** The device registration token used across the tests. */
    private static final String TOKEN = "device-token";

    /** A second device registration token, used for the fan-out tests. */
    private static final String OTHER_TOKEN = "other-device-token";

    /** The title used across the tests. */
    private static final String TITLE = "Order shipped";

    /** The body used across the tests. */
    private static final String BODY = "Order 42 is on its way";

    /** The status of a successful provider response. */
    private static final int OK = 200;

    /** The status of a failing provider response. */
    private static final int SERVER_ERROR = 500;

    /** The metadata key used by the data-payload test. */
    private static final String METADATA_KEY = "orderId";

    /** The attachment content used by the attachment test. */
    private static final byte[] CONTENT = {
        1, 2, 3
    };

    /** The transport the sender issues its requests through. */
    @Mock
    private HttpClientPort httpClientPort;

    /** Captures the requests the sender issued. */
    @Captor
    private ArgumentCaptor<HttpRequest> requestCaptor;

    /** The sender under test. */
    private PushNotificationSender sender;

    @BeforeEach
    void setUp() {

        sender = new PushNotificationSender(httpClientPort, SERVICE, PATH);
    }

    @Test
    @DisplayName("should post the alert to the configured provider endpoint")
    void shouldPostTheAlertToTheConfiguredProviderEndpoint() {

        given(httpClientPort.send(requestCaptor.capture(), eq(Void.class))).willReturn(HttpResponse.of(OK, null));

        final NotificationResult result = sender.notify(Notification.of(NotificationChannel.PUSH, TOKEN, TITLE, BODY));

        assertThat(result.delivered()).isTrue();
        assertThat(result.channel()).isEqualTo(NotificationChannel.PUSH);

        final HttpRequest request = requestCaptor.getValue();
        assertThat(request.method()).isEqualTo(HttpMethod.POST);
        assertThat(request.service()).isEqualTo(SERVICE);
        assertThat(request.path()).isEqualTo(PATH);

        final PushMessage message = (PushMessage) request.body();
        assertThat(message.token()).isEqualTo(TOKEN);
        assertThat(message.title()).isEqualTo(TITLE);
        assertThat(message.body()).isEqualTo(BODY);
    }

    @Test
    @DisplayName("should carry the metadata as the silent data payload")
    void shouldCarryTheMetadataAsTheSilentDataPayload() {

        given(httpClientPort.send(requestCaptor.capture(), eq(Void.class))).willReturn(HttpResponse.of(OK, null));

        final Notification withMetadata = Notification.builder(NotificationChannel.PUSH, TOKEN)
            .subject(TITLE)
            .textBody(BODY)
            .metadata(METADATA_KEY, "42")
            .build();

        sender.notify(withMetadata);

        final PushMessage message = (PushMessage) requestCaptor.getValue().body();
        assertThat(message.data()).containsExactly(Map.entry(METADATA_KEY, "42"));
    }

    @Test
    @DisplayName("should fall back to an empty title when the notification carries no subject")
    void shouldFallBackToEmptyTitleWhenNotificationCarriesNoSubject() {

        given(httpClientPort.send(requestCaptor.capture(), eq(Void.class))).willReturn(HttpResponse.of(OK, null));

        sender.notify(notification(TOKEN));

        final PushMessage message = (PushMessage) requestCaptor.getValue().body();
        assertThat(message.title()).isEmpty();
        assertThat(message.body()).isEqualTo(BODY);
    }

    @Test
    @DisplayName("should ignore attachments since a push message cannot carry them")
    void shouldIgnoreAttachmentsSincePushMessageCannotCarryThem() {

        given(httpClientPort.send(requestCaptor.capture(), eq(Void.class))).willReturn(HttpResponse.of(OK, null));

        final Notification withAttachment = Notification.builder(NotificationChannel.PUSH, TOKEN)
            .subject(TITLE)
            .textBody(BODY)
            .attachment(NotificationAttachment.of("invoice.pdf", "application/pdf", CONTENT))
            .build();

        final NotificationResult result = sender.notify(withAttachment);

        assertThat(result.delivered()).isTrue();
        assertThat(requestCaptor.getValue().body()).isInstanceOf(PushMessage.class);
    }

    @Test
    @DisplayName("should address each device token in its own request")
    void shouldAddressEachDeviceTokenInItsOwnRequest() {

        given(httpClientPort.send(requestCaptor.capture(), eq(Void.class))).willReturn(HttpResponse.of(OK, null));

        final NotificationResult result = sender.notify(notification(TOKEN, OTHER_TOKEN));

        assertThat(result.delivered()).isTrue();
        then(httpClientPort).should(times(2)).send(any(HttpRequest.class), eq(Void.class));
        assertThat(requestCaptor.getAllValues()).extracting(request -> ((PushMessage) request.body()).token())
            .containsExactly(TOKEN, OTHER_TOKEN);
    }

    @Test
    @DisplayName("should report a failed result when the provider answers with a non-success status")
    void shouldReportTheFailedResultWhenTheProviderAnswersWithNonSuccessStatus() {

        given(httpClientPort.send(requestCaptor.capture(), eq(Void.class)))
            .willReturn(HttpResponse.of(SERVER_ERROR, null));

        final NotificationResult result = sender.notify(notification(TOKEN));

        assertThat(result.delivered()).isFalse();
        assertThat(result.detail()).contains(String.valueOf(SERVER_ERROR)).contains(TOKEN);
    }

    @Test
    @DisplayName("should not report delivery when a later device is refused")
    void shouldNotReportDeliveryWhenLaterDeviceIsRefused() {

        given(httpClientPort.send(requestCaptor.capture(), eq(Void.class))).willReturn(HttpResponse.of(OK, null))
            .willReturn(HttpResponse.of(SERVER_ERROR, null));

        final NotificationResult result = sender.notify(notification(TOKEN, OTHER_TOKEN));

        assertThat(result.delivered()).isFalse();
        assertThat(result.detail()).contains(OTHER_TOKEN);
    }

    @Test
    @DisplayName("should translate a transport failure into a notification exception")
    void shouldTranslateTheTransportFailureIntoNotificationException() {

        willThrow(new HttpClientException("connection refused")).given(httpClientPort)
            .send(requestCaptor.capture(), eq(Void.class));

        final Notification notification = notification(TOKEN);

        assertThatExceptionOfType(NotificationException.class).isThrownBy(() -> sender.notify(notification))
            .withMessageContaining(TOKEN)
            .withCauseInstanceOf(HttpClientException.class);
    }

    private static Notification notification(final String... tokens) {

        return new Notification(NotificationChannel.PUSH, List.of(tokens), null, BODY, null, List.of(), Map.of());
    }
}
