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
 * Unit tests for the blocking attachment sub-resource controller.
 *
 * <p>
 * The controller translates HTTP only; the write order lives in the attachment service and is pinned by
 * {@link FileAttachmentsGeneratorTest}. What is pinned here is which endpoints each kind of attachment
 * gets — a derived attachment must offer no write at all — and how a read addressed by purpose answers
 * a client that already holds the file.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class FileSubResourceControllerGeneratorTest {

    /** The probe of the owner that precedes the 204. */
    private static final String PROBE_BEFORE_NO_CONTENT
        = "if \\(metadata == null\\) \\{\\s+entityService\\.findById\\(id\\);"
            + "\\s+return ResponseEntity\\.noContent\\(\\)";

    /** The path segment of the artwork. */
    private static final String SEGMENT = "artwork";

    /** The bucket of the artwork. */
    private static final String BUCKET = "track_artwork";

    /** The statement of a 404. */
    private static final String NOT_FOUND_THROW = "throw new ResponseStatusException(HttpStatus.NOT_FOUND)";

    /** How far past the guard its refusal is looked for. */
    private static final int GUARD_SPAN = 160;

    /** The lookup of a derived file by its variant name. */
    private static final String FILTER_BY_NAME = ".filter(row -> row.getFilename().equals(variant))";

    /** What a read by purpose answers when the record holds no file. */
    private static final String NO_CONTENT = "return ResponseEntity.noContent().build();";

    /** The stem of the uploaded artwork attachment. */
    private static final String ARTWORK = "TrackArtwork";

    @Test
    void shouldHandTheUploadToTheAttachmentServiceAfterTheDeclaredLimits() {

        final String source = artworkController();

        assertThat(source.indexOf("UPLOAD_LIMITS.rejectOversized(file.getSize())"))
            .as("the declared type and size are refused before a byte is read")
            .isNotNegative()
            .isLessThan(source.indexOf("attachments.attach(id, upload)"));
    }

    @Test
    void shouldAnswerNotFoundWhenTheServiceHadNothingToDetach() {

        assertThat(artworkController()).contains("if (!attachments.detach(id, fileId))").contains(NOT_FOUND_THROW);
    }

    @Test
    void shouldServeTheCurrentFileWithoutItsIdWhenTheAttachmentHoldsOne() {

        assertThat(artworkController()).contains("@GetMapping(\"/current\")").doesNotContain("/variants/{variant}");
    }

    @Test
    void shouldReadThroughTheCurrentUploadWhenTheAttachmentHoldsOne() {

        assertThat(artworkController()).as("an upload still being written, or one being replaced, is never answered")
            .contains("fileRepository.findCurrentByOwnerId(id).stream().findFirst()")
            .contains("return fileRepository.findCurrentByOwnerId(id).stream()");
    }

    @Test
    void shouldOfferNoWriteWhenTheAttachmentIsDerived() {

        final String source = renditionController();

        assertThat(source).as("the server writes a derived attachment; no client may")
            .doesNotContain("@PostMapping")
            .doesNotContain("@DeleteMapping")
            .doesNotContain("FileAttachments");
    }

    // The published contract lists the variants the declaration fixes, so a client picks from them rather than
    // guessing a name the server answers with 404.
    @Test
    void shouldPublishTheDeclaredVariantsAsTheParametersAllowedValues() {

        assertThat(renditionController())
            .contains("@Parameter(schema = @Schema(allowableValues = {\"144.webp\", \"512.webp\"}))");
    }

    @Test
    void shouldServeDerivedFilesByTheirVariantName() {

        assertThat(renditionController()).contains("@GetMapping(\"/variants/{variant}\")").contains(FILTER_BY_NAME);
    }

    @Test
    void shouldAnswerNotFoundForVariantNameTheEntityDoesNotDeclareBeforeLookingForFile() {

        final String source = renditionController();
        final int guard = source.indexOf("if (!List.of(\"144.webp\", \"512.webp\").contains(variant))");

        assertThat(guard).as("an undeclared name is an unknown address, never a record without a file").isNotNegative();
        assertThat(source.substring(guard, guard + GUARD_SPAN)).contains(NOT_FOUND_THROW);
        assertThat(guard).isLessThan(source.indexOf(FILTER_BY_NAME));
    }

    @Test
    void shouldAnswerNotModifiedWhenTheClientHoldsTheFileItResolvesTo() {

        final String source = renditionController();

        assertThat(source.indexOf("FileEntityTags.matches(ifNoneMatch, metadata.getId())"))
            .as("the tag is compared before the store is read, so a revalidation costs no I/O")
            .isNotNegative()
            .isLessThan(source.indexOf("fileStoragePort.retrieve(ref)"));
    }

    @Test
    void shouldNameTheServedFileInEveryDownload() {

        assertThat(artworkController()).contains(".eTag(FileEntityTags.of(metadata.getId()))");
    }

    @Test
    void shouldLetClientsKeepFileButRevalidateIt() {

        // Without an explicit value the security chain's no-store default applies, and the tag never saves
        // a download; private because a file is read by an authorised caller.
        assertThat(artworkController()).contains(".cacheControl(FileEntityTags.revalidated())");
    }

    // The upload of the source is answered before a background derivation has run, so the derived attachment
    // reports where it stands; the job itself — its identifier, key and payload — stays on the server.
    @Test
    void shouldReportTheNewestBackgroundDerivationWhenTheAttachmentIsDerivedInTheBackground() {

        // Act
        final String source = new FileSubResourceControllerGenerator(
            FileGeneratorFixtures.config(FileGeneratorFixtures.BACKDROP_STEM, "coverBackdrop", "track_cover_backdrop"),
            FileGeneratorFixtures.backdrop()).generate().toString();

        // Assert
        assertThat(source).contains("@GetMapping(\"/derivation\")")
            .contains("public JobStatus derivation(@PathVariable UUID id)")
            .contains("return jobQueue.jobs(TrackCoverBackdropDerivation.KIND, id.toString()).stream()")
            .contains(".map(JobStatus::of)")
            .contains(".orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND))");
    }

    @Test
    void shouldReportNoDerivationWhenTheAttachmentIsDerivedOnUpload() {

        assertThat(renditionController()).doesNotContain("/derivation").doesNotContain("JobQueuePort");
    }

    @Test
    void shouldListTheChecksumOfEachFileOfDeduplicatingAttachment() {

        final String source
            = new FileSubResourceControllerGenerator(FileGeneratorFixtures.config("TrackAudio", "audio", "track_audio"),
                FileGeneratorFixtures.audio()).generate().toString();

        assertThat(source).contains("row.getSize(), row.getContentHash()))");
    }

    @Test
    void shouldListNoChecksumWhenTheAttachmentDoesNotDeduplicate() {

        assertThat(artworkController()).doesNotContain("getContentHash");
    }

    // A record without a picture is not an error: the read by purpose answers 204 No Content, so a list of records
    // some of which have no picture does not make the browser log a failed request per row. A file named by its own
    // identifier is still a 404, and the owner gate (a row the caller may not read) is still answered before.
    @Test
    void shouldAnswerNoContentForRecordWithoutFileWhenReadByPurpose() {

        assertThat(artworkController()).contains("findFirst().orElse(null)")
            .contains("if (metadata == null) {")
            .contains(NO_CONTENT);
        assertThat(renditionController()).contains(".findFirst().orElse(null)").contains(NO_CONTENT);
    }

    @Test
    void shouldStillAnswerNotFoundForFileNamedByItsOwnIdentifier() {

        assertThat(artworkController()).contains("findByOwnerIdAndId(id, fileId).orElseThrow(")
            .contains("new ResponseStatusException(HttpStatus.NOT_FOUND)");
    }

    @Test
    void shouldReadTheOwnerOnlyWhenNoFileIsFoundSoMissingRecordIsNotFoundNotNoContent() {

        final String source
            = new FileSubResourceControllerGenerator(FileGeneratorFixtures.probedConfig(ARTWORK, SEGMENT, BUCKET),
                FileGeneratorFixtures.artwork()).generate().toString();

        assertThat(source).contains("private final TrackService entityService;")
            .containsPattern(PROBE_BEFORE_NO_CONTENT);
        assertThat(artworkController()).doesNotContain("entityService").contains("return ResponseEntity.noContent()");
    }

    private static String artworkController() {

        return new FileSubResourceControllerGenerator(FileGeneratorFixtures.config(ARTWORK, SEGMENT, BUCKET),
            FileGeneratorFixtures.artwork()).generate().toString();
    }

    private static String renditionController() {

        return new FileSubResourceControllerGenerator(
            FileGeneratorFixtures.config(ARTWORK + "Rendition", "artworkRendition", "track_artwork_rendition"),
            FileGeneratorFixtures.rendition()).generate().toString();
    }
}
