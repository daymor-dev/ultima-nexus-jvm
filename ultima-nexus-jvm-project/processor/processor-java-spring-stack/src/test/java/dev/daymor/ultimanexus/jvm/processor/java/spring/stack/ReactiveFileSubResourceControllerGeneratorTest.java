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

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.java.spring.file.AttachmentShape;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for the reactive attachment sub-resource controller.
 *
 * <p>
 * The controller translates HTTP only; the write order lives in the attachment service and is pinned by
 * {@link ReactiveFileAttachmentsGeneratorTest}. What is pinned here is which endpoints each kind of
 * attachment gets, whether an upload streams or is held for the readers that need every byte, and how a
 * read addressed by purpose answers a client that already holds the file.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ReactiveFileSubResourceControllerGeneratorTest {

    /** The path segment of the artwork. */
    private static final String ARTWORK_SEGMENT = "artwork";

    /** How far past the guard its refusal is looked for. */
    private static final int GUARD_SPAN = 160;

    /** What a read by purpose ends on when the record holds no file. */
    private static final String NO_CONTENT = ".switchIfEmpty(Mono.just(ResponseEntity.noContent().build()))";

    /** What a read by identifier ends on when the file is not there. */
    private static final String NOT_FOUND
        = ".switchIfEmpty(Mono.error(new ResponseStatusException(HttpStatus.NOT_FOUND)))";

    /** The stem of the plain audio attachment. */
    private static final String AUDIO = "TrackAudio";

    /** The stem of the inspected artwork attachment. */
    private static final String ARTWORK = "TrackArtwork";

    @Test
    void shouldStreamAnUploadNothingReadsBeforeStoringIt() {

        assertThat(audioController()).as("a plain upload flows to the store without being held")
            .contains("attachments.attach(id, file.filename(), contentType, bytes, uploaded::get)")
            .doesNotContain("DataBufferUtils.join(");
    }

    @Test
    void shouldHoldAnInspectedUploadWholeWithinTheDeclaredCeiling() {

        assertThat(artworkController())
            .as("the ceiling is checked on every buffer before the joined bytes reach an inspector")
            .contains("DataBufferUtils.join(file.content()")
            .contains("UPLOAD_LIMITS.rejectOversized(uploaded.addAndGet(buffer.readableByteCount()))")
            .contains("attachments.attach(id, UploadedFile.ofBytes(file.filename(), contentType, bytes))");
    }

    @Test
    void shouldServeTheCurrentFileWithoutItsIdWhenTheAttachmentHoldsOne() {

        assertThat(artworkController()).contains("@GetMapping(\"/current\")").doesNotContain("/variants/{variant}");
    }

    @Test
    void shouldOfferNoWriteWhenTheAttachmentIsDerived() {

        assertThat(renditionController()).as("the server writes a derived attachment; no client may")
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

        assertThat(renditionController()).contains("@GetMapping(\"/variants/{variant}\")")
            .contains("currentRows(id).filter(row -> row.getFilename().equals(variant)).next()")
            .as("the renditions of the artwork's current upload, never those of one being written or replaced")
            .contains("JOIN track_artwork_current c ON c.owner_id = f.owner_id AND c.source_id = f.source_id");
    }

    @Test
    void shouldAnswerNotFoundForVariantNameTheEntityDoesNotDeclareBeforeLookingForFile() {

        final String source = renditionController();
        final int guard = source.indexOf("if (!List.of(\"144.webp\", \"512.webp\").contains(variant))");

        assertThat(guard).as("an undeclared name is an unknown address, never a record without a file").isNotNegative();
        assertThat(source.substring(guard, guard + GUARD_SPAN))
            .contains("return Mono.error(new ResponseStatusException(HttpStatus.NOT_FOUND));");
        assertThat(guard)
            .isLessThan(source.indexOf("currentRows(id).filter(row -> row.getFilename().equals(variant))"));
    }

    @Test
    void shouldAnswerNotModifiedBeforeTouchingTheStore() {

        final String source = renditionController();

        assertThat(source.indexOf("FileEntityTags.matches(ifNoneMatch, row.getId())"))
            .as("a revalidation that still matches costs no read of the store")
            .isNotNegative()
            .isLessThan(source.indexOf("fileStoragePort.retrieve("));
    }

    @Test
    void shouldLetClientsKeepFileButRevalidateIt() {

        // Without an explicit value the security chain's no-store default applies, and the tag never saves
        // a download; private because a file is read by an authorised caller.
        assertThat(renditionController()).contains(".cacheControl(FileEntityTags.revalidated())");
    }

    @Test
    void shouldAnswerNotFoundWhenTheServiceHadNothingToDetach() {

        assertThat(audioController()).contains("attachments.detach(id, fileId)").contains(NOT_FOUND);
    }

    // A record without a picture is not an error: the read by purpose answers 204 No Content, so a list of records
    // some of which have no picture does not make the browser log a failed request per row. A file named by its own
    // identifier is still a 404.
    @Test
    void shouldAnswerNoContentForRecordWithoutFileWhenReadByPurpose() {

        assertThat(artworkController()).contains(NO_CONTENT);
        assertThat(renditionController()).contains(NO_CONTENT);
    }

    @Test
    void shouldStillAnswerNotFoundForFileNamedByItsOwnIdentifier() {

        assertThat(artworkController()).contains(NOT_FOUND);
    }

    private static String controller(final String stem, final String segment, final AttachmentShape shape) {

        return new ReactiveFileSubResourceControllerGenerator(ReactiveFileFixtures.config(stem, segment), shape)
            .generate()
            .toString();
    }

    @Test
    void shouldReadTheOwnerOnlyWhenNoFileIsFoundSoMissingRecordIsNotFoundNotNoContent() {

        final String source = new ReactiveFileSubResourceControllerGenerator(
            ReactiveFileFixtures.probedConfig(ARTWORK, ARTWORK_SEGMENT), ReactiveFileFixtures.artwork()).generate()
            .toString();

        assertThat(source).contains("private final TrackService entityService;")
            .contains(".switchIfEmpty(Mono.defer(() -> ReactorFlow.toFlux(entityService.findById(id)).next()")
            .contains("new NotFoundException(TrackEntity.class, id)")
            .contains(".thenReturn(ResponseEntity.noContent().build())");
        assertThat(artworkController()).doesNotContain("entityService");
    }

    private static String audioController() {

        return controller(AUDIO, "audio", ReactiveFileFixtures.audio());
    }

    private static String artworkController() {

        return controller(ARTWORK, ARTWORK_SEGMENT, ReactiveFileFixtures.artwork());
    }

    private static String renditionController() {

        return controller("TrackArtworkRendition", "artworkRendition", ReactiveFileFixtures.rendition());
    }
}
