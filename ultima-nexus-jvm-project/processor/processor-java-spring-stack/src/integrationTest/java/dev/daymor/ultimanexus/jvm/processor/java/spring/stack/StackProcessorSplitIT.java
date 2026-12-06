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
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import dev.daymor.ultimanexus.jvm.processor.common.testing.CompilationPaths;
import dev.daymor.ultimanexus.jvm.processor.common.testing.ProcessorCompilation;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Integration tests for {@link StackProcessor} verifying the default
 * {@code SPLIT}-mode topology that a bare {@code @GenerateStack}
 * selects: the persistence boundary is a composed
 * {@code {Entity}OutputPort} interface parameterised on the domain
 * type plus its backing {@code {Entity}PersistenceAdapter} impl, the
 * DTO request/response records and both mappers are emitted, and the
 * predicate-driven filtered-PATCH surface bridges the domain-bound
 * applier to the JPA entity rows through {@code MappingPatchApplier}
 * rather than expecting an entity applier to exist.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class StackProcessorSplitIT {

    /** Runs only the stack processor, processing without compiling. */
    private static final ProcessorCompilation STACK = ProcessorCompilation.of(StackProcessor.class);

    /** Source package path. */
    private static final String PACKAGE_PATH = "test/model";

    /** DTO package path (the {@code dto} sub-package). */
    private static final String DTO_PACKAGE_PATH = "test/model/dto";

    /** Entity package path (the {@code persistence} sub-package) — also home to the entity mapper. */
    private static final String ENTITY_PACKAGE_PATH = "test/model/persistence";

    /** Java file extension. */
    private static final String JAVA_EXT = ".java";

    /** Source class name. */
    private static final String TEST_CLASS = "TestProduct";

    /** Plain (non-Identifiable) source class name exercising the generated-model path. */
    private static final String PLAIN_CLASS = "PlainProduct";

    /** Generated persistence-adapter suffix. */
    private static final String PERSISTENCE_ADAPTER_SUFFIX = "PersistenceAdapter";

    /** Generated composed-port interface suffix. */
    private static final String OUTPUT_PORT_SUFFIX = "OutputPort";

    /** Generated JPA-entity type reference (with the closing generic bracket) used in negative assertions. */
    private static final String ENTITY_TYPE_REF = "Entity>";

    /** Generated service suffix. */
    private static final String SERVICE_SUFFIX = "Service";

    /** Generated domain-model suffix. */
    private static final String MODEL_SUFFIX = "Model";

    /** Source-fragment header shared by every test source: package + the two record-component lines' imports. */
    private static final String SOURCE_HEADER = "package test.model;\n"
        + "\n"
        + "import java.util.UUID;\n"
        + "import org.jspecify.annotations.Nullable;\n"
        + "import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;\n";

    /** Source-fragment for the two nullable record components shared by every test source. */
    private static final String SOURCE_COMPONENTS = "    @Nullable UUID id,\n" + "    @Nullable String name\n";

    /** The {@code @GenerateStack} annotation line shared by every test source. */
    private static final String GENERATE_CRUD_LINE = "@GenerateStack\n";

    private static String testSource() {

        return SOURCE_HEADER
            + "import dev.daymor.ultimanexus.jvm.annotation.Bulk;\n"
            + "import dev.daymor.ultimanexus.jvm.annotation.Patch;\n"
            + "import dev.daymor.ultimanexus.jvm.annotation.PatchStrategy;\n"
            + "import dev.daymor.ultimanexus.jvm.annotation.Queryable;\n"
            + "import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;\n"
            + "\n"
            + GENERATE_CRUD_LINE
            + "@Queryable(filterable = true)\n"
            + "@Bulk\n"
            + "@Patch(allowed = {PatchStrategy.MERGE_DTO, PatchStrategy.MERGE_PATCH, PatchStrategy.JSON_PATCH})\n"
            + "public record TestProduct(\n"
            + SOURCE_COMPONENTS
            + ") implements Identifiable<UUID> {\n"
            + "\n"
            + "    @Override\n"
            + "    public int compareTo(final Identifiable<UUID> o) {\n"
            + "        return 0;\n"
            + "    }\n"
            + "}\n";
    }

    private static String plainSource() {

        return SOURCE_HEADER
            + "import dev.daymor.ultimanexus.jvm.annotation.GenerateDto;\n"
            + "import dev.daymor.ultimanexus.jvm.annotation.GenerateDtoMode;\n"
            + "\n"
            + "@GenerateDto(mode = GenerateDtoMode.SPLIT)\n"
            + GENERATE_CRUD_LINE
            + "public record PlainProduct(\n"
            + SOURCE_COMPONENTS
            + ") {}\n";
    }

    @Test
    @DisplayName("A plain (non-Identifiable) SPLIT record gets a generated {Entity}Model as the domain type")
    void shouldGenerateModelForPlainSplitRecord(@TempDir final Path tempDir) throws IOException {

        // Arrange
        final CompilationPaths paths = prepareAndWrite(tempDir, PLAIN_CLASS, plainSource());

        // Act
        compile(paths, PLAIN_CLASS);

        // Assert — a standalone {Entity}Model is generated and the domain ports speak it, not the source record.
        final Path model = generated(paths, PACKAGE_PATH, PLAIN_CLASS + MODEL_SUFFIX);
        assertThat(model).exists();
        assertThat(Files.readString(model)).contains("class " + PLAIN_CLASS + MODEL_SUFFIX)
            .contains("implements Identifiable<UUID>");
        final String service = read(paths, PACKAGE_PATH, PLAIN_CLASS + SERVICE_SUFFIX);
        assertThat(service).contains(PLAIN_CLASS + MODEL_SUFFIX).contains(PLAIN_CLASS + OUTPUT_PORT_SUFFIX);
        final String outputPort = read(paths, PACKAGE_PATH, PLAIN_CLASS + OUTPUT_PORT_SUFFIX);
        assertThat(outputPort).contains("OutputPortSave<" + PLAIN_CLASS + MODEL_SUFFIX + ">");
    }

    @Test
    @DisplayName("Bare @GenerateStack emits both the OutputPort interface and its PersistenceAdapter plus the DTO "
        + "+ mapper artefacts")
    void shouldEmitPersistenceAdapterAndDtoArtefacts(@TempDir final Path tempDir) throws IOException {

        // Arrange
        final CompilationPaths paths = prepareAndWrite(tempDir);

        // Act
        compile(paths);

        // Assert — SPLIT shape: composed OutputPort interface + PersistenceAdapter impl, DTO + mappers present.
        assertThat(generated(paths, PACKAGE_PATH, TEST_CLASS + PERSISTENCE_ADAPTER_SUFFIX)).exists();
        assertThat(generated(paths, PACKAGE_PATH, TEST_CLASS + OUTPUT_PORT_SUFFIX)).exists();
        assertThat(generated(paths, DTO_PACKAGE_PATH, TEST_CLASS + "Request")).exists();
        assertThat(generated(paths, DTO_PACKAGE_PATH, TEST_CLASS + "Response")).exists();
        assertThat(generated(paths, DTO_PACKAGE_PATH, TEST_CLASS + "DtoMapper")).exists();
        assertThat(generated(paths, ENTITY_PACKAGE_PATH, TEST_CLASS + "EntityMapper")).exists();
    }

    @Test
    @DisplayName("SPLIT service + adapter speak the domain type at the output-port boundary")
    void shouldUseDomainTypeAtOutputPortBoundary(@TempDir final Path tempDir) throws IOException {

        // Arrange
        final CompilationPaths paths = prepareAndWrite(tempDir);

        // Act
        compile(paths);

        // Assert — the service injects the composed port interface and the port carries the domain type.
        final String service = read(paths, PACKAGE_PATH, TEST_CLASS + SERVICE_SUFFIX);
        assertThat(service).contains(TEST_CLASS + OUTPUT_PORT_SUFFIX);
        assertThat(service).doesNotContain(TEST_CLASS + ENTITY_TYPE_REF);
        final String outputPort = read(paths, PACKAGE_PATH, TEST_CLASS + OUTPUT_PORT_SUFFIX);
        assertThat(outputPort).contains("OutputPortFindAllFiltered<UUID, TestProduct>");
        assertThat(outputPort).doesNotContain(TEST_CLASS + ENTITY_TYPE_REF);
    }

    @Test
    @DisplayName("SPLIT filtered-PATCH bridges the domain applier; the repository drops the entity patchApplier()")
    void shouldBridgeDomainApplierForFilteredPatch(@TempDir final Path tempDir) throws IOException {

        // Arrange
        final CompilationPaths paths = prepareAndWrite(tempDir);

        // Act
        compile(paths);

        // Assert — the adapter builds a MappingPatchApplier bridge keyed on the domain class.
        final String adapter = read(paths, PACKAGE_PATH, TEST_CLASS + PERSISTENCE_ADAPTER_SUFFIX);
        assertThat(adapter).contains("MappingPatchApplier.bridge(");
        assertThat(adapter).contains("PatchApplierHolder.forEntity(TestProduct.class)");
        assertThat(adapter).contains("entityMapper::toDomain");
        assertThat(adapter).contains("patchAllFiltered(patch, filter, limits, bridge)");

        // Assert — the repository no longer overrides patchApplier() (no entity applier exists).
        final String repository = read(paths, PACKAGE_PATH, TEST_CLASS + "Repository");
        assertThat(repository).contains("RepositoryPatchFiltered<UUID, TestProductEntity>");
        assertThat(repository).doesNotContain("patchApplier()");
    }

    private static CompilationPaths prepareAndWrite(final Path tempDir) throws IOException {

        return prepareAndWrite(tempDir, TEST_CLASS, testSource());
    }

    private static CompilationPaths prepareAndWrite(final Path tempDir, final String className, final String source)
        throws IOException {

        final CompilationPaths paths = CompilationPaths.under(tempDir);
        paths.writeSource(PACKAGE_PATH + "/" + className + JAVA_EXT, source);
        return paths;
    }

    private static Path generated(final CompilationPaths paths, final String packagePath, final String simpleName) {

        return paths.generated(packagePath + "/" + simpleName + JAVA_EXT);
    }

    private static String read(final CompilationPaths paths, final String packagePath, final String simpleName)
        throws IOException {

        return paths.readGenerated(packagePath + "/" + simpleName + JAVA_EXT);
    }

    private static void compile(final CompilationPaths paths) throws IOException {

        compile(paths, TEST_CLASS);
    }

    private static void compile(final CompilationPaths paths, final String className) throws IOException {

        STACK.compile(paths, paths.sourceDir().resolve(PACKAGE_PATH + "/" + className + JAVA_EXT));
    }
}
