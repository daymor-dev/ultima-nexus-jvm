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

package dev.daymor.ultimanexus.jvm.processor.common.adapter;

import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Objects;
import java.util.Set;

import dev.daymor.ultimanexus.jvm.annotation.NotificationChannel;

/**
 * The neutral reading of a {@code @SendNotification} annotation.
 *
 * <p>
 * Carries what the generator needs to emit the notification output
 * adapter, with no channel-provider type anywhere: the channels the
 * send fans out to and the recipient / subject / body / template
 * expressions, each rendered from the entity's fields at send time.
 * </p>
 *
 * {@snippet :
 * NotificationDirective directive = SourceNotificationDirectiveReader.read(annotation);
 *
 * if (directive.channels().contains(NotificationChannel.MAIL)) {
 *
 *     // emit the mail leg of the send
 * }
 * }
 *
 * @param  channels the channels the notification fans out to, in
 *                  declaration order; never empty.
 * @param  to       the recipient template, or empty to resolve the
 *                  recipient from the channel's configuration.
 * @param  subject  the subject or title template, or empty when the
 *                  channel has no subject.
 * @param  body     the inline body template, or empty to render
 *                  {@link #template()} instead.
 * @param  template the logical template name, or empty to send
 *                  {@link #body()} as-is.
 * @author          Malcolm Rozé
 * @see             SourceNotificationDirectiveReader
 * @see             AdapterPlan
 * @since           0.9.0
 */
public record NotificationDirective(
    Set<NotificationChannel> channels, String to, String subject, String body, String template) {

    /**
     * Canonically copies the channel set, preserving declaration order
     * so the generated fan-out is deterministic across builds.
     *
     * @param channels the declared channels.
     * @param to       the recipient template.
     * @param subject  the subject template.
     * @param body     the body template.
     * @param template the logical template name.
     */
    public NotificationDirective {

        Objects.requireNonNull(channels, "channels");
        Objects.requireNonNull(to, "to");
        Objects.requireNonNull(subject, "subject");
        Objects.requireNonNull(body, "body");
        Objects.requireNonNull(template, "template");
        channels = Collections.unmodifiableSet(new LinkedHashSet<>(channels));
    }
}
