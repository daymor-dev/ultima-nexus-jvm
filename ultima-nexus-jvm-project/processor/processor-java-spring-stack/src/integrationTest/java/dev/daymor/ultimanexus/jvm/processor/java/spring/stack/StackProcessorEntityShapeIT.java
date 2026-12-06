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
import java.nio.file.Path;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import dev.daymor.ultimanexus.jvm.processor.common.testing.CompilationPaths;
import dev.daymor.ultimanexus.jvm.processor.common.testing.ProcessorCompilation;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Integration tests proving the entity-shape annotations
 * ({@code @Id(strategy)}, {@code @BusinessKey}, {@code @Schema},
 * field-level {@code @Indexed}/{@code @Unique}/{@code @Check})
 * flow through {@link StackProcessor} into the generated JPA entity.
 *
 * <p>
 * Each test compiles a minimal source record carrying the
 * annotation under test and reads back the generated entity to
 * assert the expected JPA / Hibernate-style output is present.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class StackProcessorEntityShapeIT {

    /** Runs only the stack processor, processing without compiling. */
    private static final ProcessorCompilation STACK = ProcessorCompilation.of(StackProcessor.class);

    /** Test package path. */
    private static final String PACKAGE_PATH = "test/model";

    /** Java file extension. */
    private static final String JAVA_EXT = ".java";

    /** Generated entity suffix. */
    private static final String ENTITY_SUFFIX = "Entity";

    /** Test class simple name (shared across all tests). */
    private static final String CLASS_NAME = "Country";

    /** Import block shared by every generated test source. */
    private static final String IMPORTS = "package test.model;\n"
        + "\n"
        + "import java.util.UUID;\n"
        + "import org.jspecify.annotations.Nullable;\n"
        + "import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;\n"
        + "import dev.daymor.ultimanexus.jvm.annotation.Id;\n"
        + "import dev.daymor.ultimanexus.jvm.annotation.BusinessKey;\n"
        + "import dev.daymor.ultimanexus.jvm.annotation.Schema;\n"
        + "import dev.daymor.ultimanexus.jvm.annotation.Indexed;\n"
        + "import dev.daymor.ultimanexus.jvm.annotation.Unique;\n"
        + "import dev.daymor.ultimanexus.jvm.annotation.Check;\n"
        + "import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;\n"
        + "\n";

    /** Literal {@code \n} — avoids {@code String.format}'s newline validation. */
    private static final String NL = "\n";

    /** Shared nullable UUID {@code id} component used across UUID-keyed tests. */
    private static final String UUID_ID_COMPONENT = "    @Nullable UUID id,";

    /** The inner {@code UUID value} field literal of the strongly-typed embeddable / domain record. */
    private static final String UUID_VALUE = "UUID value";

    /** Record-declaration prefix literal. */
    private static final String PUBLIC_RECORD = "public record ";

    /** Newline-preceded closing of the record header. */
    private static final String RECORD_CLOSE = NL
        + "    @Override"
        + NL
        + "    public int compareTo(final Identifiable<__ID__> o) {"
        + NL
        + "        return 0;"
        + NL
        + "    }"
        + NL
        + "}"
        + NL;

    @Test
    @DisplayName("@Id(strategy = \"SEQUENCE\") on @GenerateStack emits @GeneratedValue(SEQUENCE) + @SequenceGenerator")
    void shouldEmitSequenceStrategy(@TempDir final Path tempDir) throws IOException {

        final String source = buildSource("@Id(strategy = \"SEQUENCE\", sequence = \"country_seq\")" + NL,
            "    @Nullable Long id," + NL + "    @Nullable String name" + NL, "Long");

        final String entityContent = compileAndReadEntity(tempDir, source);

        assertThat(entityContent).contains("strategy = GenerationType.SEQUENCE");
        assertThat(entityContent).contains("generator = \"country_seq_gen\"");
        assertThat(entityContent).contains("sequenceName = \"country_seq\"");
    }

    @Test
    @DisplayName("@BusinessKey on @GenerateStack field emits @NaturalId on the generated entity field")
    void shouldEmitNaturalIdForBusinessKey(@TempDir final Path tempDir) throws IOException {

        final String entityContent = compileAndReadEntity(tempDir,
            uuidKeyed("", UUID_ID_COMPONENT + NL + "    @BusinessKey String isoCode" + NL));

        assertThat(entityContent).contains("@NaturalId");
        assertThat(entityContent).contains("import org.hibernate.annotations.NaturalId");
    }

    @Test
    @DisplayName("@Indexed on @GenerateStack field propagates a @Table(indexes = …) declaration")
    void shouldEmitIndexForIndexedField(@TempDir final Path tempDir) throws IOException {

        final String entityContent
            = compileAndReadEntity(tempDir, uuidKeyed("", UUID_ID_COMPONENT + NL + "    @Indexed String status" + NL));

        assertThat(entityContent).contains("indexes");
        assertThat(entityContent).contains("@Index");
        assertThat(entityContent).contains("status");
    }

    @Test
    @DisplayName("@Check on @GenerateStack field propagates a CHECK constraint")
    void shouldEmitCheckConstraint(@TempDir final Path tempDir) throws IOException {

        final String entityContent = compileAndReadEntity(tempDir,
            uuidKeyed("", UUID_ID_COMPONENT + NL + "    @Check(\"length(name) > 0\") String name" + NL));

        assertThat(entityContent).contains("length(name) > 0");
    }

    @Test
    @DisplayName("@Id(stronglyTyped = true) on @GenerateStack generates the embeddable, entity @EmbeddedId, "
        + "converter and domain record")
    void shouldGenerateStronglyTypedIdCrudStack(@TempDir final Path tempDir) throws IOException {

        final String source
            = uuidKeyed("@Id(stronglyTyped = true)" + NL, UUID_ID_COMPONENT + NL + "    String name" + NL);

        final CompilationPaths paths = compile(tempDir, source);

        final String embeddable = readGenerated(paths, CLASS_NAME + "IdEmbeddable");
        assertThat(embeddable).contains("@Embeddable").contains(UUID_VALUE).doesNotContain("@GeneratedValue");

        final String entity = readGenerated(paths, CLASS_NAME + ENTITY_SUFFIX);
        assertThat(entity).contains("@EmbeddedId").contains(CLASS_NAME + "IdEmbeddable id");

        final String converter = readGenerated(paths, CLASS_NAME + "IdEmbeddableConverter");
        assertThat(converter).contains("Converter<String, " + CLASS_NAME + "IdEmbeddable>").contains("UUID.fromString");

        final String domainRecord = readGenerated(paths, CLASS_NAME + "Id");
        assertThat(domainRecord).contains(PUBLIC_RECORD + CLASS_NAME + "Id(").contains(UUID_VALUE);
    }

    private static String uuidKeyed(final String idLine, final String components) {

        return buildSource(idLine, components, "UUID");
    }

    private static String buildSource(final String idLine, final String components, final String idType) {

        return IMPORTS
            + "@GenerateStack"
            + NL
            + idLine
            + PUBLIC_RECORD
            + CLASS_NAME
            + "("
            + NL
            + components
            + ") implements Identifiable<"
            + idType
            + "> {"
            + RECORD_CLOSE.replace("__ID__", idType);
    }

    private static String compileAndReadEntity(final Path tempDir, final String source) throws IOException {

        return readGenerated(compile(tempDir, source), CLASS_NAME + ENTITY_SUFFIX);
    }

    private static String readGenerated(final CompilationPaths paths, final String simpleName) throws IOException {

        final String relativePath = PACKAGE_PATH + "/" + simpleName + JAVA_EXT;
        assertThat(paths.generated(relativePath)).exists();
        return paths.readGenerated(relativePath);
    }

    private static CompilationPaths compile(final Path tempDir, final String source) throws IOException {

        final CompilationPaths paths = CompilationPaths.under(tempDir);
        STACK.compile(paths, paths.writeSource(PACKAGE_PATH + "/" + CLASS_NAME + JAVA_EXT, source));
        return paths;
    }
}
