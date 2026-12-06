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

package dev.daymor.ultimanexus.jvm.infrastructure.notification.webhook;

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
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willThrow;

/**
 * Unit tests for {@link WebhookNotificationSender}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("WebhookNotificationSender")
class WebhookNotificationSenderTest {

    /** The logical service the endpoint is resolved from. */
    private static final String SERVICE = "notifications";

    /** The path the payload is posted to. */
    private static final String PATH = "/hooks";

    /** The recipient used across the tests. */
    private static final String RECIPIENT = "team";

    /** The body used across the tests. */
    private static final String BODY = "Build 42 shipped";

    /** The attachment filename used across the tests. */
    private static final String FILENAME = "invoice.pdf";

    /** The attachment media type used across the tests. */
    private static final String PDF = "application/pdf";

    /** The status of a successful webhook response. */
    private static final int OK = 200;

    /** The status of an accepted webhook response. */
    private static final int ACCEPTED = 202;

    /** The status of a failing webhook response. */
    private static final int SERVER_ERROR = 500;

    /** The attachment content used across the tests. */
    private static final byte[] CONTENT = {
        1, 2, 3, 4
    };

    /** The transport the sender issues its request through. */
    @Mock
    private HttpClientPort httpClientPort;

    /** Captures the request the sender issued. */
    @Captor
    private ArgumentCaptor<HttpRequest> requestCaptor;

    /** The sender under test. */
    private WebhookNotificationSender sender;

    @BeforeEach
    void setUp() {

        sender = new WebhookNotificationSender(httpClientPort, SERVICE, PATH);
    }

    @Test
    @DisplayName("should post the notification as JSON to the configured endpoint")
    void shouldPostTheNotificationAsJsonToTheConfiguredEndpoint() {

        given(httpClientPort.send(requestCaptor.capture(), eq(Void.class))).willReturn(HttpResponse.of(OK, null));

        final NotificationResult result = sender.notify(notification());

        assertThat(result.delivered()).isTrue();
        assertThat(result.channel()).isEqualTo(NotificationChannel.WEBHOOK);

        final HttpRequest request = requestCaptor.getValue();
        assertThat(request.method()).isEqualTo(HttpMethod.POST);
        assertThat(request.service()).isEqualTo(SERVICE);
        assertThat(request.path()).isEqualTo(PATH);
        assertThat(request.body()).isInstanceOf(WebhookPayload.class);

        final WebhookPayload payload = (WebhookPayload) request.body();
        assertThat(payload.channel()).isEqualTo(NotificationChannel.WEBHOOK.name());
        assertThat(payload.recipients()).containsExactly(RECIPIENT);
        assertThat(payload.textBody()).isEqualTo(BODY);
    }

    @Test
    @DisplayName("should describe attachments without inlining their content")
    void shouldDescribeAttachmentsWithoutInliningTheirContent() {

        given(httpClientPort.send(requestCaptor.capture(), eq(Void.class))).willReturn(HttpResponse.of(ACCEPTED, null));

        final Notification withAttachment = Notification.builder(NotificationChannel.WEBHOOK, RECIPIENT)
            .textBody(BODY)
            .attachment(NotificationAttachment.of(FILENAME, PDF, CONTENT))
            .build();

        sender.notify(withAttachment);

        final WebhookPayload payload = (WebhookPayload) requestCaptor.getValue().body();
        assertThat(payload.attachments()).containsExactly(new WebhookPayload.Attachment(FILENAME, PDF, CONTENT.length));
    }

    @Test
    @DisplayName("should report a failed result when the endpoint answers with a non-success status")
    void shouldReportTheFailedResultWhenTheEndpointAnswersWithNonSuccessStatus() {

        given(httpClientPort.send(requestCaptor.capture(), eq(Void.class)))
            .willReturn(HttpResponse.of(SERVER_ERROR, null));

        final NotificationResult result = sender.notify(notification());

        assertThat(result.delivered()).isFalse();
        assertThat(result.detail()).contains(String.valueOf(SERVER_ERROR));
    }

    @Test
    @DisplayName("should translate a transport failure into a notification exception")
    void shouldTranslateTheTransportFailureIntoNotificationException() {

        willThrow(new HttpClientException("connection refused")).given(httpClientPort)
            .send(requestCaptor.capture(), eq(Void.class));

        final Notification notification = notification();

        assertThatExceptionOfType(NotificationException.class).isThrownBy(() -> sender.notify(notification))
            .withMessageContaining(SERVICE)
            .withCauseInstanceOf(HttpClientException.class);
    }

    private static Notification notification() {

        return new Notification(NotificationChannel.WEBHOOK, List.of(RECIPIENT), null, BODY, null, List.of(), Map.of());
    }
}
