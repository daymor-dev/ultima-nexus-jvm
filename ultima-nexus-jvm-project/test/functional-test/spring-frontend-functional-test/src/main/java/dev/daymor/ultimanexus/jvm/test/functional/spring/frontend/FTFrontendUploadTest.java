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

import java.io.IOException;
import java.util.Objects;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Adding a file to an attachment through the generated htmx edit page, for an entity that offers an upload.
 *
 * <p>
 * The generator mixes this suite in only when the entity has an attachment a person may add a file to, and
 * supplies it as {@link FrontendCreateForm#upload()}.
 * </p>
 *
 * {@snippet :
 * import org.springframework.boot.test.context.SpringBootTest;
 *
 * @SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
 * class NoteFrontendFT implements FTFrontendUploadTest {
 *
 *     @Override
 *     public FrontendCreateForm frontendCreateForm() {
 *
 *         return new FrontendCreateForm("/ui/notes", Map.of("title", "Sample"), null,
 *             new FrontendUpload("attachment", "text/plain", "attachment.txt", false));
 *     }
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    FTFrontendFullstackTest
 * @since  0.9.0
 */
public interface FTFrontendUploadTest extends FTFrontendFullstackTest {

    /**
     * Creates a row, then adds a file to one of its attachments through the htmx
     * edit page, and asserts the page loads the uploads partial, the partial offers
     * that upload, and the attachment now lists the file — proving the generated upload handler stores through the
     * entity's attachment service.
     *
     * @throws IOException when the sample image cannot be encoded.
     */
    @Test
    @DisplayName("htmx edit page adds a file to the record's attachment")
    default void shouldAddFileThroughHtmxEditPage() throws IOException {

        final FrontendCreateForm form = frontendCreateForm();
        final FrontendUpload upload = Objects.requireNonNull(form.upload(), "upload");
        final String id = FrontendPages.createRowAndReadId(this, form);
        final String uploads = form.uiBasePath() + "/" + id + "/attachments";
        final String editPage = FrontendPages.fetchHtml(this, form.uiBasePath() + FrontendPages.FORM_PATH + id);
        final String section = FrontendPages.fetchHtml(this, uploads);

        requestClient().post()
            .uri(uploads + "/" + upload.attachment())
            .contentType(MediaType.MULTIPART_FORM_DATA)
            .body(FrontendUploads.part(upload))
            .exchange()
            .expectStatus()
            .is3xxRedirection();
        final String listed = requestClient().get()
            .uri(getBasePath() + "/" + id + "/" + upload.attachment())
            .exchange()
            .expectStatus()
            .isEqualTo(FrontendPages.HTTP_OK)
            .expectBody(String.class)
            .returnResult()
            .getResponseBody();

        assertTrue(
            editPage != null
                && editPage.contains(uploads)
                && section != null
                && section.contains("un-upload-" + upload.attachment())
                && listed != null
                && listed.contains(upload.filename()),
            () -> "the edit page must load the uploads, which must offer this attachment, and the attachment must "
                + "list the added file; got "
                + listed);
    }
}
