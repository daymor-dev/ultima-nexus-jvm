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
 * Integration tests for {@link StackProcessor} verifying that a REST entity
 * carrying {@code @Async} generates a controller whose selected write
 * operation is wrapped in the {@code AsyncOperationResponder} (the
 * {@code 202 Accepted} + poll response shape), while a plain entity
 * generates none.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class StackProcessorAsyncIT {

    /** Runs only the stack processor, processing without compiling. */
    private static final ProcessorCompilation STACK = ProcessorCompilation.of(StackProcessor.class);

    /** Source package path. */
    private static final String PACKAGE_PATH = "test/model";

    /** Java file extension. */
    private static final String JAVA_EXT = ".java";

    /** The async-enabled source class name. */
    private static final String ASYNC_CLASS = "Rollout";

    /** The async bulk-enabled source class name. */
    private static final String ASYNC_BULK_CLASS = "Shipment";

    /** The plain (synchronous) source class name. */
    private static final String PLAIN_CLASS = "Ledger";

    /** The generated controller suffix. */
    private static final String CONTROLLER = "Controller";

    /** The injected async-responder field, asserted in the generated controller. */
    private static final String RESPONDER_FIELD = "asyncOperationResponder";

    /** Imports the async annotations into a test source. */
    private static final String ASYNC_IMPORTS = "import dev.daymor.ultimanexus.jvm.annotation.Async;\n"
        + "import dev.daymor.ultimanexus.jvm.annotation.AsyncOperation;\n";

    private static String asyncSource() {

        return source(ASYNC_CLASS, ASYNC_IMPORTS, "@Async(AsyncOperation.SAVE)\n");
    }

    private static String asyncBulkSource() {

        return source(ASYNC_BULK_CLASS,
            ASYNC_IMPORTS
                + "import dev.daymor.ultimanexus.jvm.annotation.Bulk;\n"
                + "import dev.daymor.ultimanexus.jvm.annotation.BulkOperation;\n",
            "@Bulk(operations = {BulkOperation.SAVE_ALL, BulkOperation.DELETE_ALL_BY_ID})\n"
                + "@Async({AsyncOperation.SAVE_ALL, AsyncOperation.DELETE_ALL_BY_ID})\n");
    }

    private static String plainSource() {

        return source(PLAIN_CLASS, "", "");
    }

    private static String source(final String className, final String extraImports, final String asyncAnnotation) {

        return "package test.model;\n"
            + "\n"
            + "import java.util.UUID;\n"
            + "import org.jspecify.annotations.Nullable;\n"
            + extraImports
            + "import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;\n"
            + "import dev.daymor.ultimanexus.jvm.annotation.GenerateDto;\n"
            + "import dev.daymor.ultimanexus.jvm.annotation.GenerateDtoMode;\n"
            + "\n"
            + "@GenerateDto(mode = GenerateDtoMode.NONE)\n"
            + "@GenerateStack\n"
            + asyncAnnotation
            + "public record "
            + className
            + "(@Nullable UUID id, String label) {\n"
            + "}\n";
    }

    @Test
    @DisplayName("An @Async(SAVE) entity wraps the generated save handler in the async responder")
    void shouldWrapSelectedWriteInAsyncResponder(@TempDir final Path tempDir) throws IOException {

        // Arrange
        final CompilationPaths paths = prepareAndWrite(tempDir, ASYNC_CLASS, asyncSource());

        // Act
        compile(paths, ASYNC_CLASS);

        // Assert — the controller injects the responder and wraps save in poll().
        final String controller = read(paths, ASYNC_CLASS + CONTROLLER);
        assertThat(controller).contains(RESPONDER_FIELD);
        assertThat(controller).contains("asyncOperationResponder.poll(() -> getInputAdapterSave().saveModelFrom(");
    }

    @Test
    @DisplayName("An @Async bulk entity wraps the generated saveAll and deleteAllById handlers in the async responder")
    void shouldWrapSelectedBulkWritesInAsyncResponder(@TempDir final Path tempDir) throws IOException {

        // Arrange
        final CompilationPaths paths = prepareAndWrite(tempDir, ASYNC_BULK_CLASS, asyncBulkSource());

        // Act
        compile(paths, ASYNC_BULK_CLASS);

        // Assert — the bulk handlers are wrapped in the responder via their request-free seams.
        final String controller = read(paths, ASYNC_BULK_CLASS + CONTROLLER);
        assertThat(controller).contains(RESPONDER_FIELD);
        assertThat(controller)
            .contains("asyncOperationResponder.poll(() -> getInputAdapterSaveAll().saveAllModelsFrom(");
        assertThat(controller)
            .contains("asyncOperationResponder.poll(() -> getInputAdapterDeleteAllById().deleteAllByIdModelsFrom(");
    }

    @Test
    @DisplayName("A plain @GenerateStack entity generates no async responder")
    void shouldNotInjectResponderForPlainEntity(@TempDir final Path tempDir) throws IOException {

        // Arrange
        final CompilationPaths paths = prepareAndWrite(tempDir, PLAIN_CLASS, plainSource());

        // Act
        compile(paths, PLAIN_CLASS);

        // Assert
        final String controller = read(paths, PLAIN_CLASS + CONTROLLER);
        assertThat(controller).doesNotContain(RESPONDER_FIELD);
    }

    private static CompilationPaths prepareAndWrite(final Path tempDir, final String className, final String source)
        throws IOException {

        final CompilationPaths paths = CompilationPaths.under(tempDir);
        paths.writeSource(PACKAGE_PATH + "/" + className + JAVA_EXT, source);
        return paths;
    }

    private static String read(final CompilationPaths paths, final String simpleName) throws IOException {

        return paths.readGenerated(PACKAGE_PATH + "/" + simpleName + JAVA_EXT);
    }

    private static void compile(final CompilationPaths paths, final String className) throws IOException {

        STACK.compile(paths, paths.sourceDir().resolve(PACKAGE_PATH + "/" + className + JAVA_EXT));
    }
}
