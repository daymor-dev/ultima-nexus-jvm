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

package dev.daymor.ultimanexus.jvm.infrastructure.frontend.vaadin;

import java.util.ArrayList;
import java.util.List;

import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.upload.Upload;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.application.contract.file.UploadedFile;
import dev.daymor.ultimanexus.jvm.application.contract.ui.FrontendAttachmentAccessor;
import dev.daymor.ultimanexus.jvm.application.contract.ui.UiAttachment;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link AttachmentUploads}: an upload per attachment while a record is edited, told the
 * accepted types and size up front, and none while a record is created.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class AttachmentUploadsTest {

    /** The attachment the fixture offers. */
    private static final String LABEL = "label";

    /** The one content type it accepts. */
    private static final String PDF = "application/pdf";

    /** Its size limit. */
    private static final long ONE_MEGABYTE = 1_048_576L;

    @Test
    void shouldOfferOneUploadPerAttachmentWhileRecordIsEdited() {

        final AttachmentUploads<Long> uploads = uploads();

        uploads.showFor("7");

        assertThat(uploads.isVisible()).isTrue();
        assertThat(uploadsIn(uploads)).singleElement().satisfies(upload -> {

            assertThat(upload.getId()).contains(AttachmentUploads.UPLOAD_ID_PREFIX + LABEL);
            assertThat(upload.getAcceptedMimeTypes()).containsExactly(PDF);
            assertThat(upload.getMaxFileSize()).isEqualTo((int) ONE_MEGABYTE);
        });
    }

    @Test
    void shouldOfferNothingWhileRecordIsCreated() {

        final AttachmentUploads<Long> uploads = uploads();

        uploads.showFor(null);

        assertThat(uploads.isVisible()).isFalse();
        assertThat(uploadsIn(uploads)).isEmpty();
    }

    private static AttachmentUploads<Long> uploads() {

        return new AttachmentUploads<>("Parcel", new FrontendAttachmentAccessor<>() {

            @Override
            public List<UiAttachment> attachments() {

                return List.of(new UiAttachment(LABEL, "Label", List.of(PDF), ONE_MEGABYTE));
            }

            @Override
            public void attach(final Long id, final String attachment, final UploadedFile file) {

                throw new AssertionError("nothing is uploaded by these tests");
            }
        }, Long::valueOf);
    }

    private static List<Upload> uploadsIn(final Component root) {

        final List<Upload> found = new ArrayList<>();
        root.getChildren().forEach(child -> {

            if (child instanceof final Upload upload) {

                found.add(upload);
            } else {

                found.addAll(uploadsIn(child));
            }
        });
        return found;
    }
}
