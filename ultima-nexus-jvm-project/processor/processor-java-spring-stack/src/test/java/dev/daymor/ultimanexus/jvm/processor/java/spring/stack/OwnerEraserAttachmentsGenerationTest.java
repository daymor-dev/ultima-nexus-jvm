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

import java.util.ArrayList;
import java.util.List;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.JavaFile;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.annotation.FileDisposition;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.OutputAdapterKind;
import dev.daymor.ultimanexus.jvm.processor.common.storefile.AttachmentRole;
import dev.daymor.ultimanexus.jvm.processor.common.storefile.StoreFileConfig;
import dev.daymor.ultimanexus.jvm.processor.common.storefile.StoreFileConfigs;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tests that the {@code {Entity}OwnerEraser} of an entity with {@code @StoreFile} attachments removes the files
 * with the rows, per store.
 *
 * <p>
 * The files go first, while the owner's rows still name them; the objects they leave unused are scheduled for
 * deletion after the transaction commits, so a rolled-back erasure loses neither rows nor objects.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class OwnerEraserAttachmentsGenerationTest {

    /** Where the jOOQ code generator's tables live in the fixtures. */
    private static final ClassName TABLES = ClassName.get("com.example.jooq", "Tables");

    /** The field holding the audio attachment's service. */
    private static final String AUDIO_FIELD = "private final AccountAudioFileAttachments accountAudioFileAttachments;";

    /** The statement collecting the audio files' unused objects. */
    private static final String ADDS_AUDIO = "abandoned.addAll(accountAudioFileAttachments.detachAll(id))";

    /** The call removing an owner row's files. */
    private static final String DETACH = "detachAll(id)";

    /** The statement scheduling the unused objects' deletion. */
    private static final String SCHEDULES_REMOVAL = "AfterCommitFileRemoval.schedule(fileStoragePort, abandoned)";

    /** The call erasing the JPA rows. */
    private static final String JPA_ERASE = "JpaOwnerErasure.erase(";

    /** The cover attachment, which has a rendition derived from it. */
    private static final String COVER = "cover";

    @Test
    void shouldRemoveTheFilesBeforeErasingTheRowsOnJpa() {

        final String source = emittedWithFiles(OutputAdapterKind.JPA);

        assertThat(source).contains("private final FileStoragePort fileStoragePort;")
            .contains(AUDIO_FIELD)
            .contains("private final AccountCoverFileAttachments accountCoverFileAttachments;")
            .contains("JpaOwnerErasure.ownedIds(manager, AccountEntity.class, UUID.class,")
            .contains(ADDS_AUDIO)
            .contains("abandoned.addAll(accountCoverFileAttachments.detachAll(id))")
            .doesNotContain("CoverRendition");
        assertThat(source.indexOf(DETACH)).as("the files go while the rows still name them")
            .isLessThan(source.indexOf(JPA_ERASE));
        assertThat(source.indexOf(JPA_ERASE)).as("objects are deleted after the commit, so a rollback loses none")
            .isLessThan(source.indexOf(SCHEDULES_REMOVAL));
        assertThat(source).contains("return erased");
    }

    @Test
    void shouldRemoveTheFilesBeforeErasingTheRowsOnJooq() {

        final String source = emittedWithFiles(OutputAdapterKind.JOOQ);

        assertThat(source).contains("final Condition owned = JooqOwnedRows.scoped(Tables.ACCOUNT.OWNER,")
            .contains("OwnershipScope.ownedOnly(owner))")
            .contains("for (final UUID id: JooqOwnedRows.ids(dsl, Tables.ACCOUNT, Tables.ACCOUNT.ID, owned))")
            .contains(ADDS_AUDIO)
            .contains("final long erased = JooqOwnedRows.erase(dsl, Tables.ACCOUNT, owned)")
            .contains(SCHEDULES_REMOVAL);
        assertThat(source.indexOf(DETACH)).isLessThan(source.indexOf("JooqOwnedRows.erase("));
    }

    @Test
    void shouldRemoveTheFilesBeforeErasingTheRowsOnJdbc() {

        final String source = emittedWithFiles(OutputAdapterKind.JDBC);

        assertThat(source).contains("for (final UUID id: rows.ownedIds(owner, UUID.class))")
            .contains(ADDS_AUDIO)
            .contains("final long erased = rows.eraseOwnedBy(owner)")
            .contains(SCHEDULES_REMOVAL);
    }

    @Test
    void shouldRemoveTheFilesBeforeErasingTheRowsOnR2dbc() {

        final String source = emittedWithFiles(OutputAdapterKind.R2DBC);

        assertThat(source).contains("private final ReactiveFileStoragePort fileStoragePort;")
            .contains(AUDIO_FIELD)
            .contains("R2dbcFileErasure.erase(fileStoragePort,")
            .contains("R2dbcOwnerErasure.ownedIds(template, AccountEntity.class, UUID.class,")
            .contains("List.of(accountAudioFileAttachments::detachAll, accountCoverFileAttachments::detachAll)")
            .contains("R2dbcOwnerErasure.erase(template, AccountEntity.class,");
    }

    @Test
    void shouldLeaveTheEraserAloneWhenTheEntityHasNoAttachments() {

        for (final OutputAdapterKind store: List.of(OutputAdapterKind.JPA, OutputAdapterKind.JOOQ,
            OutputAdapterKind.JDBC, OutputAdapterKind.R2DBC)) {

            assertThat(emitted(store)).doesNotContain("FileStoragePort")
                .doesNotContain("FileAttachments")
                .doesNotContain("AfterCommitFileRemoval")
                .doesNotContain("R2dbcFileErasure");
        }
    }

    private static String emittedWithFiles(final OutputAdapterKind store) {

        return emitted(OwnershipAdapterFixtures.ownedMetadata(store), withFiles());
    }

    private static String emitted(final OutputAdapterKind store) {

        return emitted(OwnershipAdapterFixtures.ownedMetadata(store), StoreFileConfigs.none());
    }

    private static String emitted(final EntityMetadata metadata, final StoreFileConfigs attachments) {

        final List<JavaFile> sink = new ArrayList<>();

        OwnerEraserGenerator.appendTo(sink, metadata, OwnershipAdapterFixtures.PROCESSOR_NAME, TABLES, attachments);

        return sink.getFirst().toString();
    }

    // An uploaded audio attachment and a cover with a rendition derived from it: only the uploaded ones have a
    // service to call, the derived files go with their source.
    private static StoreFileConfigs withFiles() {

        final StoreFileConfig audio = new StoreFileConfig(true, "audio", "", "", List.of(), FileDisposition.AUTO);
        final StoreFileConfig cover = new StoreFileConfig(true, COVER, "", "", List.of(), FileDisposition.AUTO);
        final StoreFileConfig rendition = new StoreFileConfig(true, "coverRendition", "", "", List.of(),
            FileDisposition.AUTO, AttachmentRole.derived(COVER, "com.example.CoverRenditions"));

        return new StoreFileConfigs(List.of(audio, cover, rendition));
    }
}
