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
 * Unit tests for the blocking attachment service.
 *
 * <p>
 * The assertions pin the <em>order</em> of the writes {@code attach} and {@code detach} make, because
 * that order is what decides what survives a failure between them, and no compile error or green
 * request can reveal it: checks and derivations before any write, the object before its row, derived
 * files after the source row, replaced rows only once everything new is recorded, rows before objects
 * on removal.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class FileAttachmentsGeneratorTest {

    /** The statement storing the uploaded file. */
    private static final String STORE_SOURCE = "writes.store(fileStoragePort, BUCKET, upload)";

    /** The call storing and recording one derived file. */
    private static final String RECORD_DERIVED = "recordArtworkRendition(writes, id, sourceId, derived)";

    /** The statement deleting the objects whose rows were removed. */
    private static final String DELETE_OBJECTS = "abandon(id, removed).forEach(fileStoragePort::delete)";

    /** How a generated method ends: its closing brace at member indentation. */
    private static final String METHOD_END = "\n    }\n";

    /** The release of a file's dedupe reference. */
    private static final String RELEASES_REFERENCE = "if (blobs.release(file.getContentHash()))";

    /** The storage port the service deletes objects through. */
    private static final String STORAGE_PORT = "fileStoragePort";

    /** The header of the generated method detaching a file. */
    private static final String DETACH = "public boolean detach(";

    /** The header of the generated method removing a file's rows and naming its objects. */
    private static final String ABANDON = "private List<FileRef> abandon(";

    /** The header of the generated method detaching every file of an owner. */
    private static final String DETACH_ALL = "public List<FileRef> detachAll(";

    /** The statement removing the detached file's row. */
    private static final String ROW_DELETED = "fileRepository.delete(file)";

    /** The call storing an upload as an object of its own. */
    private static final String STORE_CALL = "writes.store(";

    /** The header of the generated method storing an upload of the track's audio. */
    private static final String AUDIO_ATTACH = "public TrackAudioFileEntity attach(";

    /** The header of the generated method storing an upload. */
    private static final String ATTACH = "public TrackArtworkFileEntity attach(";

    @Test
    void shouldInspectAndDeriveBeforeAnythingIsWritten() {

        final String source = methodBody(service(), ATTACH);

        assertThat(source.indexOf("pngSignature.inspect(upload)"))
            .as("a refusal must leave nothing behind, so every read of the bytes precedes the first write")
            .isLessThan(source.indexOf("artworkRenditionDerivation.derive(upload)"))
            .isLessThan(source.indexOf(STORE_SOURCE));
    }

    @Test
    void shouldStoreTheObjectBeforeRecordingItsRow() {

        final String source = methodBody(service(), ATTACH);

        assertThat(source.indexOf(STORE_SOURCE)).isNotNegative().isLessThan(source.indexOf("fileRepository.save("));
    }

    @Test
    void shouldRecordTheDerivedFilesAfterTheSourceRow() {

        final String source = methodBody(service(), ATTACH);

        assertThat(source.indexOf("metadata = writes.record(")).as("the derived rows name the same owner and upload")
            .isLessThan(source.indexOf(RECORD_DERIVED));
    }

    @Test
    void shouldTakeBackEveryWriteWithoutHidingWhyTheUploadFailed() {

        assertThat(service()).contains("for (final Runnable step: writes.undoSteps())")
            .contains("exception.addSuppressed(ignored)")
            .contains("throw exception");
    }

    @Test
    void shouldMakeUploadCurrentOnlyOnceItAndItsDerivedFilesAreRecorded() {

        final String source = methodBody(service(), ATTACH);

        assertThat(source.indexOf("previous = fileRepository.promote(id, sourceId)"))
            .as("a reader must see the old file or the new one, never neither")
            .isGreaterThan(source.lastIndexOf(RECORD_DERIVED))
            .isLessThan(source.indexOf("catch (final RuntimeException exception)"));
    }

    // Filling an empty attachment is decided by the database's claim after the writes, never by a read before
    // them, and an upload that finds the slot taken takes back what it wrote.
    @Test
    void shouldAttachOnlyIntoAnEmptySlotAndTakeBackOtherwise() {

        final String body = methodBody(service(), "public Optional<TrackArtworkFileEntity> attachIfEmpty(");

        assertThat(body).contains("claimed = fileRepository.claimIfEmpty(id, sourceId)")
            .contains("writes.undoSteps().forEach(Runnable::run)")
            .contains("return Optional.empty()")
            .contains("return Optional.of(metadata)")
            .doesNotContain("promote(");
    }

    // The announcement goes out once the file is recorded and current, and its replaced upload removed, so a
    // reaction never starts from a file that is not there.
    @Test
    void shouldAnnounceTheStoredFileOnceItIsCurrent() {

        final String body = methodBody(service(), ATTACH);

        assertThat(body).contains("events.publishEvent(new AttachmentStored(\"Track\", \"artwork\", id, sourceId, "
            + "new StoredFile(metadata.getId(), upload.filename(), upload.contentType(), upload.size())))");
        assertThat(body.indexOf("events.publishEvent")).as("announced after the replaced upload is removed")
            .isGreaterThan(body.indexOf("previous.ifPresent"));
    }

    @Test
    void shouldRemoveOnlyTheUploadTheNewOneReplaced() {

        final String source = service();

        assertThat(methodBody(source, ATTACH))
            .as("an upload still being written is never removed: only the one this upload replaced")
            .contains("previous.ifPresent(replaced -> removeUpload(id, replaced).forEach(fileStoragePort::delete))");
        assertThat(methodBody(source, "private List<FileRef> removeUpload("))
            .contains("fileRepository.findByOwnerIdAndSourceId(id, sourceId)")
            .contains("artworkRenditionRepository.findByOwnerIdAndSourceId(id, sourceId)");
    }

    @Test
    void shouldRemoveTheDerivedFilesWithTheirSource() {

        final String abandon = methodBody(service(), ABANDON);

        assertThat(abandon.indexOf(ROW_DELETED))
            .as("rows first: a failure after them orphans collectable objects, never a row whose download fails")
            .isLessThan(abandon.indexOf("artworkRenditionRepository.findByOwnerIdAndSourceId(id, file.getSourceId())"));
        assertThat(abandon).as("removing the current upload leaves the owner with none, not a dangling pointer")
            .contains("fileRepository.releaseCurrent(id, file.getSourceId())")
            .doesNotContain(STORAGE_PORT);
        assertThat(methodBody(service(), DETACH)).as("objects go once every row is gone").contains(DELETE_OBJECTS);
    }

    // An owner's erasure removes the rows inside its transaction and deletes the objects only after it commits,
    // so the service hands the objects back instead of deleting them.
    @Test
    void shouldRemoveEveryFileOfAnOwnerAndHandTheObjectsBack() {

        final String detachAll = methodBody(service(), DETACH_ALL);

        assertThat(detachAll)
            .contains("for (final TrackArtworkFileEntity file: fileRepository.findByOwnerIdOrderByFilenameAsc(id))")
            .contains("abandoned.addAll(abandon(id, file))")
            .contains("return abandoned")
            .doesNotContain(STORAGE_PORT);
    }

    @Test
    void shouldHandBackOnlyUnsharedObjectsWhenErasingDeduplicatedAttachment() {

        assertThat(methodBody(dedupingService(), DETACH_ALL)).contains("abandon(id, file)");
        assertThat(methodBody(dedupingService(), ABANDON)).contains(RELEASES_REFERENCE);
    }

    @Test
    void shouldHoldEveryCallerToDeclaredLimitsBeforeStoring() {

        final String source = service();

        // Server code attaching a file it received elsewhere never passes the upload endpoint's check.
        final int sizeChecked = source.indexOf("UPLOAD_LIMITS.rejectOversized(upload.size())");

        assertThat(source.indexOf("UPLOAD_LIMITS.rejectUnsupportedType(upload.contentType())")).isNotNegative()
            .isLessThan(sizeChecked);
        assertThat(sizeChecked).isLessThan(source.indexOf(STORE_CALL));
    }

    @Test
    void shouldStoreByContentAndRecordTheChecksumWhenTheAttachmentDeduplicates() {

        final String attach = methodBody(dedupingService(), AUDIO_ATTACH);

        assertThat(attach)
            .contains(
                "final StoredContent stored = writes.storeDeduplicated(fileStoragePort, BUCKET, " + "upload, blobs)")
            .contains("stored.key(), upload.filename(), upload.contentType(), upload.size(), stored.checksum())")
            .doesNotContain(STORE_CALL);
    }

    @Test
    void shouldBuildTheLedgerOverItsTableWhenTheAttachmentDeduplicates() {

        assertThat(dedupingService()).contains("BLOB_TABLE = \"track_audio_file_blob\"")
            .contains("this.blobs = new JdbcContentBlobs(jdbc, BLOB_TABLE)");
    }

    @Test
    void shouldDeleteTheObjectOnlyWhenNoOtherFileSharesItOnDetach() {

        final String detach = methodBody(dedupingService(), ABANDON);

        assertThat(detach).contains(RELEASES_REFERENCE)
            .contains("abandoned.add(new FileRef(BUCKET, file.getStorageKey()))");
        assertThat(detach.indexOf(ROW_DELETED)).as("the row goes before its reference")
            .isLessThan(detach.indexOf("blobs.release("));
    }

    @Test
    void shouldAnnounceTheChecksumOfTheStoredFile() {

        assertThat(methodBody(dedupingService(), AUDIO_ATTACH))
            .contains("new StoredFile(metadata.getId(), upload.filename(), upload.contentType(), upload.size(), "
                + "metadata.getContentHash())");
    }

    @Test
    void shouldNotTouchTheLedgerWhenTheAttachmentDoesNotDeduplicate() {

        assertThat(service()).doesNotContain("blobs").doesNotContain("storeDeduplicated").doesNotContain("JdbcContent");
    }

    private static String dedupingService() {

        return new FileAttachmentsGenerator(FileGeneratorFixtures.config("TrackAudio", "audio", "track_audio"),
            FileGeneratorFixtures.audio()).generate().toString();
    }

    private static String service() {

        return new FileAttachmentsGenerator(FileGeneratorFixtures.config("TrackArtwork", "artwork", "track_artwork"),
            FileGeneratorFixtures.artwork()).generate().toString();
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
