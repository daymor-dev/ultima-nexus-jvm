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

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import dev.daymor.ultimanexus.jvm.processor.common.testing.CompilationPaths;
import dev.daymor.ultimanexus.jvm.processor.common.testing.ProcessorCompilation;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Integration tests for the webhook controller's blocking-versus-reactive choice
 * when the entity carries no persistence annotation of its own.
 *
 * <p>
 * Which flavour an unannotated entity gets is the stack's answer, not the
 * entity's, so the controller must follow the build's default persistence
 * exactly as the rest of the stack does.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class StackProcessorWebhookDefaultIT {

    /** Runs only the stack processor, processing without compiling. */
    private static final ProcessorCompilation STACK = ProcessorCompilation.of(StackProcessor.class);

    /** The single-word entity most tests generate for. */
    private static final String INVOICE = "TestInvoice";

    /** The directory the generated sources of the entity's package land in. */
    private static final String MODEL_DIR = "test/model/";

    /** The blocking registry contract. */
    private static final String MVC = "MvcControllerWebhookSubscription";

    /** The reactive registry contract. */
    private static final String REACTIVE = "ReactiveControllerWebhookSubscription";

    @Test
    void shouldGenerateReactiveControllerWhenTheStackDefaultIsReactive() throws IOException {

        final String controller = generate("r2dbc");

        assertThat(controller).contains(REACTIVE).doesNotContain(MVC);
    }

    @Test
    void shouldGenerateBlockingControllerWhenTheStackDefaultIsBlocking() throws IOException {

        final String controller = generate("jpa");

        assertThat(controller).contains(MVC).doesNotContain(REACTIVE);
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "jpa", "r2dbc"
    })
    void shouldMountMultiWordEntityRegistryAtItsKebabCasePluralPath(final String persistence) throws IOException {

        final String controller = generate(persistence, "TestTrackProcessing");

        assertThat(controller).contains("\"/test-track-processings\"").doesNotContain("testtrackprocessings");
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "jpa", "r2dbc"
    })
    void shouldMountSingleWordEntityRegistryAtItsPluralPath(final String persistence) throws IOException {

        final String controller = generate(persistence, INVOICE);

        assertThat(controller).contains("\"/test-invoices\"");
    }

    private static String generate(final String persistence) throws IOException {

        return generate(persistence, INVOICE);
    }

    private static String generate(final String persistence, final String name) throws IOException {

        final CompilationPaths paths = CompilationPaths.under(Files.createTempDirectory("webhook-default-it"));
        final Path source = paths.writeSource(MODEL_DIR + name + ".java", source(name));

        STACK.withOption("ultimanexus.persist.default", persistence).compile(paths, source);
        return Files.readString(paths.generatedDir().resolve(MODEL_DIR + name + "WebhookController.java"));
    }

    private static String source(final String name) {

        return "package test.model;\n\n"
            + "import java.util.UUID;\n"
            + "import org.jspecify.annotations.Nullable;\n"
            + "import dev.daymor.ultimanexus.jvm.annotation.Events;\n"
            + "import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;\n"
            + "import dev.daymor.ultimanexus.jvm.annotation.WebhookSubscribable;\n"
            + "import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;\n\n"
            + "@GenerateStack\n@Events\n@WebhookSubscribable(eventTypes = {\""
            + name
            + ".CREATED\"})\n"
            + "public record "
            + name
            + "(@Nullable UUID id, String reference) implements Identifiable<UUID> {\n\n"
            + "    @Override\n"
            + "    public int compareTo(final Identifiable<UUID> o) {\n"
            + "        return 0;\n    }\n}\n";
    }
}
