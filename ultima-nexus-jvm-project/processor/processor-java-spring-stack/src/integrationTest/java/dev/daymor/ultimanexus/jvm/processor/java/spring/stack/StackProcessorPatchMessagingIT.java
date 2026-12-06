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
 * Integration tests for {@link StackProcessor} verifying that a
 * messaging entity with {@code PATCH_BY_ID} enabled and a JPA output
 * generates a {@code {entity}Patch} message consumer that drives the
 * patch use case through the per-entity {@code PatchApplier}, the
 * message-driven peer of {@code PATCH /{id}}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class StackProcessorPatchMessagingIT {

    /** Runs only the stack processor, processing without compiling. */
    private static final ProcessorCompilation STACK = ProcessorCompilation.of(StackProcessor.class);

    /** Source package path. */
    private static final String PACKAGE_PATH = "test/model";

    /** Java file extension. */
    private static final String JAVA_EXT = ".java";

    /** Source class name. */
    private static final String TEST_CLASS = "Parcel";

    private static String messagingPatchSource() {

        return "package test.model;\n"
            + "\n"
            + "import java.util.UUID;\n"
            + "import org.jspecify.annotations.Nullable;\n"
            + "import dev.daymor.ultimanexus.jvm.annotation.ExposeMessaging;\n"
            + "import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;\n"
            + "import dev.daymor.ultimanexus.jvm.annotation.GenerateDto;\n"
            + "import dev.daymor.ultimanexus.jvm.annotation.GenerateDtoMode;\n"
            + "\n"
            + "@GenerateDto(mode = GenerateDtoMode.NONE)\n"
            + "@GenerateStack\n"
            + "@ExposeMessaging(destination = \"parcel\")\n"
            + "public record Parcel(@Nullable UUID id, String label) {\n"
            + "}\n";
    }

    @Test
    @DisplayName("A messaging entity with patch + JPA output generates the patch consumer driving the applier")
    void shouldGeneratePatchConsumerForMessagingEntityWithJpaOutput(@TempDir final Path tempDir) throws IOException {

        // Arrange
        final CompilationPaths paths = CompilationPaths.under(tempDir);
        final Path sourceFile = paths.writeSource(PACKAGE_PATH + "/" + TEST_CLASS + JAVA_EXT, messagingPatchSource());

        // Act
        STACK.compile(paths, sourceFile);

        // Assert — the per-entity applier the dispatcher binds is generated.
        assertThat(generated(paths, TEST_CLASS + "PatchApplier")).exists();

        // Assert — the messaging consumer drives the patch use case through the applier.
        final String consumers = read(paths, TEST_CLASS + "MessageConsumers");
        assertThat(consumers).contains("parcelPatch");
        assertThat(consumers).contains("return dispatcher.patchConsumer()");
        assertThat(consumers).contains(TEST_CLASS + "PatchApplier patchApplier");
    }

    private static Path generated(final CompilationPaths paths, final String simpleName) {

        return paths.generated(PACKAGE_PATH + "/" + simpleName + JAVA_EXT);
    }

    private static String read(final CompilationPaths paths, final String simpleName) throws IOException {

        return Files.readString(generated(paths, simpleName));
    }
}
