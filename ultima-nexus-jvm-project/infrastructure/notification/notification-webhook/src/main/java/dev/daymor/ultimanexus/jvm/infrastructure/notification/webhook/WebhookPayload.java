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

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.application.contract.notification.Notification;
import dev.daymor.ultimanexus.jvm.application.contract.notification.NotificationAttachment;

/**
 * The JSON body posted to a webhook endpoint for one
 * {@link Notification}.
 *
 * <p>
 * The wire shape of the webhook channel, kept separate from
 * {@link Notification} so the contract can evolve without silently
 * changing what receivers are sent. Attachment bytes are deliberately
 * not inlined: a webhook body is a JSON document, and embedding
 * arbitrary binary content would bloat it unpredictably, so each
 * attachment is described by its name, media type, and size while the
 * content stays out of the payload.
 * </p>
 *
 * {@snippet :
 * WebhookPayload payload = WebhookPayload.from(notification);
 *
 * httpClientPort.send(HttpRequest.of(HttpMethod.POST, "notifications", "/hooks", payload), Void.class);
 * }
 *
 * @param  channel     the channel the notification was sent on.
 * @param  recipients  the recipients the notification was addressed to.
 * @param  subject     the subject, or {@code null} when it carried none.
 * @param  textBody    the plain-text body.
 * @param  htmlBody    the rich body, or {@code null} when it carried
 *                     none.
 * @param  attachments the attachment descriptors, without their content.
 * @param  metadata    the free-form metadata the send carried.
 * @author             Malcolm Rozé
 * @see                WebhookNotificationSender
 * @since              0.9.0
 */
public record WebhookPayload(
    String channel, List<String> recipients, @Nullable String subject, String textBody, @Nullable String htmlBody,
    List<WebhookPayload.Attachment> attachments, Map<String, String> metadata) {

    /**
     * Canonical constructor enforcing non-null components and defensive
     * order-preserving copies of the collections.
     *
     * @param channel     the channel the notification was sent on.
     * @param recipients  the recipients the notification was addressed
     *                    to.
     * @param subject     the subject, or {@code null}.
     * @param textBody    the plain-text body.
     * @param htmlBody    the rich body, or {@code null}.
     * @param attachments the attachment descriptors.
     * @param metadata    the free-form metadata the send carried.
     */
    public WebhookPayload {

        Objects.requireNonNull(channel, "channel");
        Objects.requireNonNull(recipients, "recipients");
        Objects.requireNonNull(textBody, "textBody");
        Objects.requireNonNull(attachments, "attachments");
        Objects.requireNonNull(metadata, "metadata");

        recipients = Collections.unmodifiableList(new ArrayList<>(recipients));
        attachments = Collections.unmodifiableList(new ArrayList<>(attachments));
        metadata = Collections.unmodifiableMap(new LinkedHashMap<>(metadata));
    }

    /**
     * Converts a neutral notification into its webhook wire shape.
     *
     * @param  notification the notification to convert, never
     *                      {@code null}.
     * @return              the payload to post, never {@code null}.
     */
    public static WebhookPayload from(final Notification notification) {

        final List<Attachment> descriptors = notification.attachments().stream().map(WebhookPayload::describe).toList();

        return new WebhookPayload(notification.channel().name(), notification.recipients(), notification.subject(),
            notification.textBody(), notification.htmlBody(), descriptors, notification.metadata());
    }

    private static Attachment describe(final NotificationAttachment attachment) {

        return new Attachment(attachment.filename(), attachment.contentType(), attachment.size());
    }

    /**
     * Describes one attachment on the wire without its content.
     *
     * <p>
     * A receiver needs to know what was attached far more often than it
     * needs the bytes, and the bytes are what would make the JSON body
     * unbounded — so the descriptor travels and the content does not.
     * </p>
     *
     * {@snippet :
     *
     * WebhookPayload.Attachment descriptor = new WebhookPayload.Attachment("invoice.pdf", "application/pdf", 8192);
     * }
     *
     * @param  filename    the name the attachment was carried under.
     * @param  contentType the media type of the attachment.
     * @param  size        the attachment size in bytes.
     * @author             Malcolm Rozé
     * @see                WebhookPayload
     * @since              0.9.0
     */
    public record Attachment(String filename, String contentType, int size) {}
}
