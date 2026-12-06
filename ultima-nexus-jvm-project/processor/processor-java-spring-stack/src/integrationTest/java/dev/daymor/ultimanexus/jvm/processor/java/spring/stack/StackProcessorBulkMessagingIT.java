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
 * Integration tests for {@link StackProcessor} verifying that a messaging
 * entity enabling body-driven bulk operations generates the bulk message
 * consumers and the {@code BulkCommandDispatcher} bound to the declared
 * delivery semantic, while an entity opting out generates none.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class StackProcessorBulkMessagingIT {

    /** Runs only the stack processor, processing without compiling. */
    private static final ProcessorCompilation STACK = ProcessorCompilation.of(StackProcessor.class);

    /** Source package path. */
    private static final String PACKAGE_PATH = "test/model";

    /** Java file extension. */
    private static final String JAVA_EXT = ".java";

    /** The bulk-enabled source class name. */
    private static final String BULK_CLASS = "Batch";

    /** The bulk-opted-out source class name. */
    private static final String NONE_CLASS = "Lot";

    /** The generated message-consumers config suffix. */
    private static final String MESSAGE_CONSUMERS = "MessageConsumers";

    /** The bulk command-dispatcher simple name asserted in the generated config. */
    private static final String BULK_COMMAND_DISPATCHER = "BulkCommandDispatcher";

    /** The default atomic delivery-semantic literal emitted into the generated config. */
    private static final String ATOMIC_SEMANTIC = "BulkDeliverySemantic.ATOMIC";

    private static String bulkSource() {

        return source(BULK_CLASS, "batch", ATOMIC_SEMANTIC);
    }

    private static String noneSource() {

        return source(NONE_CLASS, "lot", "BulkDeliverySemantic.NONE");
    }

    private static String source(final String className, final String destination, final String delivery) {

        return "package test.model;\n"
            + "\n"
            + "import java.util.UUID;\n"
            + "import org.jspecify.annotations.Nullable;\n"
            + "import dev.daymor.ultimanexus.jvm.annotation.Bulk;\n"
            + "import dev.daymor.ultimanexus.jvm.annotation.BulkDeliverySemantic;\n"
            + "import dev.daymor.ultimanexus.jvm.annotation.BulkOperation;\n"
            + "import dev.daymor.ultimanexus.jvm.annotation.ExposeMessaging;\n"
            + "import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;\n"
            + "import dev.daymor.ultimanexus.jvm.annotation.GenerateDto;\n"
            + "import dev.daymor.ultimanexus.jvm.annotation.GenerateDtoMode;\n"
            + "\n"
            + "@GenerateDto(mode = GenerateDtoMode.NONE)\n"
            + "@GenerateStack\n"
            + "@Bulk(operations = { BulkOperation.SAVE_ALL, BulkOperation.DELETE_ALL_BY_ID })\n"
            + "@ExposeMessaging(destination = \""
            + destination
            + "\", bulkDelivery = "
            + delivery
            + ")\n"
            + "public record "
            + className
            + "(@Nullable UUID id, String label) {\n"
            + "}\n";
    }

    @Test
    @DisplayName("A bulk + messaging entity generates the bulk consumers bound to the delivery semantic")
    void shouldGenerateBulkConsumersForMessagingEntityWithBulk(@TempDir final Path tempDir) throws IOException {

        // Arrange
        final CompilationPaths paths = prepareAndWrite(tempDir, BULK_CLASS, bulkSource());

        // Act
        compile(paths, BULK_CLASS);

        // Assert — the bulk consumers and dispatcher are generated, bound to ATOMIC.
        final String consumers = read(paths, BULK_CLASS + MESSAGE_CONSUMERS);
        assertThat(consumers).contains("batchSaveAll");
        assertThat(consumers).contains("batchDeleteAll");
        assertThat(consumers).contains(BULK_COMMAND_DISPATCHER);
        assertThat(consumers).contains(ATOMIC_SEMANTIC);
        assertThat(consumers).contains("bulkProperties.toBulkLimits()");
    }

    @Test
    @DisplayName("A bulk + messaging entity with NONE delivery generates no bulk consumers")
    void shouldNotGenerateBulkConsumersWhenDeliveryIsNone(@TempDir final Path tempDir) throws IOException {

        // Arrange
        final CompilationPaths paths = prepareAndWrite(tempDir, NONE_CLASS, noneSource());

        // Act
        compile(paths, NONE_CLASS);

        // Assert — no bulk consumer or dispatcher is generated.
        final String consumers = read(paths, NONE_CLASS + MESSAGE_CONSUMERS);
        assertThat(consumers).doesNotContain("lotSaveAll");
        assertThat(consumers).doesNotContain(BULK_COMMAND_DISPATCHER);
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
