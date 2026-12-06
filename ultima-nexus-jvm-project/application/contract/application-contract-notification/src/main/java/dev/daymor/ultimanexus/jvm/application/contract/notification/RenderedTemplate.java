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

import org.jspecify.annotations.Nullable;

/**
 * The vendor-neutral output of one
 * {@link NotificationTemplatePort#render} call.
 *
 * <p>
 * A rendered template carries the pieces a {@link Notification} needs
 * filled in: the {@code subject} and both body forms. A template engine
 * that produces only markup leaves {@code textBody} empty and the mail
 * backend derives the plain part; an engine that produces only text
 * leaves {@code htmlBody} {@code null}. No template-engine type appears
 * here, so the same rendered result is usable by every channel backend.
 * </p>
 *
 * {@snippet :
 *
 * RenderedTemplate rendered = templatePort.render("welcome", Map.of("name", "Ada"));
 *
 * Notification notification = Notification.builder(NotificationChannel.MAIL, "ada@example.com")
 *     .subject(rendered.subject())
 *     .textBody(rendered.textBody())
 *     .htmlBody(rendered.htmlBody())
 *     .build();
 * }
 *
 * @param  subject  the rendered subject or title, or {@code null} when
 *                  the template produced none.
 * @param  textBody the rendered plain-text body, never {@code null},
 *                  possibly empty.
 * @param  htmlBody the rendered rich body, or {@code null} when the
 *                  template produced none.
 * @author          Malcolm Rozé
 * @see             NotificationTemplatePort
 * @since           0.9.0
 */
public record RenderedTemplate(@Nullable String subject, String textBody, @Nullable String htmlBody) {

    /**
     * Canonical constructor enforcing a non-null plain-text body.
     *
     * @param subject  the rendered subject, or {@code null}.
     * @param textBody the rendered plain-text body.
     * @param htmlBody the rendered rich body, or {@code null}.
     */
    public RenderedTemplate {

        Objects.requireNonNull(textBody, "textBody");
    }

    /**
     * Creates a rendered template carrying only a subject and a
     * plain-text body.
     *
     * @param  subject  the rendered subject, or {@code null}.
     * @param  textBody the rendered plain-text body.
     * @return          the rendered template.
     */
    public static RenderedTemplate of(final @Nullable String subject, final String textBody) {

        return new RenderedTemplate(subject, textBody, null);
    }
}
