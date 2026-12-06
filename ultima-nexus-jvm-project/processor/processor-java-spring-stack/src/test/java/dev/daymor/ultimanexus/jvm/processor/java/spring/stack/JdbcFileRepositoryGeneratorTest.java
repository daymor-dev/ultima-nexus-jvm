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

import java.io.IOException;
import java.net.URI;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import javax.tools.Diagnostic;
import javax.tools.DiagnosticCollector;
import javax.tools.JavaCompiler;
import javax.tools.JavaFileObject;
import javax.tools.SimpleJavaFileObject;
import javax.tools.ToolProvider;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.TypeName;
import com.sun.source.util.JavacTask;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.java.spring.file.AttachmentShape;
import dev.daymor.ultimanexus.jvm.processor.java.spring.file.AttachmentShape.Origin;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for the Spring Data JDBC implementation of the file-metadata repository: it names the SQL it runs and no
 * JPA type, so an entity kept by Spring Data JDBC and carrying {@code @StoreFile} compiles with no JPA on the
 * classpath.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@DisplayName("JdbcFileRepositoryGenerator")
class JdbcFileRepositoryGeneratorTest {

    /** The entity package. */
    private static final String PACKAGE_NAME = "com.example.music";

    /** The owning entity's simple name. */
    private static final String ENTITY_NAME = "Track";

    /** The attachment service the shapes name. */
    private static final ClassName ATTACHMENTS = ClassName.get(PACKAGE_NAME, ENTITY_NAME + "FileAttachments");

    /** The processor name written to {@code @Generated}. */
    private static final String PROCESSOR = "test.Processor";

    /** The column holding a deduplicated file's checksum. */
    private static final String HASH_COLUMN = "content_hash";

    /** The statement fragment locking the owner's current-upload row. */
    private static final String ROW_LOCK = "FOR UPDATE";

    /** The file table. */
    private static final String FILE_TABLE = "track_file";

    /** The ledger table of shared objects. */
    private static final String BLOB_TABLE = "track_file_blob";

    /** The current-upload table. */
    private static final String CURRENT_TABLE = "track_current";

    @Test
    @DisplayName("should implement every method the repository interface declares")
    void shouldImplementEveryMethodTheRepositoryInterfaceDeclares() {

        assertThat(generate(AttachmentShape.plain(ATTACHMENTS))).contains("public TrackFileEntity save(")
            .contains("public Optional<TrackFileEntity> findByOwnerIdAndId(")
            .contains("public List<TrackFileEntity> findByOwnerIdOrderByFilenameAsc(")
            .contains("public int deleteRowById(");
    }

    @Test
    @DisplayName("should scope the reads to the owner and order the listing by filename")
    void shouldScopeTheReadsToTheOwnerAndOrderTheListingByFilename() {

        assertThat(generate(AttachmentShape.plain(ATTACHMENTS))).contains("WHERE owner_id = :ownerId AND id = :id")
            .contains("WHERE owner_id = :ownerId ORDER BY filename")
            .contains("DELETE FROM " + FILE_TABLE + " WHERE id = :id");
    }

    @Test
    @DisplayName("should reference no JPA, Hibernate or Spring Data JPA type")
    void shouldReferenceNoJpaType() {

        final String source = generate(shapeKeepingCurrent());

        assertThat(source).doesNotContain("jakarta.persistence")
            .doesNotContain("org.hibernate")
            .doesNotContain("org.springframework.data.jpa")
            .contains("org.springframework.jdbc.core.simple.JdbcClient");
    }

    @Test
    @DisplayName("should record the checksum only when the attachment deduplicates")
    void shouldRecordTheChecksumOnlyWhenTheAttachmentDeduplicates() {

        final String deduplicated = generate(new AttachmentShape(false, Origin.UPLOADED, List.of(), List.of(),
            ATTACHMENTS, new AttachmentShape.Tables("", BLOB_TABLE), List.of()));

        assertThat(deduplicated).contains(HASH_COLUMN).contains(":contentHash").contains("entity.getContentHash()");
        assertThat(generate(AttachmentShape.plain(ATTACHMENTS))).doesNotContain(HASH_COLUMN);
    }

    @Test
    @DisplayName("should decide the current upload in the database when the attachment holds one file")
    void shouldDecideTheCurrentUploadInTheDatabase() {

        final String source = generate(shapeKeepingCurrent());

        assertThat(source).contains("ON CONFLICT (owner_id) DO NOTHING")
            .contains(ROW_LOCK)
            .contains("JOIN " + CURRENT_TABLE)
            .contains("public int claimCurrent(")
            .contains("public int releaseCurrent(")
            .contains("public Optional<UUID> lockCurrent(")
            .contains("public Optional<UUID> findCurrentSourceId(");
    }

    @Test
    @DisplayName("should keep every upload when the attachment holds many files")
    void shouldKeepEveryUploadWhenTheAttachmentHoldsManyFiles() {

        assertThat(generate(AttachmentShape.plain(ATTACHMENTS))).doesNotContain(CURRENT_TABLE).doesNotContain(ROW_LOCK);
    }

    @Test
    @DisplayName("should emit source javac parses without a syntax error, for every shape")
    void shouldEmitSourceJavacParses() throws IOException {

        final AttachmentShape deduplicated = new AttachmentShape(false, Origin.UPLOADED, List.of(), List.of(),
            ATTACHMENTS, new AttachmentShape.Tables("", BLOB_TABLE), List.of());

        for (final AttachmentShape shape: List.of(AttachmentShape.plain(ATTACHMENTS), deduplicated,
            shapeKeepingCurrent())) {

            assertThat(syntaxErrors(generate(shape))).as("syntax errors of the generated repository").isEmpty();
        }
    }

    private static List<String> syntaxErrors(final String source) throws IOException {

        final JavaCompiler compiler = ToolProvider.getSystemJavaCompiler();
        final DiagnosticCollector<JavaFileObject> diagnostics = new DiagnosticCollector<>();
        final JavaFileObject file = new SimpleJavaFileObject(URI.create("string:///TrackFileRepositoryImpl.java"),
            JavaFileObject.Kind.SOURCE) {

            @Override
            public CharSequence getCharContent(final boolean ignoreEncodingErrors) {

                return source;
            }
        };
        final JavacTask task
            = (JavacTask) compiler.getTask(null, null, diagnostics, List.of("-proc:none"), null, List.of(file));
        task.parse();

        final List<String> errors = new ArrayList<>();

        for (final Diagnostic<? extends JavaFileObject> diagnostic: diagnostics.getDiagnostics()) {

            if (diagnostic.getKind() == Diagnostic.Kind.ERROR) {

                errors.add(diagnostic.getLineNumber() + ": " + diagnostic.getMessage(null));
            }
        }
        return errors;
    }

    private static AttachmentShape shapeKeepingCurrent() {

        return new AttachmentShape(true, Origin.UPLOADED, List.of(), List.of(), ATTACHMENTS, CURRENT_TABLE, List.of());
    }

    private static String generate(final AttachmentShape shape) {

        final ClassName fileEntity = ClassName.get(PACKAGE_NAME, ENTITY_NAME + "FileEntity");
        final ClassName repository = ClassName.get(PACKAGE_NAME, ENTITY_NAME + "FileRepository");
        return new JdbcFileRepositoryGenerator(new JdbcFileRepositoryGenerator.Tables(FILE_TABLE, shape.currentTable()),
            repository, fileEntity, TypeName.get(UUID.class), PROCESSOR, shape).generate().toString();
    }
}
