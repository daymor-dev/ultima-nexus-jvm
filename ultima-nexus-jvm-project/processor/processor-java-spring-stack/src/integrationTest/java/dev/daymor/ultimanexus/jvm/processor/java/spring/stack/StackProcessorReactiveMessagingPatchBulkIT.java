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
 * Integration tests for {@link StackProcessor} verifying that a reactive message-driven entity carries its merge patch
 * and the body-driven bulk operations its {@code @Bulk} block enables: the reactive peers of the blocking
 * {@code patchConsumer} and bulk consumers, resolved from the source annotations.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class StackProcessorReactiveMessagingPatchBulkIT {

    /** Runs only the stack processor, processing without compiling. */
    private static final ProcessorCompilation STACK = ProcessorCompilation.of(StackProcessor.class);

    /** Source package path. */
    private static final String PACKAGE_PATH = "test/model";

    /** Java file extension. */
    private static final String JAVA_EXT = ".java";

    /** Source class name. */
    private static final String TEST_CLASS = "Telemetry";

    /** The generated reactive consumers configuration. */
    private static final String CONSUMERS = TEST_CLASS + "ReactiveMessageConsumers";

    /** The imports every fixture shares. */
    private static final String IMPORTS = "package test.model;\n\nimport java.util.UUID;\n"
        + "import org.jspecify.annotations.Nullable;\n"
        + "import dev.daymor.ultimanexus.jvm.annotation.Bulk;\n"
        + "import dev.daymor.ultimanexus.jvm.annotation.BulkDeliverySemantic;\n"
        + "import dev.daymor.ultimanexus.jvm.annotation.BulkOperation;\n"
        + "import dev.daymor.ultimanexus.jvm.annotation.ExposeReactiveMessaging;\n"
        + "import dev.daymor.ultimanexus.jvm.annotation.GenerateDto;\n"
        + "import dev.daymor.ultimanexus.jvm.annotation.GenerateDtoMode;\n"
        + "import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;\n"
        + "import dev.daymor.ultimanexus.jvm.annotation.PersistR2dbc;\n\n";

    /** The declarations every fixture shares. */
    private static final String STACK_ANNOTATIONS
        = "@GenerateDto(mode = GenerateDtoMode.NONE)\n@GenerateStack\n@PersistR2dbc\n";

    /** The bare reactive messaging declaration. */
    private static final String EXPOSE = "@ExposeReactiveMessaging\n";

    /** The bulk block enabling the save-all alone. */
    private static final String BULK_SAVE_ALL = "@Bulk(operations = BulkOperation.SAVE_ALL)\n";

    /** The function bean of the update-all. */
    private static final String UPDATE_ALL_BEAN = "telemetryUpdateAll";

    /** The bulk dispatcher class. */
    private static final String BULK_DISPATCHER = "ReactiveBulkCommandDispatcher";

    /** The record every fixture declares. */
    private static final String RECORD = "public record Telemetry(@Nullable UUID id, String metric) {}\n";

    @Test
    @DisplayName("A reactive messaging entity carries its patch as a function over the patch dispatcher")
    void shouldGeneratePatchFunctionForReactiveMessagingEntity(@TempDir final Path tempDir) throws IOException {

        final CompilationPaths paths = CompilationPaths.under(tempDir);

        STACK.compile(paths, source(paths, EXPOSE));

        assertThat(generated(paths, TEST_CLASS + "PatchApplier")).exists();
        assertThat(read(paths, CONSUMERS)).contains("ReactivePatchCommandDispatcher<UUID, TelemetryEntity>")
            .contains("telemetryPatch")
            .contains("return dispatcher.function()")
            .contains("TelemetryPatchApplier patchApplier");
    }

    @Test
    @DisplayName("@Bulk on a reactive messaging entity carries the enabled bulk operations as functions")
    void shouldGenerateBulkFunctionsTheBulkBlockEnables(@TempDir final Path tempDir) throws IOException {

        final CompilationPaths paths = CompilationPaths.under(tempDir);

        STACK.compile(paths,
            source(paths,
                EXPOSE
                    + "@Bulk(operations = {BulkOperation.SAVE_ALL, "
                    + "BulkOperation.UPDATE_ALL, BulkOperation.DELETE_ALL_BY_ID})\n"));

        assertThat(read(paths, CONSUMERS)).contains("ReactiveBulkCommandDispatcher<UUID, TelemetryEntity>")
            .contains("new ReactiveBulkPorts<>(service, service, service)")
            .contains("BulkDeliverySemantic.ATOMIC")
            .contains("telemetrySaveAll")
            .contains(UPDATE_ALL_BEAN)
            .contains("telemetryDeleteAll");
    }

    @Test
    @DisplayName("The declared bulk delivery semantic reaches the reactive bulk dispatcher")
    void shouldBindTheDeclaredBulkDelivery(@TempDir final Path tempDir) throws IOException {

        final CompilationPaths paths = CompilationPaths.under(tempDir);

        STACK.compile(paths, source(paths,
            "@ExposeReactiveMessaging(bulkDelivery = BulkDeliverySemantic.BEST_EFFORT)\n" + BULK_SAVE_ALL));

        assertThat(read(paths, CONSUMERS)).contains("BulkDeliverySemantic.BEST_EFFORT")
            .contains("new ReactiveBulkPorts<>(service, null, null)")
            .doesNotContain(UPDATE_ALL_BEAN);
    }

    @Test
    @DisplayName("A reactive messaging entity without @Bulk carries no bulk function")
    void shouldGenerateNoBulkFunctionWithoutBulkBlock(@TempDir final Path tempDir) throws IOException {

        final CompilationPaths paths = CompilationPaths.under(tempDir);

        STACK.compile(paths, source(paths, EXPOSE));

        assertThat(read(paths, CONSUMERS)).doesNotContain(BULK_DISPATCHER);
    }

    @Test
    @DisplayName("Opting out of bulk delivery withholds the reactive bulk functions")
    void shouldGenerateNoBulkFunctionWhenDeliveryIsNone(@TempDir final Path tempDir) throws IOException {

        final CompilationPaths paths = CompilationPaths.under(tempDir);

        STACK.compile(paths,
            source(paths, "@ExposeReactiveMessaging(bulkDelivery = BulkDeliverySemantic.NONE)\n" + BULK_SAVE_ALL));

        assertThat(read(paths, CONSUMERS)).doesNotContain(BULK_DISPATCHER);
    }

    private static Path source(final CompilationPaths paths, final String declarations) throws IOException {

        return paths.writeSource(PACKAGE_PATH + "/" + TEST_CLASS + JAVA_EXT,
            IMPORTS + STACK_ANNOTATIONS + declarations + RECORD);
    }

    private static Path generated(final CompilationPaths paths, final String simpleName) {

        return paths.generated(PACKAGE_PATH + "/" + simpleName + JAVA_EXT);
    }

    private static String read(final CompilationPaths paths, final String simpleName) throws IOException {

        return Files.readString(generated(paths, simpleName));
    }
}
