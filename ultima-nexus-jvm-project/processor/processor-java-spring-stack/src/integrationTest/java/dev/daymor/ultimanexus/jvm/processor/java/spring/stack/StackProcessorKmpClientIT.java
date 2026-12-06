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

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import dev.daymor.ultimanexus.jvm.processor.common.kmp.KmpOutput;
import dev.daymor.ultimanexus.jvm.processor.common.testing.CompilationPaths;
import dev.daymor.ultimanexus.jvm.processor.common.testing.ProcessorCompilation;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Integration tests for the multiplatform-client emission channel, driven by a
 * real {@code javac} run of {@link StackProcessor}.
 *
 * <p>
 * The multiplatform client is the one generated artefact that does not travel
 * with the rest of the stack: it is Kotlin, compiled by another toolchain, so
 * it is written to a directory the build names rather than through the filer.
 * Nothing in the unit tests exercises that path end to end — they assert the
 * rendered text, not that a file lands on disk — so these tests compile a real
 * annotated entity and assert the file the option asked for.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class StackProcessorKmpClientIT {

    /** Runs only the stack processor, processing without compiling. */
    private static final ProcessorCompilation STACK = ProcessorCompilation.of(StackProcessor.class);

    /** Source package path. */
    private static final String PACKAGE_PATH = "test/model";

    /** Java file extension. */
    private static final String JAVA_EXT = ".java";

    /** The entity source class name. */
    private static final String ENTITY_CLASS = "Voucher";

    /** The declaration of the plain list operation. */
    private static final String FIND_ALL_FUNCTION = "public suspend fun findAll(";

    /** The multiplatform client file the entity should produce. */
    private static final String CLIENT_FILE = "VoucherClient.kt";

    /** The directory the build names as the multiplatform source root. */
    private static final String KMP_ROOT_DIR = "kmp";

    /** The package directory the client lands under, relative to the named root. */
    private static final String CLIENT_PACKAGE_PATH = "test/model/client/kmp";

    /** The stack declaration of every fixture. */
    private static final String STACK_ANNOTATION = "@GenerateStack\n";

    /** An entity carrying the CRUD stack and a typed client. */
    private static final String SOURCE = "package test.model;\n"
        + "\n"
        + "import java.util.UUID;\n"
        + "import org.jspecify.annotations.Nullable;\n"
        + "import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;\n"
        + "import dev.daymor.ultimanexus.jvm.annotation.GenerateClient;\n"
        + "\n"
        + STACK_ANNOTATION
        + "@GenerateClient(service = \"voucher\")\n"
        + "public record Voucher(@Nullable UUID id, @Nullable String code) {\n"
        + "}\n";

    /** The declaration of the bulk create. */
    private static final String SAVE_ALL_FUNCTION = "public suspend fun saveAll(";

    /** The {@code @Bulk} declaration offering the bulk create. */
    private static final String BULK = "@dev.daymor.ultimanexus.jvm.annotation.Bulk(operations = "
        + "dev.daymor.ultimanexus.jvm.annotation.BulkOperation.SAVE_ALL)\n";

    /** The annotation the bulk declaration is placed before. */
    private static final String CLIENT_ANNOTATION = "@GenerateClient(";

    /** The same entity served by the reactive stack. */
    private static final String REACTIVE_SOURCE = SOURCE.replace(STACK_ANNOTATION,
        STACK_ANNOTATION
            + "@dev.daymor.ultimanexus.jvm.annotation.PersistR2dbc\n"
            + "@dev.daymor.ultimanexus.jvm.annotation.ExposeReactiveRest\n");

    @Test
    void shouldWriteTheMultiplatformClientWhereTheOptionNames(@TempDir final Path tempDir) throws IOException {

        final CompilationPaths paths = prepareAndWrite(tempDir);
        final Path kmpRoot = tempDir.resolve(KMP_ROOT_DIR);

        compile(paths, kmpRoot);

        assertThat(kmpRoot.resolve(CLIENT_PACKAGE_PATH).resolve(CLIENT_FILE))
            .as("the client lands under the named root, in its package directory")
            .exists();
    }

    @Test
    void shouldEmitKotlinClientTargetingTheMultiplatformRuntime(@TempDir final Path tempDir) throws IOException {

        final CompilationPaths paths = prepareAndWrite(tempDir);
        final Path kmpRoot = tempDir.resolve(KMP_ROOT_DIR);

        compile(paths, kmpRoot);

        final String client = Files.readString(kmpRoot.resolve(CLIENT_PACKAGE_PATH).resolve(CLIENT_FILE));

        assertThat(client).as("declares the multiplatform package").contains("package test.model.client.kmp");
        assertThat(client).as("takes the neutral transport").contains("private val transport: KmpClientTransport");
        assertThat(client).as("every sending function suspends").contains("public suspend fun ");
        // The name is declared once as SERVICE and referenced, rather than repeated at every call
        // site: the constant is what a transport registers a base URL under, so asserting the
        // literal at the call site would pin the very duplication the constant removed.
        assertThat(client).as("declares the service the annotation named")
            .contains("public const val SERVICE: String = \"voucher\"");
        assertThat(client).as("sends through the declared service").contains("service = SERVICE");
    }

    @Test
    void shouldEmitTheCollectionOperationsOnTheMultiplatformClient(@TempDir final Path tempDir) throws IOException {

        final CompilationPaths paths = prepareAndWrite(tempDir);
        final Path kmpRoot = tempDir.resolve(KMP_ROOT_DIR);

        compile(paths, kmpRoot);

        final String client = Files.readString(kmpRoot.resolve(CLIENT_PACKAGE_PATH).resolve(CLIENT_FILE));

        assertThat(client).as("the list operation reaches every target, not only the Java client")
            .contains(FIND_ALL_FUNCTION);
        assertThat(client).as("a collection response decodes through the list helper").contains("sendForList<");
        assertThat(client).as("every query parameter is optional, so an unfiltered call needs no arguments")
            .contains("page: Int? = null");
        assertThat(client).as("an omitted query parameter is dropped rather than sent as the text null")
            .contains("page?.let { \"page\" to it.toString() }");
        assertThat(client).as("the count operation reaches every target").contains("public suspend fun count(");
    }

    @Test
    void shouldEmitThePageTwinOnlyWhenTheEntityAsksForPages(@TempDir final Path tempDir) throws IOException {

        final CompilationPaths paths = CompilationPaths.under(tempDir);
        paths.writeSource(PACKAGE_PATH + "/" + ENTITY_CLASS + JAVA_EXT,
            SOURCE.replace("service = \"voucher\"", "service = \"voucher\", pages = true"));
        final Path kmpRoot = tempDir.resolve(KMP_ROOT_DIR);

        compile(paths, kmpRoot);

        final String client = Files.readString(kmpRoot.resolve(CLIENT_PACKAGE_PATH).resolve(CLIENT_FILE));

        assertThat(client).as("the twin returns the page with its total and asks the server to count")
            .contains("public suspend fun findAllPage(")
            .contains("): KmpPage<")
            .contains("listOf(\"total\" to \"true\")")
            .contains("transport.sendForPage<")
            .as("the plain list operation keeps returning the bare list")
            .contains(FIND_ALL_FUNCTION);
    }

    @Test
    void shouldNotEmitThePageTwinByDefault(@TempDir final Path tempDir) throws IOException {

        final CompilationPaths paths = prepareAndWrite(tempDir);
        final Path kmpRoot = tempDir.resolve(KMP_ROOT_DIR);

        compile(paths, kmpRoot);

        assertThat(Files.readString(kmpRoot.resolve(CLIENT_PACKAGE_PATH).resolve(CLIENT_FILE)))
            .as("an entity that did not opt in keeps the client it always had")
            .doesNotContain("findAllPage")
            .doesNotContain("KmpPage");
    }

    @Test
    void shouldWriteNothingWhenTheBuildDidNotNameTheRoot(@TempDir final Path tempDir) throws IOException {

        final CompilationPaths paths = prepareAndWrite(tempDir);

        compile(paths, null);

        assertThat(Files.exists(tempDir.resolve(KMP_ROOT_DIR)))
            .as("a build that did not opt in gets no multiplatform output at all")
            .isFalse();
    }

    @Test
    void shouldStillGenerateTheJavaClientAlongsideTheMultiplatformOne(@TempDir final Path tempDir) throws IOException {

        final CompilationPaths paths = prepareAndWrite(tempDir);
        final Path kmpRoot = tempDir.resolve(KMP_ROOT_DIR);

        compile(paths, kmpRoot);

        assertThat(paths.generatedDir().resolve("test/model/client/VoucherClient.java"))
            .as("the JVM client is unaffected by the multiplatform channel")
            .exists();
    }

    @Test
    void shouldEmitTheBulkCreateOnTheClientOfBlockingEntity(@TempDir final Path tempDir) throws IOException {

        final String client = clientOf(tempDir, withBulk(SOURCE));

        assertThat(client).as("the bulk create reaches the multiplatform client").contains(SAVE_ALL_FUNCTION);
    }

    @Test
    void shouldEmitTheSameBulkCreateOnTheClientOfReactiveEntity(@TempDir final Path tempDir) throws IOException {

        final String client = clientOf(tempDir, withBulk(REACTIVE_SOURCE));

        assertThat(client).as("a reactive entity's client offers the bulk create a blocking one does")
            .contains(SAVE_ALL_FUNCTION)
            .contains("pathTemplate = \"/vouchers/bulk\"");
    }

    @Test
    void shouldEmitNoBulkCreateWhenTheEntityDoesNotListIt(@TempDir final Path tempDir) throws IOException {

        assertThat(clientOf(tempDir, REACTIVE_SOURCE)).doesNotContain(SAVE_ALL_FUNCTION);
    }

    @Test
    void shouldEmitTheTypedAggregateBesideTheClientOfAggregatedEntity(@TempDir final Path tempDir) throws IOException {

        final String client = clientOf(tempDir, SOURCE
            .replace(STACK_ANNOTATION,
                STACK_ANNOTATION + "@dev.daymor.ultimanexus.jvm.annotation.Queryable(aggregate = true)\n")
            .replace("@Nullable String code", "@dev.daymor.ultimanexus.jvm.annotation.Groupable @Nullable String code, "
                + "@dev.daymor.ultimanexus.jvm.annotation.Aggregatable @Nullable Integer amount"));
        final String vocabulary = Files
            .readString(tempDir.resolve(KMP_ROOT_DIR).resolve(CLIENT_PACKAGE_PATH).resolve("VoucherAggregation.kt"));

        assertThat(client).contains("public suspend fun aggregate(")
            .contains("projections: List<KmpAggregateProjection<VoucherAggregateField>>,")
            .contains("groupBy: List<VoucherGroupField> = emptyList(),")
            .contains("pathTemplate = \"/vouchers/aggregate\",");
        assertThat(vocabulary).contains("AMOUNT(\"amount\")").contains("CODE(\"code\")");
    }

    private static String withBulk(final String source) {

        return source.replace(CLIENT_ANNOTATION, BULK + CLIENT_ANNOTATION);
    }

    private static String clientOf(final Path tempDir, final String source) throws IOException {

        final CompilationPaths paths = CompilationPaths.under(tempDir);
        paths.writeSource(PACKAGE_PATH + "/" + ENTITY_CLASS + JAVA_EXT, source);
        final Path kmpRoot = tempDir.resolve(KMP_ROOT_DIR);

        compile(paths, kmpRoot);

        return Files.readString(kmpRoot.resolve(CLIENT_PACKAGE_PATH).resolve(CLIENT_FILE));
    }

    private static CompilationPaths prepareAndWrite(final Path tempDir) throws IOException {

        final CompilationPaths paths = CompilationPaths.under(tempDir);
        paths.writeSource(PACKAGE_PATH + "/" + ENTITY_CLASS + JAVA_EXT, SOURCE);
        return paths;
    }

    private static void compile(final CompilationPaths paths, final @Nullable Path kmpRoot) throws IOException {

        final Path entity = paths.sourceDir().resolve(PACKAGE_PATH + "/" + ENTITY_CLASS + JAVA_EXT);

        if (kmpRoot == null) {

            STACK.compile(paths, entity);
        } else {

            STACK.withOption(KmpOutput.OPTION, kmpRoot.toString()).compile(paths, entity);
        }
    }
}
