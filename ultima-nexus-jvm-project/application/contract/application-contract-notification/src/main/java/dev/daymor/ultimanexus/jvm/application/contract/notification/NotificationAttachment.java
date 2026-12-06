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

package dev.daymor.ultimanexus.jvm.application.contract.notification;

import java.util.Objects;

/**
 * A vendor-neutral file carried alongside a {@link Notification}.
 *
 * <p>
 * The immutable carrier for a notification's binary payload: a
 * {@code filename} shown to the recipient, the {@code contentType}
 * declaring how to interpret the bytes, and the {@code content} itself.
 * Only channels with an attachment concept honour it — mail attaches the
 * file, the webhook channel encodes it, and SMS ignores it — so a
 * notification may carry attachments even when it fans out to a channel
 * that cannot deliver them.
 * </p>
 *
 * <p>
 * The content is held as a byte array, which the canonical constructor
 * and the accessor both copy, so an attachment cannot be mutated after
 * construction and is safe to share across the channels of one fan-out.
 * Attachments are therefore intended for payloads that fit comfortably in
 * memory; a large file is better referenced by a link in the body than
 * inlined here.
 * </p>
 *
 * {@snippet :
 *
 * NotificationAttachment invoice = NotificationAttachment.of("invoice.pdf", "application/pdf", pdfBytes);
 *
 * Notification notification = Notification.builder(NotificationChannel.MAIL, "user@example.com")
 *     .subject("Your invoice")
 *     .textBody("The invoice is attached.")
 *     .attachment(invoice)
 *     .build();
 * }
 *
 * @param  filename    the name shown to the recipient, never blank.
 * @param  contentType the media type of the content, never blank.
 * @param  content     the attachment bytes, defensively copied.
 * @author             Malcolm Rozé
 * @see                Notification
 * @since              0.9.0
 */
public record NotificationAttachment(String filename, String contentType, byte[] content) {

    /**
     * Canonical constructor enforcing non-null components and copying
     * the content so the attachment is immutable.
     *
     * @param filename    the name shown to the recipient.
     * @param contentType the media type of the content.
     * @param content     the attachment bytes.
     */
    public NotificationAttachment {

        Objects.requireNonNull(filename, "filename");
        Objects.requireNonNull(contentType, "contentType");
        Objects.requireNonNull(content, "content");
        content = content.clone();
    }

    /**
     * Creates an attachment from its name, media type, and bytes.
     *
     * @param  filename    the name shown to the recipient.
     * @param  contentType the media type of the content.
     * @param  content     the attachment bytes.
     * @return             the attachment.
     */
    public static NotificationAttachment of(final String filename, final String contentType, final byte[] content) {

        return new NotificationAttachment(filename, contentType, content);
    }

    /**
     * Returns a copy of the attachment bytes, so the caller cannot
     * mutate the attachment through the returned array.
     *
     * @return the attachment bytes, never {@code null}.
     */
    @Override
    public byte[] content() {

        return content.clone();
    }

    /**
     * Returns the number of bytes the attachment carries, without
     * copying the content.
     *
     * @return the content length in bytes.
     */
    public int size() {

        return content.length;
    }
}
