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

package dev.daymor.ultimanexus.jvm.infrastructure.notification.chat;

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
 * Unit tests for {@link ChatNotificationSender}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("ChatNotificationSender")
class ChatNotificationSenderTest {

    /** The logical service the provider endpoint is resolved from. */
    private static final String SERVICE = "chat";

    /** The path a message is posted to. */
    private static final String PATH = "/webhook";

    /** The conversation used across the tests. */
    private static final String CONVERSATION = "#deploys";

    /** A second conversation, used for the fan-out tests. */
    private static final String OTHER_CONVERSATION = "#alerts";

    /** The subject used across the tests. */
    private static final String SUBJECT = "Deploy";

    /** The body used across the tests. */
    private static final String BODY = "Build 42 shipped";

    /** The rich body used by the rich-text test. */
    private static final String RICH_BODY = "<b>Build 42 shipped</b>";

    /** The status of a successful provider response. */
    private static final int OK = 200;

    /** The status of a failing provider response. */
    private static final int SERVER_ERROR = 500;

    /** The transport the sender issues its requests through. */
    @Mock
    private HttpClientPort httpClientPort;

    /** Captures the requests the sender issued. */
    @Captor
    private ArgumentCaptor<HttpRequest> requestCaptor;

    /** The sender under test. */
    private ChatNotificationSender sender;

    @BeforeEach
    void setUp() {

        sender = new ChatNotificationSender(httpClientPort, SERVICE, PATH);
    }

    @Test
    @DisplayName("should post the message to the configured conversation")
    void shouldPostTheMessageToTheConfiguredConversation() {

        given(httpClientPort.send(requestCaptor.capture(), eq(Void.class))).willReturn(HttpResponse.of(OK, null));

        final NotificationResult result = sender.notify(notification(CONVERSATION));

        assertThat(result.delivered()).isTrue();
        assertThat(result.channel()).isEqualTo(NotificationChannel.CHAT);

        final HttpRequest request = requestCaptor.getValue();
        assertThat(request.method()).isEqualTo(HttpMethod.POST);
        assertThat(request.service()).isEqualTo(SERVICE);
        assertThat(request.path()).isEqualTo(PATH);

        final ChatMessage message = (ChatMessage) request.body();
        assertThat(message.channel()).isEqualTo(CONVERSATION);
        assertThat(message.text()).isEqualTo(BODY);
    }

    @Test
    @DisplayName("should prefix the subject onto the text since a chat message carries no subject")
    void shouldPrefixTheSubjectOntoTheText() {

        given(httpClientPort.send(requestCaptor.capture(), eq(Void.class))).willReturn(HttpResponse.of(OK, null));

        sender.notify(Notification.of(NotificationChannel.CHAT, CONVERSATION, SUBJECT, BODY));

        final ChatMessage message = (ChatMessage) requestCaptor.getValue().body();
        assertThat(message.text()).contains(SUBJECT).contains(BODY).startsWith(SUBJECT);
    }

    @Test
    @DisplayName("should carry the rich body beside the plain-text fallback")
    void shouldCarryTheRichBodyBesideThePlainTextFallback() {

        given(httpClientPort.send(requestCaptor.capture(), eq(Void.class))).willReturn(HttpResponse.of(OK, null));

        final Notification withRichBody
            = Notification.builder(NotificationChannel.CHAT, CONVERSATION).textBody(BODY).htmlBody(RICH_BODY).build();

        sender.notify(withRichBody);

        final ChatMessage message = (ChatMessage) requestCaptor.getValue().body();
        assertThat(message.text()).isEqualTo(BODY);
        assertThat(message.richText()).isEqualTo(RICH_BODY);
    }

    @Test
    @DisplayName("should address each conversation in its own request")
    void shouldAddressEachConversationInItsOwnRequest() {

        given(httpClientPort.send(requestCaptor.capture(), eq(Void.class))).willReturn(HttpResponse.of(OK, null));

        final NotificationResult result = sender.notify(notification(CONVERSATION, OTHER_CONVERSATION));

        assertThat(result.delivered()).isTrue();
        then(httpClientPort).should(times(2)).send(any(HttpRequest.class), eq(Void.class));
        assertThat(requestCaptor.getAllValues()).extracting(request -> ((ChatMessage) request.body()).channel())
            .containsExactly(CONVERSATION, OTHER_CONVERSATION);
    }

    @Test
    @DisplayName("should report a failed result when the provider answers with a non-success status")
    void shouldReportTheFailedResultWhenTheProviderAnswersWithNonSuccessStatus() {

        given(httpClientPort.send(requestCaptor.capture(), eq(Void.class)))
            .willReturn(HttpResponse.of(SERVER_ERROR, null));

        final NotificationResult result = sender.notify(notification(CONVERSATION));

        assertThat(result.delivered()).isFalse();
        assertThat(result.detail()).contains(String.valueOf(SERVER_ERROR)).contains(CONVERSATION);
    }

    @Test
    @DisplayName("should not report delivery when a later conversation is refused")
    void shouldNotReportDeliveryWhenLaterConversationIsRefused() {

        given(httpClientPort.send(requestCaptor.capture(), eq(Void.class))).willReturn(HttpResponse.of(OK, null))
            .willReturn(HttpResponse.of(SERVER_ERROR, null));

        final NotificationResult result = sender.notify(notification(CONVERSATION, OTHER_CONVERSATION));

        assertThat(result.delivered()).isFalse();
        assertThat(result.detail()).contains(OTHER_CONVERSATION);
    }

    @Test
    @DisplayName("should translate a transport failure into a notification exception")
    void shouldTranslateTheTransportFailureIntoNotificationException() {

        willThrow(new HttpClientException("connection refused")).given(httpClientPort)
            .send(requestCaptor.capture(), eq(Void.class));

        final Notification notification = notification(CONVERSATION);

        assertThatExceptionOfType(NotificationException.class).isThrownBy(() -> sender.notify(notification))
            .withMessageContaining(CONVERSATION)
            .withCauseInstanceOf(HttpClientException.class);
    }

    private static Notification notification(final String... conversations) {

        return new Notification(NotificationChannel.CHAT, List.of(conversations), null, BODY, null, List.of(),
            Map.of());
    }
}
