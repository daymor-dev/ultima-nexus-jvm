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
import java.util.List;

import javax.tools.Diagnostic;
import javax.tools.JavaFileObject;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import dev.daymor.ultimanexus.jvm.processor.common.kmp.KmpOutput;
import dev.daymor.ultimanexus.jvm.processor.common.testing.CompilationPaths;
import dev.daymor.ultimanexus.jvm.processor.common.testing.ProcessorCompilation;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Integration tests for the multiplatform-frontend emission channel, driven by
 * a real {@code javac} run of {@link StackProcessor}.
 *
 * <p>
 * The generated Compose screens are Kotlin written to a directory the build
 * names, so nothing in the unit tests exercises option → emitter → file on
 * disk. These tests compile a real annotated entity and assert what the
 * requested renderer actually produced — including that naming no renderer
 * produces nothing, so an existing frontend entity is unaffected.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class StackProcessorComposeFrontendIT {

    /** Runs only the stack processor over the sources it is handed, processing without compiling. */
    private static final ProcessorCompilation FRONTEND
        = ProcessorCompilation.of(StackProcessor.class).withoutSourcePath();

    /** Source package path. */
    private static final String PACKAGE_PATH = "test/model";

    /** Java file extension. */
    private static final String JAVA_EXT = ".java";

    /** The entity source class name. */
    private static final String ENTITY_CLASS = "Ticket";

    /** The directory the build names as the multiplatform source root. */
    private static final String KMP_ROOT_DIR = "kmp";

    /** The package directory the frontend lands under, relative to the named root. */
    private static final String COMPOSE_PACKAGE_PATH = "test/model/frontend/compose";

    /** The generated state-holder file. */
    private static final String STATE_FILE = "TicketScreenState.kt";

    /** The generated screen file. */
    private static final String SCREEN_FILE = "TicketScreens.kt";

    /** The subdirectory holding the always-regenerated default screens. */
    private static final String GENERATED_DIR = "generated";

    /** The generated navigation file. */
    private static final String ROUTES_FILE = "TicketRoutes.kt";

    /** The generated offline-repository file. */
    private static final String REPOSITORY_FILE = "TicketOfflineRepository.kt";

    /** The frontend declaration naming the multiplatform renderer. */
    private static final String COMPOSE_FRONTEND = "@GenerateFrontend(backends = \"compose\")";

    /** The client declaration the generated screens depend on. */
    private static final String CLIENT_DECLARATION = "@GenerateClient(service = \"ticket\")\n";

    /** An entity whose frontend names the multiplatform renderer. */
    private static final String COMPOSE_SOURCE = source(COMPOSE_FRONTEND);

    /** An entity whose multiplatform frontend also asks for an offline store. */
    private static final String OFFLINE_SOURCE = source("@GenerateFrontend(backends = \"compose\", offline = true)");

    /** An entity that asks for an offline store without the renderer that could use one. */
    private static final String OFFLINE_WITHOUT_COMPOSE_SOURCE = source("@GenerateFrontend(offline = true)");

    /** An entity whose frontend names no renderer, so it takes the in-process default. */
    private static final String DEFAULT_SOURCE = source("@GenerateFrontend");

    /** An entity naming the multiplatform renderer without the client its screens would call. */
    private static final String COMPOSE_WITHOUT_CLIENT_SOURCE = COMPOSE_SOURCE.replace(CLIENT_DECLARATION, "");

    private static String source(final String frontend) {

        return source(frontend, "(@Nullable UUID id, @NotBlank @Nullable String title, @Nullable Integer priority,\n"
            + "        @Nullable Boolean urgent)");
    }

    private static String source(final String frontend, final String components) {

        return "package test.model;\n"
            + "\n"
            + "import java.util.UUID;\n"
            + "import jakarta.validation.constraints.NotBlank;\n"
            + "import org.jspecify.annotations.Nullable;\n"
            + "import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;\n"
            + "import dev.daymor.ultimanexus.jvm.annotation.GenerateClient;\n"
            + "import dev.daymor.ultimanexus.jvm.annotation.GenerateFrontend;\n"
            + "\n"
            + "@GenerateStack\n"
            + CLIENT_DECLARATION
            + frontend
            + "\n"
            + "public record "
            + ENTITY_CLASS
            + components
            + " {\n"
            + "}\n";
    }

    @Test
    void shouldWriteBothHalvesWhenTheFrontendNamesTheMultiplatformRenderer(@TempDir final Path tempDir)
        throws IOException {

        final Path kmpRoot = tempDir.resolve(KMP_ROOT_DIR);

        compile(prepareAndWrite(tempDir, COMPOSE_SOURCE), kmpRoot);

        assertThat(kmpRoot.resolve(COMPOSE_PACKAGE_PATH).resolve(STATE_FILE))
            .as("the state holder carries the behaviour a replacement screen keeps")
            .exists();
        assertThat(kmpRoot.resolve(COMPOSE_PACKAGE_PATH).resolve(SCREEN_FILE))
            .as("the screen carries the replaceable presentation")
            .exists();
    }

    @Test
    void shouldSeparateLogicFromPresentation(@TempDir final Path tempDir) throws IOException {

        final Path kmpRoot = tempDir.resolve(KMP_ROOT_DIR);

        compile(prepareAndWrite(tempDir, COMPOSE_SOURCE), kmpRoot);

        final String state = Files.readString(kmpRoot.resolve(COMPOSE_PACKAGE_PATH).resolve(STATE_FILE));
        final String screen = Files.readString(kmpRoot.resolve(COMPOSE_PACKAGE_PATH).resolve(SCREEN_FILE));

        assertThat(state).as("the state holder owns the client call").contains("client.findAll()");
        assertThat(state).as("the state holder exposes an observable state").contains("public val state: StateFlow<");
        assertThat(screen).as("the screen holds no client of its own").doesNotContain("KmpClientTransport");
        // The write-once screen file delegates to the always-regenerated default in the .generated
        // subpackage, so it is that default which reads the state holder, not the editable file.
        final String generatedScreen = Files
            .readString(kmpRoot.resolve(COMPOSE_PACKAGE_PATH).resolve(GENERATED_DIR).resolve("Default" + SCREEN_FILE));
        assertThat(generatedScreen).as("the default screen only reads the state holder")
            .contains("state.state.collectAsState()");
        assertThat(screen).as("the editable screen delegates to the generated default")
            .contains("DefaultTicketListScreen(");
        assertThat(screen).as("the screen renders through Compose").contains("@Composable");
        assertThat(generatedScreen).as("the form submits what it collected, so the default screen can create")
            .contains("state.submit {");
        assertThat(state).as("each editable field gets an intent the screen calls back into")
            .contains("public fun editTitle(");
        assertThat(state).as("a typed field is held as typed text and parsed leniently")
            .contains("priority.toIntOrNull()");
        assertThat(state).as("a constrained field is validated before it can reach the client")
            .contains("FieldError.REQUIRED");
        assertThat(generatedScreen).as("a boolean is a checkbox, not a text field")
            .contains("Checkbox(")
            .contains("checked = form.urgent");
    }

    @Test
    void shouldMountEveryScreenIntoTheNavigationGraph(@TempDir final Path tempDir) throws IOException {

        final Path kmpRoot = tempDir.resolve(KMP_ROOT_DIR);

        compile(prepareAndWrite(tempDir, COMPOSE_SOURCE), kmpRoot);

        final String navigation = Files.readString(kmpRoot.resolve(COMPOSE_PACKAGE_PATH).resolve(ROUTES_FILE));

        assertThat(navigation).as("destinations are per entity, so two entities can share one graph")
            .contains("public object TicketRoutes");
        assertThat(navigation).as("the graph mounts all three screens")
            .contains("TicketListScreen(")
            .contains("TicketDetailScreen(")
            .contains("TicketFormScreen(");
        assertThat(navigation).as("the application owns the host and start destination, not the generator")
            .doesNotContain("NavHost(");
    }

    @Test
    void shouldWriteTheOfflineRepositoryWhenTheFrontendAskedForOne(@TempDir final Path tempDir) throws IOException {

        final Path kmpRoot = tempDir.resolve(KMP_ROOT_DIR);

        compile(prepareAndWrite(tempDir, OFFLINE_SOURCE), kmpRoot);

        final Path composePackage = kmpRoot.resolve(COMPOSE_PACKAGE_PATH);

        assertThat(composePackage.resolve(REPOSITORY_FILE)).exists();

        final String repository = Files.readString(composePackage.resolve(REPOSITORY_FILE));
        final String state = Files.readString(composePackage.resolve(STATE_FILE));

        assertThat(repository).as("binding a database vendor would put its target matrix in generated code")
            .doesNotContain("sqldelight");
        assertThat(repository).as("a create cannot be applied locally: the request is not the stored row")
            .contains("PendingWriteKind.SAVE");
        assertThat(state).as("with a store, the store is what the screen reads").contains("repository.observeAll()");
        assertThat(state).as("sync is reported apart from load, because offline they genuinely differ")
            .contains("SyncState");
    }

    @Test
    void shouldWriteNoOfflineRepositoryWhenTheFrontendDidNotAskForOne(@TempDir final Path tempDir) throws IOException {

        final Path kmpRoot = tempDir.resolve(KMP_ROOT_DIR);

        compile(prepareAndWrite(tempDir, COMPOSE_SOURCE), kmpRoot);

        assertThat(kmpRoot.resolve(COMPOSE_PACKAGE_PATH).resolve(REPOSITORY_FILE))
            .as("an entity that asked for nothing keeps the frontend it had")
            .doesNotExist();
    }

    @Test
    void shouldWriteNoOfflineRepositoryWhenNoRendererCouldUseOne(@TempDir final Path tempDir) throws IOException {

        final Path kmpRoot = tempDir.resolve(KMP_ROOT_DIR);

        compile(prepareAndWrite(tempDir, OFFLINE_WITHOUT_COMPOSE_SOURCE), kmpRoot);

        assertThat(Files.exists(kmpRoot.resolve(COMPOSE_PACKAGE_PATH)))
            .as("an in-process frontend runs beside the server and cannot lose its connection")
            .isFalse();
    }

    @Test
    void shouldEmitTheKotlinPeerForAnEnumTheScreensAndBodiesName(@TempDir final Path tempDir) throws IOException {

        final Path kmpRoot = tempDir.resolve(KMP_ROOT_DIR);
        final String entity = source(COMPOSE_FRONTEND, "(@Nullable UUID id, @Nullable Severity severity)");
        final CompilationPaths paths = prepareAndWrite(tempDir, entity);
        paths.writeSource(PACKAGE_PATH + "/Severity.java",
            "package test.model;\n\npublic enum Severity { LOW, HIGH }\n");

        compile(paths, kmpRoot);

        final Path peer = kmpRoot.resolve(PACKAGE_PATH).resolve("Severity.kt");
        assertThat(peer).as("the Java enum lives in a module the multiplatform compiler never sees").exists();
        assertThat(Files.readString(peer)).contains("public enum class Severity {")
            .contains("    LOW,")
            .contains("    HIGH,")
            .contains("@Serializable");
    }

    @Test
    void shouldSayThatOfflineWithoutTheMultiplatformRendererHasNoEffect(@TempDir final Path tempDir)
        throws IOException {

        final Path kmpRoot = tempDir.resolve(KMP_ROOT_DIR);

        final List<Diagnostic<? extends JavaFileObject>> diagnostics
            = compile(prepareAndWrite(tempDir, OFFLINE_WITHOUT_COMPOSE_SOURCE), kmpRoot);

        assertThat(diagnostics).as("a member that silently does nothing is something its author should hear about")
            .anySatisfy(diagnostic -> {

                assertThat(diagnostic.getKind()).isEqualTo(Diagnostic.Kind.NOTE);
                assertThat(diagnostic.getMessage(null)).contains("offline = true").contains("has no effect");
            });
    }

    @Test
    void shouldFailWhenTheMultiplatformRendererIsNamedWithoutClientDeclaration(@TempDir final Path tempDir)
        throws IOException {

        final Path kmpRoot = tempDir.resolve(KMP_ROOT_DIR);

        final List<Diagnostic<? extends JavaFileObject>> diagnostics
            = compile(prepareAndWrite(tempDir, COMPOSE_WITHOUT_CLIENT_SOURCE), kmpRoot);

        assertThat(diagnostics).as("the screens call the generated client; without one, emission would produce files "
            + "that fail in another toolchain without naming the cause").anySatisfy(diagnostic -> {

                assertThat(diagnostic.getKind()).isEqualTo(Diagnostic.Kind.ERROR);
                assertThat(diagnostic.getMessage(null)).contains("requires @GenerateClient");
            });
        assertThat(Files.exists(kmpRoot.resolve(COMPOSE_PACKAGE_PATH)))
            .as("a diagnosed misconfiguration must not also leave broken files behind")
            .isFalse();
    }

    @Test
    void shouldWriteNothingWhenTheFrontendDidNotNameTheMultiplatformRenderer(@TempDir final Path tempDir)
        throws IOException {

        final Path kmpRoot = tempDir.resolve(KMP_ROOT_DIR);

        compile(prepareAndWrite(tempDir, DEFAULT_SOURCE), kmpRoot);

        assertThat(Files.exists(kmpRoot.resolve(COMPOSE_PACKAGE_PATH)))
            .as("an entity taking the in-process default emits no multiplatform frontend")
            .isFalse();
    }

    @Test
    void shouldWriteNothingWhenTheBuildDidNotNameTheRoot(@TempDir final Path tempDir) throws IOException {

        compile(prepareAndWrite(tempDir, COMPOSE_SOURCE), null);

        assertThat(Files.exists(tempDir.resolve(KMP_ROOT_DIR)))
            .as("a build that did not opt in gets no multiplatform output at all")
            .isFalse();
    }

    private static CompilationPaths prepareAndWrite(final Path tempDir, final String source) throws IOException {

        final CompilationPaths paths = CompilationPaths.under(tempDir);
        paths.writeSource(PACKAGE_PATH + "/" + ENTITY_CLASS + JAVA_EXT, source);
        return paths;
    }

    private static
        List<Diagnostic<? extends JavaFileObject>> compile(final CompilationPaths paths, final @Nullable Path kmpRoot)
            throws IOException {

        if (kmpRoot == null) {

            return FRONTEND.compileAll(paths).diagnostics();
        }
        return FRONTEND.withOption(KmpOutput.OPTION, kmpRoot.toString()).compileAll(paths).diagnostics();
    }
}
