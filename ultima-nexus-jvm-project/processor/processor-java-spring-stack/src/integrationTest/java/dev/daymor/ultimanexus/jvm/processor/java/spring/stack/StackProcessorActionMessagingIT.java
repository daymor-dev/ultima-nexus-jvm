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
 * Integration tests for {@link StackProcessor} verifying that a business
 * action on a <em>messaging-only</em> entity generates its
 * transport-neutral use case and command record plus a message consumer,
 * while the REST-specific input adapter and controller are not emitted.
 *
 * <p>
 * The action use case implements {@code InputPortAction} and binds no
 * transport, so it must be generated whenever any input adapter can drive
 * it. Only the REST {@code {Entity}{Verb}InputAdapter} (which returns a
 * {@code ResponseEntity}) and the woven controller are REST-specific and
 * gated on the REST input adapter.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class StackProcessorActionMessagingIT {

    /** Runs only the stack processor, processing without compiling. */
    private static final ProcessorCompilation STACK = ProcessorCompilation.of(StackProcessor.class);

    /** Source package path. */
    private static final String PACKAGE_PATH = "test/model";

    /** Java file extension. */
    private static final String JAVA_EXT = ".java";

    /** Source class name. */
    private static final String TEST_CLASS = "Shipment";

    private static String messagingActionSource() {

        return "package test.model;\n"
            + "\n"
            + "import java.util.UUID;\n"
            + "import org.jspecify.annotations.Nullable;\n"
            + "import dev.daymor.ultimanexus.jvm.annotation.Action;\n"
            + "import dev.daymor.ultimanexus.jvm.annotation.ExposeMessaging;\n"
            + "import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;\n"
            + "import dev.daymor.ultimanexus.jvm.annotation.GenerateDto;\n"
            + "import dev.daymor.ultimanexus.jvm.annotation.GenerateDtoMode;\n"
            + "\n"
            + "@GenerateDto(mode = GenerateDtoMode.NONE)\n"
            + "@GenerateStack\n"
            + "@ExposeMessaging(destination = \"shipment\")\n"
            + "public record Shipment(@Nullable UUID id, String tracking) {\n"
            + "\n"
            + "    @Action\n"
            + "    public Shipment retrack(final String newTracking) {\n"
            + "        return new Shipment(id, newTracking);\n"
            + "    }\n"
            + "}\n";
    }

    @Test
    @DisplayName("A messaging-only @Action generates the use case + command + consumer but no REST input adapter")
    void shouldGenerateActionUseCaseForMessagingWithoutRestAdapter(@TempDir final Path tempDir) throws IOException {

        // Arrange
        final CompilationPaths paths = CompilationPaths.under(tempDir);
        final Path sourceFile = paths.writeSource(PACKAGE_PATH + "/" + TEST_CLASS + JAVA_EXT, messagingActionSource());

        // Act
        STACK.compile(paths, sourceFile);

        // Assert — the transport-neutral action use case + command record are generated.
        assertThat(generated(paths, TEST_CLASS + "RetrackUseCase")).exists();
        assertThat(generated(paths, TEST_CLASS + "RetrackCommand")).exists();
        assertThat(generated(paths, TEST_CLASS + "ActionMapper")).exists();

        // Assert — the messaging consumer drives the action use case.
        final String consumers = read(paths, TEST_CLASS + "MessageConsumers");
        assertThat(consumers).contains("shipmentRetrack");
        assertThat(consumers).contains("ActionCommandDispatcher");
        assertThat(consumers).contains(TEST_CLASS + "RetrackCommand.class");

        // Assert — the REST-specific action input adapter and controller are not emitted.
        assertThat(generated(paths, TEST_CLASS + "RetrackInputAdapter")).doesNotExist();
        assertThat(generated(paths, TEST_CLASS + "Controller")).doesNotExist();
    }

    private static Path generated(final CompilationPaths paths, final String simpleName) {

        return paths.generated(PACKAGE_PATH + "/" + simpleName + JAVA_EXT);
    }

    private static String read(final CompilationPaths paths, final String simpleName) throws IOException {

        return Files.readString(generated(paths, simpleName));
    }
}
