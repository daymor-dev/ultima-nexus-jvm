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

package dev.daymor.ultimanexus.jvm.processor.java.spring.stack;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.Function;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.processor.common.storefile.ImageRenditionSet;
import dev.daymor.ultimanexus.jvm.processor.common.storefile.StoreFileConfig;
import dev.daymor.ultimanexus.jvm.processor.common.storefile.StoreFileConfigs;

/**
 * What an entity's attachments add to its generated Compose screens: the record's picture, when an
 * attachment declares image renditions, and one file section per other uploadable attachment.
 *
 * <p>
 * The picture's source is shown as the picture — a thumbnail on the list, the image with a control that
 * frames and sends a new one on the detail screen — so it gets no file section of its own; every other
 * attachment a client may upload to is listed, attached to and removed from in its own section.
 * </p>
 *
 * {@snippet :
 *
 * ComposeAttachments attachments = ComposeAttachments.of("Ticket", storeFiles);
 *
 * boolean offersFiles = attachments.any();
 * }
 *
 * @param  images   the record's picture, or {@code null} when no attachment declares image renditions.
 * @param  sections the file sections, in declaration order.
 * @author          Malcolm Rozé
 * @since           0.9.0
 */
record ComposeAttachments(@Nullable ImageRenditionSet images, List<ComposeAttachmentSection> sections) {

    /**
     * Canonical constructor copying the sections.
     *
     * @param images   the record's picture, or {@code null}.
     * @param sections the file sections.
     */
    ComposeAttachments {

        sections = Collections.unmodifiableList(new ArrayList<>(sections));
    }

    /**
     * The attachments of an entity as its screens present them.
     *
     * @param  entity     the entity's simple name.
     * @param  storeFiles the entity's attachments.
     * @return            the picture and the file sections.
     */
    static ComposeAttachments of(final String entity, final StoreFileConfigs storeFiles) {

        final ImageRenditionSet images = storeFiles.firstImageRenditionSet().orElse(null);
        final List<ComposeAttachmentSection> sections = new ArrayList<>();

        for (final StoreFileConfig attachment: storeFiles.uploadable()) {

            if (images == null || !images.source().name().equals(attachment.name())) {

                sections.add(new ComposeAttachmentSection(entity, attachment));
            }
        }

        return new ComposeAttachments(images, sections);
    }

    /**
     * Whether the screens list any attachment, which decides the picker and the file-opening callback they
     * take.
     *
     * @return {@code true} when at least one file section is emitted.
     */
    boolean any() {

        return !sections.isEmpty();
    }

    /**
     * Whether the screens upload anything, which decides the picker they take: a file section needs one to
     * attach to, and so does the picture's control, which frames a chosen image and sends it.
     *
     * @return {@code true} when the entity has a picture or at least one file section.
     */
    boolean uploads() {

        return images != null || any();
    }

    /**
     * Every section's presentation-state properties.
     *
     * @return the properties, or empty.
     */
    String stateProperties() {

        return joined(ComposeAttachmentSection::stateProperties);
    }

    /**
     * Every section's intents.
     *
     * @return the intents, or empty.
     */
    String intents() {

        return joined(ComposeAttachmentSection::intents);
    }

    /**
     * Every section's accepted-types constant.
     *
     * @return the constants, or empty.
     */
    String acceptedTypesConstants() {

        return joined(ComposeAttachmentSection::acceptedTypesConstant);
    }

    /**
     * Every section on the detail screen.
     *
     * @return the sections, or empty.
     */
    String screenSections() {

        return joined(ComposeAttachmentSection::screenSection);
    }

    /**
     * Every section's load effect.
     *
     * @return the effects, or empty.
     */
    String loadEffects() {

        return joined(ComposeAttachmentSection::loadEffect);
    }

    private String joined(final Function<ComposeAttachmentSection, String> rendered) {

        final StringBuilder joined = new StringBuilder();

        for (final ComposeAttachmentSection section: sections) {

            joined.append(rendered.apply(section));
        }

        return joined.toString();
    }
}
