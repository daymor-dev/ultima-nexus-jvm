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

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.test.functional.spring.FTTestBase;

/**
 * Functional test interface for the generated htmx frontend, driven end-to-end
 * against a running application over a real database.
 *
 * <p>
 * The default tests submit a form-encoded create to the generated
 * {@code {Entity}HtmxController}, then fetch the list route and assert the
 * server-rendered HTML table carries every submitted value and the framework's
 * list-table marker — proving the neutral view model renders real data through
 * the htmx backend. The generator emits the suite only for an entity whose
 * frontend selected the htmx backend; the Vaadin data-binding is proven by the
 * generated browserless render test instead. The picture and upload tests are
 * the separate {@link FTFrontendThumbnailTest} and {@link FTFrontendUploadTest},
 * mixed in only for an entity that declares image renditions or offers an
 * upload.
 * </p>
 *
 * <p>
 * Compose this interface in a concrete FT class and implement
 * {@link #frontendCreateForm()}; the generator supplies it from the same view
 * model that produced the views.
 * </p>
 *
 * {@snippet :
 * import org.springframework.boot.test.context.SpringBootTest;
 *
 * @SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
 * class NoteFrontendFT implements FTFrontendFullstackTest {
 *
 *     @Override
 *     public FrontendCreateForm frontendCreateForm() {
 *
 *         return new FrontendCreateForm("/ui/notes", Map.of("title", "Sample", "body", "Hello"));
 *     }
 *
 *     // ... getClient(), getBasePath(), ...
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    FTTestBase
 * @since  0.9.0
 */
public interface FTFrontendFullstackTest extends FTTestBase {

    /** The CSS class the framework's list template stamps on its table. */
    String LIST_TABLE_MARKER = "un-table";

    /** The CSS class the framework's form template stamps on its form. */
    String FORM_MARKER = "un-form";

    /**
     * Returns the neutral description of the generated htmx create form — the UI
     * path and the sample values to submit.
     *
     * @return The create-form description supplied by the generator.
     */
    FrontendCreateForm frontendCreateForm();

    /**
     * Submits a form create and asserts the persisted row renders in the
     * server-side htmx list with every submitted value.
     */
    @Test
    @DisplayName("htmx form create renders the persisted row in the list")
    default void shouldRenderPersistedRowInHtmxListAfterFormCreate() {

        final FrontendCreateForm form = frontendCreateForm();

        FrontendPages.postForm(this, form.uiBasePath(), form);

        FrontendPages.assertContainsValues(FrontendPages.fetchHtml(this, form.uiBasePath()), LIST_TABLE_MARKER,
            form.fieldValues());
    }

    /**
     * Creates a row then opens its edit form, and asserts the form renders every
     * persisted value — proving the generated edit-form handler loads the entity
     * through the htmx backend.
     */
    @Test
    @DisplayName("htmx edit form loads and renders the persisted row")
    default void shouldRenderPersistedValuesInHtmxEditForm() {

        final FrontendCreateForm form = frontendCreateForm();
        final String id = FrontendPages.createRowAndReadId(this, form);

        FrontendPages.assertContainsValues(
            FrontendPages.fetchHtml(this, form.uiBasePath() + FrontendPages.FORM_PATH + id), FORM_MARKER,
            form.fieldValues());
    }

    /**
     * Creates a row then submits an update to its identified path, and asserts the
     * updated row renders in the list — proving the generated update handler
     * persists and re-renders through the htmx backend.
     */
    @Test
    @DisplayName("htmx update persists and re-renders the row in the list")
    default void shouldReRenderRowAfterHtmxUpdate() {

        final FrontendCreateForm form = frontendCreateForm();
        final String id = FrontendPages.createRowAndReadId(this, form);

        FrontendPages.postForm(this, form.uiBasePath() + "/" + id, form);

        FrontendPages.assertContainsValues(FrontendPages.fetchHtml(this, form.uiBasePath()), LIST_TABLE_MARKER,
            form.fieldValues());
    }
}
