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

package dev.daymor.ultimanexus.jvm.test.functional.spring.frontend;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

import org.jspecify.annotations.Nullable;

/**
 * A neutral description of the generated frontend's htmx UI: the path the views
 * mount at and the sample form values to submit for a create.
 *
 * <p>
 * The generator emits one {@code FrontendCreateForm} per entity from the same
 * view model that produced the views, so the field names and their string forms
 * match what the generated {@code {Entity}HtmxController} accepts. The mixin's
 * default tests submit these values and assert the persisted row renders in the
 * list. The generator describes only an entity whose frontend selected the htmx
 * backend.
 * </p>
 *
 * <p>
 * When the entity declares image renditions, {@code thumbnailPath} names where
 * a row's picture is read from below the row's identifier, and the mixin asserts
 * every created row leads with it.
 * </p>
 *
 * <p>
 * When the entity has an attachment a person may add a file to, {@code upload}
 * names one, and the mixin adds a file to it through the edit page.
 * </p>
 *
 * {@snippet :
 *
 * FrontendCreateForm form = new FrontendCreateForm("/ui/notes", Map.of("title", "Sample", "body", "Hello"));
 * }
 *
 * @param  uiBasePath    the htmx UI base path (for example {@code "/ui/notes"})
 * @param  fieldValues   the ordered editable field name to string-form value
 *                       pairs to submit for a create
 * @param  thumbnailPath where a row's picture is read from below the row's
 *                       identifier (for example
 *                       {@code "/photoThumbnail/variants/144.webp"}), or
 *                       {@code null} when the entity declares no image
 *                       renditions
 * @param  upload        the attachment the edit page adds a file to, or
 *                       {@code null} when the entity offers no upload
 * @author               Malcolm Rozé
 * @since                0.9.0
 */
public record FrontendCreateForm(
    String uiBasePath, Map<String, String> fieldValues, @Nullable String thumbnailPath,
    @Nullable FrontendUpload upload) {

    /**
     * Canonical constructor preserving the field-value insertion order while
     * preventing external mutation.
     *
     * @param uiBasePath    the htmx UI base path
     * @param fieldValues   the ordered field name to value pairs
     * @param thumbnailPath where a row's picture is read from, or {@code null}
     * @param upload        the attachment the edit page adds a file to, or {@code null}
     */
    public FrontendCreateForm {

        fieldValues = Collections.unmodifiableMap(new LinkedHashMap<>(fieldValues));
    }

    /**
     * Describes the create form of an entity whose rows lead with no picture.
     *
     * @param uiBasePath  the htmx UI base path
     * @param fieldValues the ordered field name to value pairs
     */
    public FrontendCreateForm(final String uiBasePath, final Map<String, String> fieldValues) {

        this(uiBasePath, fieldValues, null, null);
    }
}
