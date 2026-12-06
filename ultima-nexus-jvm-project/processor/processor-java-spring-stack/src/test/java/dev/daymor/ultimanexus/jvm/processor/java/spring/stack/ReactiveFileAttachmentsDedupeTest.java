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

import java.util.List;

import com.squareup.javapoet.ClassName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.java.spring.file.AttachmentShape;
import dev.daymor.ultimanexus.jvm.processor.java.spring.file.AttachmentShape.Origin;
import dev.daymor.ultimanexus.jvm.processor.java.spring.file.AttachmentShape.Tables;
import dev.daymor.ultimanexus.jvm.processor.java.spring.file.AttachmentShape.Tenancy;
import dev.daymor.ultimanexus.jvm.processor.java.spring.file.FileControllerGeneratorConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for the reactive attachment service of an attachment declaring {@code dedupe = Dedupe.CHECKSUM}: the
 * upload is hashed while it streams, the ledger settles which object holds the content, and every removal gives its
 * reference back, for the ledger of an entity no tenant owns and for the tenant's own.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ReactiveFileAttachmentsDedupeTest {

    /** The ledger table of the probe attachment. */
    private static final String LEDGER = "track_audio_file_blob";

    /** The statement hashing the bytes of a write. */
    private static final String HASHING = "final HashedContent hashed = HashedContent.of(content);";

    @Test
    void shouldHashTheStreamAndSettleTheLedgerBeforeRecordingTheRow() {

        final String service = service(Tenancy.NONE);

        assertThat(service)
            .contains(HASHING, "BLOB_TABLE = \"" + LEDGER + "\"", "private final R2dbcContentBlobs blobs;")
            .contains("hashed.content()")
            .contains(".then(Mono.defer(() -> blobs.claim(hashed.checksum(), key)))")
            .contains("claim.storageKey()", "hashed.checksum()))")
            .contains("claim.created() ? Mono.<Void>empty() : ReactorFlow.toFlux(fileStoragePort.delete(candidate))");
        assertThat(service.indexOf("blobs.claim(")).isLessThan(service.indexOf("template.insert("));
    }

    @Test
    void shouldAnnounceTheChecksumOfTheStoredFile() {

        assertThat(service(Tenancy.NONE)).contains("storedLength.getAsLong(), row.getContentHash()");
    }

    @Test
    void shouldHandTheClaimedObjectToTheUndoAndGiveItsReferenceBack() {

        final String service = service(Tenancy.NONE);

        assertThat(service).contains("log.hold(hashed.checksum(), new FileRef(BUCKET, claim.storageKey()), candidate)")
            .contains("log.references()")
            .contains("blobs.release(held.checksum())");
    }

    @Test
    void shouldFreeTheObjectOfRemovedFileOnlyWhenItsLastReferenceGoes() {

        final String service = service(Tenancy.NONE);

        assertThat(service).contains("private Flux<FileRef> sharedObject(final TrackAudioFileEntity row)")
            .contains("blobs.release(row.getContentHash()).filter(Boolean::booleanValue).map(last -> object)")
            .contains("if (row.getContentHash() == null)")
            .contains("new FileRef(BUCKET, row.getStorageKey()))");
        assertThat(service).contains("Flux.concat(sharedObject(row)");
    }

    @Test
    void shouldBuildTheLedgerOverTheClientWithNoTenantForAnEntityNoTenantOwns() {

        assertThat(service(Tenancy.NONE))
            .contains("this.blobs = new R2dbcContentBlobs(template.getDatabaseClient(), BLOB_TABLE)")
            .doesNotContain("R2dbcContentBlobs.rowLevel")
            .doesNotContain("schemaPerTenant");
    }

    @Test
    void shouldKeepTheLedgerOfRowLevelTenantItsOwnOverTheTenantSeam() {

        final String service = service(Tenancy.ROW_LEVEL);

        assertThat(service)
            .contains("this.blobs = R2dbcContentBlobs.rowLevel(template.getDatabaseClient(), BLOB_TABLE, tenancy);");
        assertThat(service.indexOf("this.tenancy =")).isLessThan(service.indexOf("this.blobs ="));
    }

    @Test
    void shouldKeepTheLedgerOfSchemaTenantInItsOwnSchema() {

        assertThat(service(Tenancy.SCHEMA)).contains(
            "this.blobs = R2dbcContentBlobs.schemaPerTenant(template.getDatabaseClient(), BLOB_TABLE, tenancy);");
    }

    @Test
    void shouldStoreEveryUploadAsObjectOfItsOwnWhenTheAttachmentDoesNotDeduplicate() {

        final String service
            = new ReactiveFileAttachmentsGenerator(config(), ReactiveFileFixtures.audio()).generate().toString();

        assertThat(service).doesNotContain("blobs")
            .doesNotContain("HashedContent")
            .doesNotContain("sharedObject")
            .doesNotContain("log.hold");
    }

    @Test
    void shouldListTheChecksumOfEachFile() {

        final String controller
            = new ReactiveFileSubResourceControllerGenerator(config(), shape(Tenancy.NONE)).generate().toString();

        assertThat(controller).contains("row.getSize(), row.getContentHash())");
    }

    @Test
    void shouldGenerateTheOwnRowsRemovalOnlyForAttachmentKeepingOneFile() {

        final ClassName attachments = attachmentsType();
        final Tables tables = new Tables("track_audio_current", LEDGER, Tenancy.NONE);
        final String one = new ReactiveFileAttachmentsGenerator(config(),
            new AttachmentShape(true, Origin.UPLOADED, List.of(), List.of(), attachments, tables, List.of())).generate()
            .toString();

        assertThat(one).contains("removeOwnRows(recorded)").contains("private Flux<FileRef> removeOwnRows(");
        assertThat(service(Tenancy.NONE)).as("an uncalled private method is dead code").doesNotContain("removeOwnRows");
    }

    private static String service(final Tenancy tenancy) {

        return new ReactiveFileAttachmentsGenerator(config(), shape(tenancy)).generate().toString();
    }

    private static FileControllerGeneratorConfig config() {

        return ReactiveFileFixtures.config("TrackAudio", "audio");
    }

    private static AttachmentShape shape(final Tenancy tenancy) {

        return new AttachmentShape(false, Origin.UPLOADED, List.of(), List.of(), attachmentsType(),
            new Tables("", LEDGER, tenancy), List.of());
    }

    private static ClassName attachmentsType() {

        return ClassName.get("com.example", "TrackAudioFileAttachments");
    }
}
