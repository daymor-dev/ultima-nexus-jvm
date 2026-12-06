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

package dev.daymor.ultimanexus.jvm.processor.java.spring.file;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for the blocking attachment service of a source whose derived attachment is computed in the
 * background.
 *
 * <p>
 * The upload must not derive such an attachment, and must schedule its derivation only once the upload is
 * recorded, current and announced — a job claimed any earlier would find another upload current and derive
 * nothing. The derived rows still go with the upload they were derived from.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class FileAttachmentsBackgroundDerivationTest {

    /** The statement scheduling the backdrop's derivation. */
    private static final String ENQUEUE
        = "jobQueue.enqueue(JobRequest.of(TrackCoverBackdropDerivation.KIND, id.toString(), sourceId.toString()))";

    /** How a generated method ends: its closing brace at member indentation. */
    private static final String METHOD_END = "\n    }\n";

    /** The header of the generated method removing one file and the files derived from it. */
    private static final String ABANDON = "private List<FileRef> abandon(";

    /** The header of the generated method storing an upload. */
    private static final String ATTACH = "public TrackCoverFileEntity attach(";

    @Test
    void shouldNotDeriveTheBackgroundAttachmentInsideTheUpload() {

        // Act
        final String source = service();

        // Assert
        assertThat(source).as("the derivation bean belongs to the job handler, not to the upload")
            .doesNotContain("coverBackdropDerivation")
            .doesNotContain("recordCoverBackdrop(");
    }

    @Test
    void shouldEnqueueTheDerivationOnceTheUploadIsCurrentAndAnnounced() {

        // Act
        final String body = methodBody(service(), ATTACH);

        // Assert
        assertThat(body.indexOf(ENQUEUE)).as("scheduled after the upload is current and announced")
            .isGreaterThan(body.indexOf("previous = fileRepository.promote(id, sourceId)"))
            .isGreaterThan(body.indexOf("events.publishEvent"));
    }

    @Test
    void shouldEnqueueFromConditionalUploadOnlyWhenItWonTheSlot() {

        // Act
        final String body = methodBody(service(), "public Optional<TrackCoverFileEntity> attachIfEmpty(");

        // Assert
        assertThat(body.indexOf(ENQUEUE)).as("a lost claim returns before anything is scheduled")
            .isGreaterThan(body.indexOf("return Optional.empty()"));
    }

    @Test
    void shouldInjectTheJobQueueAndTheBackdropRepository() {

        // Act
        final String source = service();

        // Assert
        assertThat(source).contains("final JobQueuePort jobQueue")
            .contains("final TrackCoverBackdropFileRepository coverBackdropRepository");
    }

    @Test
    void shouldRemoveTheBackgroundDerivedFilesWithTheirSource() {

        // Act
        final String source = service();

        // Assert
        assertThat(methodBody(source, "private List<FileRef> removeUpload("))
            .contains("coverBackdropRepository.findByOwnerIdAndSourceId(id, sourceId)");
        assertThat(methodBody(source, ABANDON))
            .contains("coverBackdropRepository.findByOwnerIdAndSourceId(id, file.getSourceId())");
    }

    @Test
    void shouldScheduleNothingWhenEveryDerivationRunsOnUpload() {

        // Act
        final String source
            = new FileAttachmentsGenerator(FileGeneratorFixtures.config("TrackArtwork", "artwork", "track_artwork"),
                FileGeneratorFixtures.artwork()).generate().toString();

        // Assert
        assertThat(source).doesNotContain("JobQueuePort").doesNotContain("enqueue(");
    }

    @Test
    void shouldLeaveEverythingToTheTransactionThatAlreadyRemovedTheRow() {

        final String abandon = methodBody(service(), ABANDON);

        assertThat(abandon).as("a row another transaction removed first is not removed twice")
            .contains("if (!fileRepository.delete(file))")
            .contains("return List.of()");
    }

    private static String service() {

        return new FileAttachmentsGenerator(FileGeneratorFixtures.config("TrackCover", "cover", "track_cover"),
            FileGeneratorFixtures.cover()).generate().toString();
    }

    private static String methodBody(final String source, final String header) {

        final int start = source.indexOf(header);

        if (start < 0) {

            throw new IllegalArgumentException("The generated class declares no " + header);
        }
        return source.substring(start, source.indexOf(METHOD_END, start));
    }
}
