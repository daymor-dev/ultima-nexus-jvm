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

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for the reactive attachment service.
 *
 * <p>
 * Composition order decides what survives a failure part-way, and a green request never exercises that
 * path, so the order is pinned here: inspection and derivation on the bounded pool before any write, the
 * object before its row, derived files after the source row, cleanup that keeps the original failure,
 * and replaced rows removed only once everything new is recorded.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ReactiveFileAttachmentsGeneratorTest {

    /** The call storing the uploaded file. */
    private static final String STORE
        = "fileStoragePort.store(ReactiveFileStorageRequest.of(BUCKET, key, contentType, content))";

    /** Moves the chunked read onto the pool where blocking is allowed. */
    private static final String BOUNDED_SUBSCRIBE = ".subscribeOn(Schedulers.boundedElastic())";

    /** How a generated method ends: its closing brace at member indentation. */
    private static final String METHOD_END = "\n    }\n";

    /** The header of the generated method writing an upload. */
    private static final String WRITE = "Mono<TrackArtworkFileEntity> write(";

    /** The declaration of the generated helper removing rows matched by a query. */
    private static final String REMOVE_ROWS = "Flux<FileRef> removeRows(";

    /** The step removing the replaced rows once the upload is recorded. */
    private static final String REMOVE_UPLOAD = "removeUpload(";

    /** How the claim of an owner's current upload yields to a row already there. */
    private static final String CLAIM_CONFLICT = "ON CONFLICT (owner_id) DO NOTHING";

    /** The publication of the removal announcement. */
    private static final String ANNOUNCE_REMOVAL = "events.publishEvent(new AttachmentRemoved(";

    /** The header of the generated method detaching a file. */
    private static final String DETACH = "public Mono<Boolean> detach(";

    /** Where a failed upload takes back what it wrote. */
    private static final String UNDO_ON_FAILURE = ".onErrorResume(failure -> undo(log, failure))";

    @Test
    void shouldExamineTheUploadOnTheBoundedPoolBeforeWritingIt() {

        final String source = artworkService();

        assertThat(source).as("an inspector or a derivation would stall the event loop it ran on")
            .contains("Mono.fromCallable(() -> examine(upload))")
            .contains(BOUNDED_SUBSCRIBE)
            .contains("pngSignature.inspect(upload)")
            .contains("batch.take(artworkRenditionDerivation.derive(upload))")
            .contains("batch.releaseQuietly()");
    }

    @Test
    void shouldReleaseTheDerivedFilesOfAnUploadHoweverItsWriteEnds() {

        final String source = methodBody(artworkService(), WRITE);

        assertThat(source).contains(".doFinally(signal -> derived.forEach(DerivedFiles::releaseQuietly))");
    }

    @Test
    void shouldStreamStoredFileFromItsSourceInChunksInsteadOfReadingItWhole() {

        final String body = methodBody(artworkService(), "contentOf(final UploadedFile file)");

        assertThat(body).contains("Flux.<ByteBuffer, InputStream>generate(file::openStream")
            .contains("stream.close()")
            .contains(BOUNDED_SUBSCRIBE)
            .doesNotContain("readAllBytes");
    }

    @Test
    void shouldStoreTheObjectBeforeInsertingItsRow() {

        final String source = methodBody(artworkService(), WRITE);

        assertThat(source.indexOf(STORE)).isNotNegative().isLessThan(source.indexOf("template.insert("));
    }

    @Test
    void shouldRecordTheDerivedFilesAfterTheSourceRow() {

        final String source = methodBody(artworkService(), WRITE);

        assertThat(source.indexOf("log.row(fileId, row)")).as("the derived rows name the same owner and upload")
            .isLessThan(source.indexOf(".concatMap(file -> recordArtworkRendition(id, sourceId, log, file))"));
    }

    @Test
    void shouldKeepTheOriginalFailureWhenTheCleanupFails() {

        assertThat(artworkService()).contains("failure.addSuppressed(cleanup)").contains(".then(Mono.error(failure))");
    }

    @Test
    void shouldMakeUploadCurrentOnlyOnceItAndItsDerivedFilesAreRecorded() {

        final String source = methodBody(artworkService(), WRITE);

        assertThat(source.indexOf("promote(id, sourceId)")).as("a reader must see the old file or the new one")
            .isGreaterThan(source.lastIndexOf("recordArtworkRendition("))
            .isLessThan(source.indexOf(UNDO_ON_FAILURE));
        assertThat(source.indexOf(REMOVE_UPLOAD)).as("only the upload this one replaced goes, once this one is current")
            .isGreaterThan(source.indexOf(UNDO_ON_FAILURE));
    }

    @Test
    void shouldMoveCurrentUploadInOneTransaction() {

        final String promote = methodBody(artworkService(), "private Mono<UUID> promote(");

        assertThat(promote).contains(CLAIM_CONFLICT)
            .contains("FOR UPDATE")
            .contains(".filter(claimed -> claimed == 0L)")
            .contains(".as(transactions::transactional)");
    }

    // The slot is claimed by the database after the writes; losing it takes back what was written and completes
    // empty rather than failing.
    @Test
    void shouldAttachOnlyIntoAnEmptySlotAndTakeBackOtherwise() {

        assertThat(artworkService()).contains("attachIfEmpty(")
            .contains("claimIfEmpty(id, sourceId).filter(Boolean::booleanValue).map(claimed -> row)")
            .contains(".switchIfEmpty(Mono.defer(() -> takeBack(log))))")
            .contains(CLAIM_CONFLICT);
    }

    // Streamed uploads write through the same chain, so they are announced too.
    @Test
    void shouldAnnounceTheStoredFileAtTheEndOfTheWrite() {

        assertThat(audioService()).contains(".doOnNext(row -> events.publishEvent(new AttachmentStored(")
            .contains("id, sourceId, new StoredFile(fileId, filename, contentType, storedLength.getAsLong()))))");
    }

    // Announced only once the rows and the objects are gone: an error before then, or a file that is not there,
    // completes without it, and a replaced upload or an owner's erasure is announced elsewhere.
    @Test
    void shouldAnnounceTheRemovedFileOnceItsRowsAndObjectsAreGone() {

        final String source = artworkService();
        final String detach = methodBody(source, DETACH);

        assertThat(detach)
            .contains("Mono.fromRunnable(() -> events.publishEvent(new AttachmentRemoved(\"Track\", "
                + "\"artwork\", id, row.getSourceId(), new StoredFile(row.getId(), row.getFilename(), "
                + "row.getContentType(), row.getSize()), new FileRef(BUCKET, row.getStorageKey()))))")
            .contains(".defaultIfEmpty(false)");
        assertThat(detach.indexOf(ANNOUNCE_REMOVAL)).as("announced after the objects are deleted")
            .isGreaterThan(detach.indexOf("abandon(id, row).flatMap(this::deleteObjects)"))
            .isLessThan(detach.indexOf(".thenReturn(true)"));
        assertThat(detach.indexOf(ANNOUNCE_REMOVAL)).as("announced once")
            .isEqualTo(detach.lastIndexOf(ANNOUNCE_REMOVAL));
        assertThat(methodBody(source, "public Mono<List<FileRef>> detachAll(")).doesNotContain(ANNOUNCE_REMOVAL);
        assertThat(methodBody(source, "private Mono<List<FileRef>> abandon(")).doesNotContain(ANNOUNCE_REMOVAL);
        assertThat(methodBody(source, WRITE)).doesNotContain(ANNOUNCE_REMOVAL);
    }

    @Test
    void shouldStreamPlainUploadsWithoutExaminingThem() {

        assertThat(audioService()).contains("LongSupplier storedLength").doesNotContain("examine(");
    }

    @Test
    void shouldOmitTheRowRemovalHelperWhenNothingIsReplaced() {

        assertThat(audioService()).as("an uncalled private helper fails static analysis of the generated code")
            .doesNotContain(REMOVE_ROWS)
            .doesNotContain(REMOVE_UPLOAD)
            .doesNotContain("TransactionalOperator");
    }

    @Test
    void shouldDeclareTheRowRemovalHelperWhenReplacedRowsAreRemoved() {

        assertThat(artworkService()).contains(REMOVE_ROWS).contains(REMOVE_UPLOAD);
    }

    @Test
    void shouldHoldEveryCallerToDeclaredLimitsBeforeStoring() {

        // Server code attaching a file it received elsewhere never passes the upload endpoint's check; the
        // refusal is an error signal the write waits on, not a throw from the assembling call.
        assertThat(artworkService()).contains("return withinLimits(upload).then(")
            .contains("UPLOAD_LIMITS.rejectUnsupportedType(upload.contentType());")
            .contains("UPLOAD_LIMITS.rejectOversized(upload.size());");
        assertThat(audioService())
            .contains("Mono.fromRunnable(() -> UPLOAD_LIMITS.rejectUnsupportedType(contentType))");
    }

    private static String audioService() {

        return new ReactiveFileAttachmentsGenerator(ReactiveFileFixtures.config("TrackAudio", "audio"),
            ReactiveFileFixtures.audio()).generate().toString();
    }

    private static String artworkService() {

        return new ReactiveFileAttachmentsGenerator(ReactiveFileFixtures.config("TrackArtwork", "artwork"),
            ReactiveFileFixtures.artwork()).generate().toString();
    }

    // Scoped to one generated method: another method of the same class may make the same call first,
    // and a whole-file position would then compare two different methods.
    private static String methodBody(final String source, final String header) {

        final int start = source.indexOf(header);

        if (start < 0) {

            throw new IllegalArgumentException("The generated class declares no " + header);
        }
        return source.substring(start, source.indexOf(METHOD_END, start));
    }
}
