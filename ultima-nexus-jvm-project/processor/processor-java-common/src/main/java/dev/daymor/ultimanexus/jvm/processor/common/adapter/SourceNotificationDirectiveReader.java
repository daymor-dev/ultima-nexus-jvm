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

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import dev.daymor.ultimanexus.jvm.annotation.NotificationChannel;
import dev.daymor.ultimanexus.jvm.processor.source.SourceAnnotation;

/**
 * Reads a {@code @SendNotification} annotation into a neutral
 * {@link NotificationDirective}, from a language-neutral source model.
 *
 * <p>
 * A channel name that matches no declared constant is skipped rather than
 * failing the round; when that leaves no channel at all, mail is applied as the
 * conventional default.
 * </p>
 *
 * {@snippet :
 *
 * NotificationDirective directive = SourceNotificationDirectiveReader.read(annotation);
 * }
 *
 * @author Malcolm Rozé
 * @see    NotificationDirective
 * @see    SourceAdapterPlanReader
 * @since  0.9.0
 */
public final class SourceNotificationDirectiveReader {

    /** The {@code @SendNotification} channels attribute name. */
    private static final String CHANNELS_ATTR = "channels";

    /** The {@code @SendNotification} to attribute name. */
    private static final String TO_ATTR = "to";

    /** The {@code @SendNotification} subject attribute name. */
    private static final String SUBJECT_ATTR = "subject";

    /** The {@code @SendNotification} body attribute name. */
    private static final String BODY_ATTR = "body";

    /** The {@code @SendNotification} template attribute name. */
    private static final String TEMPLATE_ATTR = "template";

    private SourceNotificationDirectiveReader() {

        // Not instantiable
    }

    /**
     * Reads a {@code @SendNotification} annotation into a neutral directive,
     * applying the annotation's defaults for any attribute left unwritten.
     *
     * @param  annotation the {@code @SendNotification} annotation.
     * @return            the neutral directive, never {@code null}.
     */
    public static NotificationDirective read(final SourceAnnotation annotation) {

        return new NotificationDirective(channelsOf(annotation), annotation.stringValue(TO_ATTR).orElse(""),
            annotation.stringValue(SUBJECT_ATTR).orElse(""), annotation.stringValue(BODY_ATTR).orElse(""),
            annotation.stringValue(TEMPLATE_ATTR).orElse(""));
    }

    private static Set<NotificationChannel> channelsOf(final SourceAnnotation annotation) {

        final Set<NotificationChannel> channels = new LinkedHashSet<>();
        final List<String> declared = annotation.enumArrayValue(CHANNELS_ATTR);

        if (declared.isEmpty()) {

            annotation.enumValue(CHANNELS_ATTR).ifPresent(name -> addChannel(name, channels));
        } else {

            for (final String name: declared) {

                addChannel(name, channels);
            }
        }

        if (channels.isEmpty()) {

            channels.add(NotificationChannel.MAIL);
        }
        return channels;
    }

    private static void addChannel(final String name, final Set<NotificationChannel> target) {

        for (final NotificationChannel channel: NotificationChannel.values()) {

            if (channel.name().equals(name)) {

                target.add(channel);
                return;
            }
        }
    }
}
