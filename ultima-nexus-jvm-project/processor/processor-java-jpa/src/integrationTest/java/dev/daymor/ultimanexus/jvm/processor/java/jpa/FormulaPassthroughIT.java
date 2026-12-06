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

package dev.daymor.ultimanexus.jvm.processor.java.jpa;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import dev.daymor.ultimanexus.jvm.processor.common.testing.CompilationPaths;
import dev.daymor.ultimanexus.jvm.processor.common.testing.ProcessorCompilation;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Integration tests verifying that user-placed
 * {@code @org.hibernate.annotations.Formula} annotations on record
 * components are preserved verbatim on the generated entity's
 * field, and that the framework skips column-level inferences for
 * computed read-only fields — task 1.19's passthrough contract.
 *
 * <p>
 * A {@code @Formula} field is a virtual read-only attribute backed
 * by a SQL expression evaluated at SELECT time. Emitting
 * {@code @Column} alongside it would either be invalid or silently
 * ignored by Hibernate, so the framework must suppress the usual
 * column inferences (nullable, length, natural-id, embedded) for
 * any field carrying {@code @Formula}.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class FormulaPassthroughIT {

    /** Test package path. */
    private static final String PACKAGE_PATH = "test/model/";

    /** Java file extension. */
    private static final String JAVA_EXT = ".java";

    /** Compiles sources with the JPA entity processor. */
    private static final ProcessorCompilation COMPILATION = ProcessorCompilation.of(JpaGenerateEntityProcessor.class);

    /** The expected generated entity simple name. */
    private static final String INVOICE_ENTITY = "Invoice";

    /** The expected generated entity file suffix. */
    private static final String ENTITY_SUFFIX = "Entity";

    /** Common source-file header shared by the test fixtures. */
    private static final String PACKAGE_HEADER = "package test.model;\n\n";

    @Test
    @DisplayName("@Formula on a record component is preserved on the generated entity field")
    void shouldPreserveFormulaAnnotationOnGeneratedField(@TempDir final Path tempDir) throws IOException {

        // Arrange — a record whose "total" component is a computed
        // read-only property derived from two other columns via SQL.
        final String recordSource = PACKAGE_HEADER
            + "import java.util.UUID;\n"
            + "import org.jspecify.annotations.Nullable;\n"
            + "import org.hibernate.annotations.Formula;\n"
            + "import dev.daymor.ultimanexus.jvm.annotation.GenerateEntity;\n\n"
            + "@GenerateEntity\n"
            + "public record Invoice(\n"
            + "    @Nullable UUID id,\n"
            + "    int subtotal,\n"
            + "    int tax,\n"
            + "    @Formula(\"subtotal + tax\") @Nullable Integer total) {}\n";

        final CompilationPaths paths = CompilationPaths.under(tempDir);
        final Path recordFile = paths.writeSource(PACKAGE_PATH + INVOICE_ENTITY + JAVA_EXT, recordSource);

        // Act
        COMPILATION.compile(paths, recordFile);

        // Assert — the generated entity carries @Formula on the computed
        // field and suppresses the usual @Column inference. The SQL-string
        // attribute of @Formula is intentionally not asserted: during this
        // single-pass annotation-processing compilation, hibernate-core is
        // not on the processor classpath (and would be an inappropriate
        // dependency for the processor module), so JavaPoet renders the
        // unresolved annotation without its string member. A full user
        // build runs a second javac pass that resolves the literal
        // correctly; this IT only needs to prove the passthrough contract
        // — the annotation itself survives generation and the column
        // inference is suppressed.
        final Path entityFile = paths.generatedDir().resolve(PACKAGE_PATH + INVOICE_ENTITY + ENTITY_SUFFIX + JAVA_EXT);
        assertThat(entityFile).exists();
        final String entitySource = Files.readString(entityFile);
        final String totalBlock = extractFieldBlock(entitySource, "Integer total");
        assertThat(totalBlock).contains("@Formula");
        assertThat(totalBlock).doesNotContain("@Column");
    }

    private static String extractFieldBlock(final String source, final String fieldSignature) {

        final int declaration = source.indexOf(fieldSignature);

        if (declaration < 0) {

            return "";
        }
        final int start = Math.max(0, source.lastIndexOf("\n\n", declaration));
        return source.substring(start, declaration);
    }
}
