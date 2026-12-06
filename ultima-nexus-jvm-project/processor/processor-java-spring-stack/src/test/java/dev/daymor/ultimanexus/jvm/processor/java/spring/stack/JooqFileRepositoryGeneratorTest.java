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
import java.util.UUID;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.TypeName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.java.spring.file.AttachmentShape;
import dev.daymor.ultimanexus.jvm.processor.java.spring.file.AttachmentShape.Origin;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for the jOOQ implementation of the file-metadata repository.
 *
 * <p>
 * This backend has no example project — no entity anywhere pairs
 * {@code @PersistJooq} with {@code @StoreFile} — so the emitted source is the
 * only place its query shape can be checked. The assertions therefore pin the
 * SQL the implementation builds, not merely that it compiles.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class JooqFileRepositoryGeneratorTest {

    /** The entity package. */
    private static final String PACKAGE_NAME = "com.example.music";

    /** The owning entity's simple name. */
    private static final String ENTITY_NAME = "Track";

    /** The attachment service the shapes name. */
    private static final ClassName ATTACHMENTS = ClassName.get(PACKAGE_NAME, ENTITY_NAME + "FileAttachments");

    /** The package holding the generated jOOQ {@code Tables} class. */
    private static final String TABLES_PACKAGE = "com.example.jooq";

    /** The processor name written to {@code @Generated}. */
    private static final String PROCESSOR = "test.Processor";

    /** The generated table constant the queries address. */
    private static final String TABLE = "TRACK_FILE";

    @Test
    void shouldImplementEveryMethodTheRepositoryInterfaceDeclares() {

        final String source = generate();

        assertThat(source).contains("save(")
            .contains("findByOwnerIdAndId(")
            .contains("findByOwnerIdOrderByFilenameAsc(")
            .contains("public int deleteRowById(");
    }

    @Test
    void shouldCountTheRowsItRemovedToTolerateOneMissing() {

        assertThat(generate())
            .contains("return dsl.deleteFrom(Tables." + TABLE + ").where(Tables." + TABLE + ".ID.eq(id)).execute()");
    }

    @Test
    void shouldScopeTheListingToTheOwnerAndOrderItByFilename() {

        final String source = generate();

        assertThat(source).as("the listing must filter by owner and sort stably")
            .contains("selectFrom(Tables." + TABLE + ")")
            .contains("Tables." + TABLE + ".OWNER_ID.eq(ownerId)")
            .contains(".orderBy(Tables." + TABLE + ".FILENAME)")
            .contains(".fetchInto(TrackFileEntity.class)");
    }

    @Test
    void shouldReturnEveryRowRatherThanOne() {

        final String source = generate();

        assertThat(source).as("a listing answers every row, so it cannot be an Optional")
            .contains("public List<TrackFileEntity> findByOwnerIdOrderByFilenameAsc(");
    }

    @Test
    void shouldRecordTheChecksumWhenTheAttachmentDeduplicates() {

        // Act
        final String source = generate(new AttachmentShape(false, Origin.UPLOADED, List.of(), List.of(), ATTACHMENTS,
            new AttachmentShape.Tables("", "track_file_blob"), List.of()));

        // Assert
        assertThat(source).contains(".set(Tables." + TABLE + ".CONTENT_HASH, entity.getContentHash())")
            .contains("entity.getSize(), entity.getContentHash())");
    }

    @Test
    void shouldRecordNoChecksumWhenTheAttachmentDoesNotDeduplicate() {

        assertThat(generate()).doesNotContain("CONTENT_HASH");
    }

    @Test
    void shouldDecideCurrentUploadInTheDatabaseWhenAttachmentHoldsOneFile() {

        // Act
        final String source = generate(
            new AttachmentShape(true, Origin.UPLOADED, List.of(), List.of(), ATTACHMENTS, "track_current", List.of()));

        // Assert
        assertThat(source).contains(".onConflictDoNothing()")
            .contains(".forUpdate()")
            .contains(".join(Tables.TRACK_CURRENT)")
            .contains("public int releaseCurrent(")
            .contains("public Optional<UUID> findCurrentSourceId(");
    }

    @Test
    void shouldKeepEveryUploadWhenAttachmentHoldsManyFiles() {

        // Act
        final String source = generate();

        // Assert
        assertThat(source).doesNotContain("CURRENT").doesNotContain("forUpdate");
    }

    private static String generate() {

        return generate(AttachmentShape.plain(ATTACHMENTS));
    }

    private static String generate(final AttachmentShape shape) {

        final ClassName fileEntity = ClassName.get(PACKAGE_NAME, ENTITY_NAME + "FileEntity");
        final ClassName repository = ClassName.get(PACKAGE_NAME, ENTITY_NAME + "FileRepository");
        return new JooqFileRepositoryGenerator(ENTITY_NAME, repository, fileEntity, TypeName.get(UUID.class),
            TABLES_PACKAGE, PROCESSOR, shape).generate().toString();
    }
}
