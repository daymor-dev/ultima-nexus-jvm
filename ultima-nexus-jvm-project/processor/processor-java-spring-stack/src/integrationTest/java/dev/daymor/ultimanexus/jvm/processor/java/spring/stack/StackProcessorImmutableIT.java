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
 * Integration tests for {@link StackProcessor}'s interaction with
 * {@code @Persistence(immutable = true)}.
 *
 * <p>
 * Verifies that:
 * <ul>
 * <li>{@code @Immutable} is emitted on the generated entity class.</li>
 * <li>Write operations ({@code SAVE}, {@code UPDATE_BY_ID},
 * {@code PATCH_BY_ID}, {@code DELETE_BY_ID}) are filtered out of
 * the generated controller.</li>
 * <li>Read operations ({@code FIND_BY_ID}, {@code EXISTS_BY_ID})
 * are preserved.</li>
 * </ul>
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class StackProcessorImmutableIT {

    /** Runs only the stack processor, processing without compiling. */
    private static final ProcessorCompilation STACK = ProcessorCompilation.of(StackProcessor.class);

    /** Test package path. */
    private static final String PACKAGE_PATH = "test/model";

    /** Java file extension. */
    private static final String JAVA_EXT = ".java";

    /** Test class name. */
    private static final String TEST_CLASS = "Country";

    /** Generated entity suffix. */
    private static final String ENTITY_SUFFIX = "Entity";

    /** Controller layer suffix. */
    private static final String CONTROLLER_SUFFIX = "Controller";

    /** The save-op parent MVC interface literal. */
    private static final String MVC_SAVE = "MvcControllerSave";

    /** The update-op parent MVC interface literal. */
    private static final String MVC_UPDATE = "MvcControllerUpdateById";

    /** The patch-op parent MVC interface literal. */
    private static final String MVC_PATCH = "MvcControllerPatchByIdMultiStrategy";

    /** The delete-op parent MVC interface literal. */
    private static final String MVC_DELETE = "MvcControllerDeleteById";

    /** The find-op parent MVC interface literal. */
    private static final String MVC_FIND = "MvcControllerFindById";

    /** The exists-op parent MVC interface literal. */
    private static final String MVC_EXISTS = "MvcControllerExistsById";

    /** Common source header used by all test entities. */
    private static final String SOURCE_HEADER = "package test.model;\n"
        + "\n"
        + "import java.util.UUID;\n"
        + "import org.jspecify.annotations.Nullable;\n"
        + "import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;\n"
        + "import dev.daymor.ultimanexus.jvm.annotation.Persistence;\n"
        + "import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;\n"
        + "\n"
        + "@GenerateStack\n";

    /** Common source body shared across mutable/immutable variants. */
    private static final String SOURCE_BODY = "public record Country(\n"
        + "    @Nullable UUID id,\n"
        + "    @Nullable String name\n"
        + ") implements Identifiable<UUID> {\n"
        + "\n"
        + "    @Override\n"
        + "    public int compareTo(final Identifiable<UUID> o) {\n"
        + "        return 0;\n"
        + "    }\n"
        + "}\n";

    @Test
    @DisplayName("@Persistence(immutable = true) emits @Immutable on the generated entity")
    void shouldEmitImmutableAnnotationOnEntity(@TempDir final Path tempDir) throws IOException {

        // Arrange
        final CompilationPaths paths = CompilationPaths.under(tempDir);
        final Path sourceFile = writeImmutableSource(paths);

        // Act
        STACK.compile(paths, sourceFile);

        // Assert
        final Path entityFile
            = paths.generatedDir().resolve(PACKAGE_PATH + "/" + TEST_CLASS + ENTITY_SUFFIX + JAVA_EXT);
        assertThat(entityFile).exists();
        final String entityContent = Files.readString(entityFile);
        assertThat(entityContent).contains("@Immutable");
        assertThat(entityContent).contains("import org.hibernate.annotations.Immutable");
        assertThat(entityContent).doesNotContain("@Immutable(");
    }

    @Test
    @DisplayName("@Persistence(immutable = true) filters write endpoints from the generated controller")
    void shouldOmitWriteEndpointsFromController(@TempDir final Path tempDir) throws IOException {

        // Arrange
        final CompilationPaths paths = CompilationPaths.under(tempDir);
        final Path sourceFile = writeImmutableSource(paths);

        // Act
        STACK.compile(paths, sourceFile);

        // Assert — controller implements only the read-side parent
        // MVC interfaces; the write-side interfaces (Save /
        // UpdateById / PatchById / DeleteById) are not referenced.
        final Path ctrlFile
            = paths.generatedDir().resolve(PACKAGE_PATH + "/" + TEST_CLASS + CONTROLLER_SUFFIX + JAVA_EXT);
        assertThat(ctrlFile).exists();
        final String ctrlContent = Files.readString(ctrlFile);
        assertThat(ctrlContent).doesNotContain(MVC_SAVE);
        assertThat(ctrlContent).doesNotContain(MVC_UPDATE);
        assertThat(ctrlContent).doesNotContain(MVC_PATCH);
        assertThat(ctrlContent).doesNotContain(MVC_DELETE);
        assertThat(ctrlContent).contains(MVC_FIND);
        assertThat(ctrlContent).contains(MVC_EXISTS);
    }

    @Test
    @DisplayName("@Persistence(immutable = false) preserves write endpoints in the generated controller")
    void shouldKeepWriteEndpointsWhenImmutableIsFalse(@TempDir final Path tempDir) throws IOException {

        // Arrange
        final CompilationPaths paths = CompilationPaths.under(tempDir);
        final Path sourceFile = writeMutableSource(paths);

        // Act
        STACK.compile(paths, sourceFile);

        // Assert
        final Path ctrlFile
            = paths.generatedDir().resolve(PACKAGE_PATH + "/" + TEST_CLASS + CONTROLLER_SUFFIX + JAVA_EXT);
        assertThat(ctrlFile).exists();
        final String ctrlContent = Files.readString(ctrlFile);
        assertThat(ctrlContent).contains(MVC_SAVE);
        assertThat(ctrlContent).contains(MVC_UPDATE);
        assertThat(ctrlContent).contains(MVC_DELETE);
    }

    private static String immutableSource() {

        return SOURCE_HEADER + "@Persistence(immutable = true)\n" + SOURCE_BODY;
    }

    private static String mutableSource() {

        return SOURCE_HEADER + "@Persistence(immutable = false)\n" + SOURCE_BODY;
    }

    private static Path writeImmutableSource(final CompilationPaths paths) throws IOException {

        return paths.writeSource(PACKAGE_PATH + "/" + TEST_CLASS + JAVA_EXT, immutableSource());
    }

    private static Path writeMutableSource(final CompilationPaths paths) throws IOException {

        return paths.writeSource(PACKAGE_PATH + "/" + TEST_CLASS + JAVA_EXT, mutableSource());
    }
}
