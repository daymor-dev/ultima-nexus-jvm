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

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import dev.daymor.ultimanexus.jvm.processor.common.testing.CompilationPaths;
import dev.daymor.ultimanexus.jvm.processor.common.testing.ProcessorCompilation;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Integration tests for {@link StackProcessor} verifying that a
 * {@code @GenerateClient} entity generates a typed client in the entity's
 * {@code .client} sub-package, exposing one method per CRUD endpoint over the
 * vendor-neutral transport.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class StackProcessorClientIT {

    /** Runs only the stack processor, processing without compiling. */
    private static final ProcessorCompilation STACK = ProcessorCompilation.of(StackProcessor.class);

    /** Source package path. */
    private static final String PACKAGE_PATH = "test/model";

    /** Generated client sub-package path. */
    private static final String CLIENT_PACKAGE_PATH = "test/model/client";

    /** Java file extension. */
    private static final String JAVA_EXT = ".java";

    /** The entity source class name. */
    private static final String ENTITY_CLASS = "Voucher";

    /** The generated client class name. */
    private static final String CLIENT_CLASS = "VoucherClient";

    /** The lifecycle entity source class name. */
    private static final String LIFECYCLE_ENTITY_CLASS = "Ticket";

    /** The lifecycle generated client class name. */
    private static final String LIFECYCLE_CLIENT_CLASS = "TicketClient";

    /** The shared source header: package and the CRUD-stack + typed-client imports. */
    private static final String SOURCE_HEADER = "package test.model;\n"
        + "\n"
        + "import java.util.UUID;\n"
        + "import org.jspecify.annotations.Nullable;\n"
        + "import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;\n"
        + "import dev.daymor.ultimanexus.jvm.annotation.GenerateClient;\n";

    /** The generation trigger both entities carry. */
    private static final String GENERATE_STACK = "\n@GenerateStack\n";

    /** The frontend that makes an entity without a server stack a client of a remote one. */
    private static final String CLIENT_BOUND_FRONTEND = "\n@dev.daymor.ultimanexus.jvm.annotation.GenerateFrontend("
        + "dataAccess = dev.daymor.ultimanexus.jvm.annotation.FrontendDataAccess.CLIENT)\n";

    /** The showcase entity source carrying the full CRUD stack and a typed client. */
    private static final String SOURCE = SOURCE_HEADER
        + GENERATE_STACK
        + "@GenerateClient(service = \"voucher\")\n"
        + "public record Voucher(@Nullable UUID id, @Nullable String code) {\n"
        + "}\n";

    /** The lifecycle entity's extra imports (business action and state machine). */
    private static final String LIFECYCLE_IMPORTS = "import dev.daymor.ultimanexus.jvm.annotation.Action;\n"
        + "import dev.daymor.ultimanexus.jvm.annotation.StateMachine;\n"
        + "import dev.daymor.ultimanexus.jvm.annotation.Transition;\n";

    /** A lifecycle entity carrying a business action and a state machine, plus a typed client. */
    private static final String LIFECYCLE_SOURCE = SOURCE_HEADER
        + LIFECYCLE_IMPORTS
        + GENERATE_STACK
        + "@GenerateClient(service = \"ticket\")\n"
        + "@StateMachine(field = \"status\")\n"
        + "@Transition(from = \"OPEN\", on = \"close\", to = \"CLOSED\")\n"
        + "public record Ticket(@Nullable UUID id, @Nullable String title, @Nullable Ticket.Status status) {\n"
        + "\n"
        + "    public enum Status { OPEN, CLOSED }\n"
        + "\n"
        + "    @Action\n"
        + "    public Ticket escalate(final String reason) {\n"
        + "        return this;\n"
        + "    }\n"
        + "}\n";

    @Test
    void shouldGenerateTypedClientForGenerateClientEntity(@TempDir final Path tempDir) throws IOException {

        final CompilationPaths paths = prepareAndWrite(tempDir, ENTITY_CLASS, SOURCE);

        compile(paths, ENTITY_CLASS);

        assertThat(generated(paths, CLIENT_CLASS)).as("client lands in the .client sub-package").exists();
        final String client = read(paths, CLIENT_CLASS);
        assertThat(client).as("depends on the neutral transport").contains("ClientTransport transport");
        assertThat(client).as("targets the logical service").contains("\"voucher\"");
        assertThat(client).as("generates save").contains("ClientMethod.POST");
        assertThat(client).as("generates findById").contains("public VoucherResponse findById");
        assertThat(client).as("generates deleteById").contains("ClientMethod.DELETE");
        assertThat(client).as("generates a filtered, paged findAll")
            .contains("public ClientPage<VoucherResponse> findAll(final VoucherFilterRequest filter");
    }

    @Test
    void shouldGenerateTheAggregateAndItsRecordForClientWithoutServerStack(@TempDir final Path tempDir)
        throws IOException {

        final CompilationPaths paths
            = prepareAndWrite(tempDir, ENTITY_CLASS, SOURCE.replace(GENERATE_STACK, CLIENT_BOUND_FRONTEND));

        compile(paths, ENTITY_CLASS);

        assertThat(read(paths, CLIENT_CLASS)).as("the client offers the aggregate the remote server serves")
            .contains("public List<Map<String, Object>> aggregate(final VoucherAggregateRequest aggregate,");
        assertThat(paths.generated(PACKAGE_PATH + "/VoucherAggregateRequest" + JAVA_EXT))
            .as("the record the client takes is written by the server's own rule")
            .exists();
    }

    @Test
    void shouldGenerateActionAndTransitionMethodsForLifecycleEntity(@TempDir final Path tempDir) throws IOException {

        final CompilationPaths paths = prepareAndWrite(tempDir, LIFECYCLE_ENTITY_CLASS, LIFECYCLE_SOURCE);

        compile(paths, LIFECYCLE_ENTITY_CLASS);

        assertThat(generated(paths, LIFECYCLE_CLIENT_CLASS)).as("lifecycle client is generated").exists();
        final String client = read(paths, LIFECYCLE_CLIENT_CLASS);
        assertThat(client).as("generates the business action taking its command body")
            .contains("public TicketResponse escalate(final UUID id, final TicketEscalateCommand body)");
        assertThat(client).as("generates the available-transitions probe")
            .contains("public List<String> availableTransitions(final UUID id)");
        assertThat(client).as("generates the type-level transition fire method")
            .contains("public TicketResponse close(final UUID id)");
        assertThat(client).as("the fire method targets the resource-prefixed kebab event path")
            .contains("\"/tickets/{id}/close\"");
    }

    private static CompilationPaths prepareAndWrite(final Path tempDir, final String entityClass, final String source)
        throws IOException {

        final CompilationPaths paths = CompilationPaths.under(tempDir);
        paths.writeSource(PACKAGE_PATH + "/" + entityClass + JAVA_EXT, source);
        return paths;
    }

    private static Path generated(final CompilationPaths paths, final String simpleName) {

        return paths.generated(CLIENT_PACKAGE_PATH + "/" + simpleName + JAVA_EXT);
    }

    private static String read(final CompilationPaths paths, final String simpleName) throws IOException {

        return paths.readGenerated(CLIENT_PACKAGE_PATH + "/" + simpleName + JAVA_EXT);
    }

    private static void compile(final CompilationPaths paths, final String entityClass) throws IOException {

        STACK.compile(paths, paths.sourceDir().resolve(PACKAGE_PATH + "/" + entityClass + JAVA_EXT));
    }
}
