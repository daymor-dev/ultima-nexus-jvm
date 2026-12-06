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

import java.util.Objects;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The picture of each row of the generated htmx list, for an entity that declares image renditions.
 *
 * <p>
 * The generator mixes this suite in only when the entity declares image renditions, and supplies the
 * {@link FrontendCreateForm#thumbnailPath()} the picture is read from.
 * </p>
 *
 * {@snippet :
 * import org.springframework.boot.test.context.SpringBootTest;
 *
 * @SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
 * class NoteFrontendFT implements FTFrontendThumbnailTest {
 *
 *     @Override
 *     public FrontendCreateForm frontendCreateForm() {
 *
 *         return new FrontendCreateForm("/ui/notes", Map.of("title", "Sample"), "/photoThumbnail/variants/144.webp",
 *             null);
 *     }
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    FTFrontendFullstackTest
 * @since  0.9.0
 */
public interface FTFrontendThumbnailTest extends FTFrontendFullstackTest {

    /**
     * Creates a row then fetches the list, and asserts the row leads with its
     * picture offered at every rendition — proving the generated htmx list reads
     * the entity's image renditions by the row's identifier.
     */
    @Test
    @DisplayName("htmx list leads each row with its picture when the entity has image renditions")
    default void shouldLeadEachHtmxRowWithItsPictureWhenTheEntityHasImageRenditions() {

        final FrontendCreateForm form = frontendCreateForm();
        final String thumbnailPath = Objects.requireNonNull(form.thumbnailPath(), "thumbnailPath");
        final String id = FrontendPages.createRowAndReadId(this, form);
        final String body = Objects.requireNonNull(FrontendPages.fetchHtml(this, form.uiBasePath()));

        assertTrue(body.contains("srcset=\"") && body.contains("/" + id + thumbnailPath),
            () -> "the htmx list must lead row "
                + id
                + " with its picture read from "
                + thumbnailPath
                + ", offered as a srcset; got: "
                + body);
    }
}
