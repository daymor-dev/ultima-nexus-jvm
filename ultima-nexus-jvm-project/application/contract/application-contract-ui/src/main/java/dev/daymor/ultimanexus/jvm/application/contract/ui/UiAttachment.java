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

package dev.daymor.ultimanexus.jvm.application.contract.ui;

import java.util.List;
import java.util.Objects;

/**
 * One attachment a record's form lets a person add a file to.
 *
 * <p>
 * Carries what a renderer needs to offer the upload before anything is sent: the attachment's name, the label
 * it is shown under — translated like a field's, under the entity's field key for the name — the content types
 * it accepts and the largest file it takes, so a browser can refuse a wrong file at once. The attachment itself
 * enforces both again when the file arrives;
 * these only spare the person a round trip.
 * </p>
 *
 * {@snippet :
 *
 * UiAttachment artwork = new UiAttachment("artwork", "Artwork", List.of("image/png", "image/jpeg"), 5L * 1024 * 1024);
 * }
 *
 * @param  name         the attachment's name, as its endpoints and generated code spell it.
 * @param  label        the label shown when no translation names the attachment.
 * @param  contentTypes the accepted content types, empty when any is accepted; declaration order kept.
 * @param  maxBytes     the largest file accepted, in bytes; zero when unbounded.
 * @author              Malcolm Rozé
 * @since               0.9.0
 */
public record UiAttachment(String name, String label, List<String> contentTypes, long maxBytes) {

    /**
     * Copies the content types.
     *
     * @param name         the attachment's name.
     * @param label        the label shown when no translation names the attachment.
     * @param contentTypes the accepted content types.
     * @param maxBytes     the largest file accepted, zero when unbounded.
     */
    public UiAttachment {

        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(label, "label");
        contentTypes = List.copyOf(contentTypes);
    }

    /**
     * The same attachment shown under another label, such as a translated one.
     *
     * {@snippet :
     *
     * UiAttachment translated = artwork.labelled("Pochette");
     * }
     *
     * @param  shownAs the label to show.
     * @return         the attachment under that label.
     */
    public UiAttachment labelled(final String shownAs) {

        return new UiAttachment(name, shownAs, contentTypes, maxBytes);
    }

    /**
     * The accepted types as an HTML {@code accept} attribute value.
     *
     * {@snippet :
     *
     * String accept = artwork.acceptAttribute(); // "image/png,image/jpeg"
     * }
     *
     * @return the types joined by commas, empty when any is accepted.
     */
    public String acceptAttribute() {

        return String.join(",", contentTypes);
    }
}
