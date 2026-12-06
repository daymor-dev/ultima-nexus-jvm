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

import java.time.Duration;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import reactor.adapter.JdkFlowAdapter;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.notification.Notification;
import dev.daymor.ultimanexus.jvm.application.contract.notification.NotificationChannel;
import dev.daymor.ultimanexus.jvm.application.contract.notification.NotificationException;
import dev.daymor.ultimanexus.jvm.application.contract.notification.NotificationResult;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Tests for {@link OffloadingReactiveNotificationSender}.
 *
 * <p>
 * The point of the class is that the blocking send does not happen on the
 * calling thread, so that is what is pinned hardest: a sender that delegated
 * eagerly would pass a result assertion and still stall the event loop.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class OffloadingReactiveNotificationSenderTest {

    /** The address every fixture notification is sent to. */
    private static final String RECIPIENT = "someone@example.com";

    /** How long a test waits for the offloaded send before failing. */
    private static final Duration TIMEOUT = Duration.ofSeconds(5);

    @Test
    @DisplayName("Should emit the backend's result and complete")
    void shouldEmitTheBackendResult() {

        // Arrange
        final NotificationResult expected = NotificationResult.delivered(NotificationChannel.MAIL, "id-1");
        final OffloadingReactiveNotificationSender sender
            = new OffloadingReactiveNotificationSender(notification -> expected);

        // Act
        final NotificationResult actual = block(sender);

        // Assert
        assertThat(actual).isEqualTo(expected);
    }

    @Test
    @DisplayName("Should run the blocking send off the calling thread")
    void shouldRunTheSendOffTheCallingThread() {

        // Arrange — the whole reason the class exists: on a reactive application the caller is an
        // event-loop thread, and a send that ran there would stall every other request it carries.
        final AtomicReference<String> sendThread = new AtomicReference<>();
        final OffloadingReactiveNotificationSender sender = new OffloadingReactiveNotificationSender(notification -> {

            sendThread.set(Thread.currentThread().getName());
            return NotificationResult.delivered(NotificationChannel.MAIL, null);
        });

        // Act
        block(sender);

        // Assert
        assertThat(sendThread.get()).isNotNull().isNotEqualTo(Thread.currentThread().getName());
    }

    @Test
    @DisplayName("Should not send until the publisher is subscribed to")
    void shouldNotSendUntilSubscribed() {

        // Arrange — a reactive method that returns at assembly time has not done anything yet.
        final AtomicBoolean sent = new AtomicBoolean();
        final OffloadingReactiveNotificationSender sender = new OffloadingReactiveNotificationSender(notification -> {

            sent.set(true);
            return NotificationResult.delivered(NotificationChannel.MAIL, null);
        });

        // Act
        sender.notify(notification());

        // Assert
        assertThat(sent).isFalse();
    }

    @Test
    @DisplayName("Should signal the backend's failure to the subscriber")
    void shouldSignalTheBackendFailure() {

        // Arrange
        final OffloadingReactiveNotificationSender sender = new OffloadingReactiveNotificationSender(notification -> {

            throw new NotificationException("the provider refused the connection");
        });

        // Act + Assert — a swallowed failure would report a send that never happened.
        assertThatThrownBy(() -> block(sender)).isInstanceOf(NotificationException.class);
    }

    private static NotificationResult block(final OffloadingReactiveNotificationSender sender) {

        return Mono.from(JdkFlowAdapter.flowPublisherToFlux(sender.notify(notification()))).block(TIMEOUT);
    }

    private static Notification notification() {

        return Notification.of(NotificationChannel.MAIL, RECIPIENT, "Confirm your address", "Your code is 123456");
    }
}
