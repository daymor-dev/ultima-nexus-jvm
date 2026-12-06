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

import javax.tools.Diagnostic;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import dev.daymor.ultimanexus.jvm.processor.common.testing.CompilationPaths;
import dev.daymor.ultimanexus.jvm.processor.common.testing.CompilationResult;
import dev.daymor.ultimanexus.jvm.processor.common.testing.ProcessorCompilation;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Integration tests for {@link StackProcessor} covering the
 * {@link dev.daymor.ultimanexus.jvm.annotation.Queryable#pagination()}
 * attribute and the {@code FIND_ALL} operation wiring across
 * every hexagonal layer.
 *
 * <p>
 * Because {@code FIND_ALL} is part of the default
 * {@code CrudOperation[]} on {@code @GenerateStack}, the paginated
 * {@code findAll} surface is emitted even without an explicit
 * {@code @Queryable}. Explicit {@code @Queryable(pagination = "OFFSET")}
 * and {@code @Queryable(pagination = "CURSOR")} both produce the
 * same generated controller / service / repository chain — cursor
 * vs offset is selected at runtime by the
 * {@code PageRequestArgumentResolver} based on whether
 * {@code ?after} or {@code ?before} are present on the request.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class StackProcessorPaginationIT {

    /** Runs only the stack processor, processing without compiling. */
    private static final ProcessorCompilation STACK = ProcessorCompilation.of(StackProcessor.class);

    /** Test package path. */
    private static final String PACKAGE_PATH = "test/model";

    /** Java file extension. */
    private static final String JAVA_EXT = ".java";

    /** Test class name. */
    private static final String TEST_CLASS = "TestCompany";

    /** Repository file suffix. */
    private static final String REPOSITORY_SUFFIX = "Repository";

    /** OutputPort file suffix. */
    private static final String OUTPUT_PORT_SUFFIX = "OutputPort";

    /** PersistenceAdapter file suffix. */
    private static final String PERSISTENCE_ADAPTER_SUFFIX = "PersistenceAdapter";

    /** Service file suffix. */
    private static final String SERVICE_SUFFIX = "Service";

    /** InputAdapter file suffix. */
    private static final String INPUT_ADAPTER_SUFFIX = "InputAdapter";

    /** Controller file suffix. */
    private static final String CONTROLLER_SUFFIX = "Controller";

    /** Pagination contract package. */
    private static final String PAGINATION_CONTRACT = "application.contract.pagination";

    /** {@code RepositoryFindAllFiltered} parameterized superinterface marker. */
    private static final String REPOSITORY_FIND_ALL = "RepositoryFindAllFiltered<";

    /** {@code ServiceFindAllFiltered} parameterized superinterface marker. */
    private static final String SERVICE_FIND_ALL = "ServiceFindAllFiltered<";

    /** {@code MvcControllerFindAllFiltered} parameterized superinterface marker. */
    private static final String MVC_CONTROLLER_FIND_ALL = "MvcControllerFindAllFiltered<";

    /** Source-level {@code @GenerateStack} annotation block. */
    private static final String AT_GENERATE_CRUD = "@GenerateStack";

    /** Annotation pair prefix combining {@code @GenerateStack} with {@code @Queryable(pagination = ...)}. */
    private static final String CRUD_QUERYABLE_PREFIX = AT_GENERATE_CRUD + "\n@Queryable(pagination = \"";

    /** Closing delimiter for the {@code @Queryable(pagination = "...")} attribute. */
    private static final String QUERYABLE_PAGINATION_SUFFIX = "\")";

    /** The {@code OFFSET} pagination mode literal. */
    private static final String MODE_OFFSET = "OFFSET";

    /** The {@code CURSOR} pagination mode literal. */
    private static final String MODE_CURSOR = "CURSOR";

    /** A bogus pagination mode used to exercise the unknown-mode path. */
    private static final String MODE_UNKNOWN_KEYSET = "KEYSET";

    @Test
    @DisplayName("@GenerateStack emits RepositoryFindAll on the generated repository")
    void shouldEmitRepositoryFindAllSuperinterface(@TempDir final Path tempDir) throws IOException {

        final CompilationPaths paths = CompilationPaths.under(tempDir);
        final Path sourceFile = writeTestSource(paths, AT_GENERATE_CRUD);

        STACK.compile(paths, sourceFile);

        final String repo = readGenerated(paths, REPOSITORY_SUFFIX);
        assertThat(repo).contains(REPOSITORY_FIND_ALL);
        assertThat(repo).contains("infrastructure.spring.data.filter.RepositoryFindAllFiltered");
    }

    @Test
    @DisplayName("@GenerateStack emits findAll(FindAllQuery<E>) returning framework Page<E> "
        + "with the surface on the output port and the body on the persistence adapter")
    void shouldEmitFrameworkPaginationTypesOnOutputPort(@TempDir final Path tempDir) throws IOException {

        final CompilationPaths paths = CompilationPaths.under(tempDir);
        final Path sourceFile = writeTestSource(paths, AT_GENERATE_CRUD);

        STACK.compile(paths, sourceFile);

        final String op = readGenerated(paths, OUTPUT_PORT_SUFFIX);
        assertThat(op).contains("OutputPortFindAllFiltered<");

        final String adapter = readGenerated(paths, PERSISTENCE_ADAPTER_SUFFIX);
        assertThat(adapter).contains(PAGINATION_CONTRACT + ".FindAllQuery");
        assertThat(adapter).contains(PAGINATION_CONTRACT + ".Page");
        assertThat(adapter).contains("findAll(");
    }

    @Test
    @DisplayName("@GenerateStack emits ServiceFindAll on the generated service")
    void shouldEmitServiceFindAllSuperinterface(@TempDir final Path tempDir) throws IOException {

        final CompilationPaths paths = CompilationPaths.under(tempDir);
        final Path sourceFile = writeTestSource(paths, AT_GENERATE_CRUD);

        STACK.compile(paths, sourceFile);

        final String svc = readGenerated(paths, SERVICE_SUFFIX);
        assertThat(svc).contains(SERVICE_FIND_ALL);
        assertThat(svc).contains("getOutputPortFindAllFiltered");
    }

    @Test
    @DisplayName("@GenerateStack emits InputAdapterFindAll with Adaptable pipeline on the input adapter")
    void shouldEmitInputAdapterFindAllWithAdaptablePipeline(@TempDir final Path tempDir) throws IOException {

        final CompilationPaths paths = CompilationPaths.under(tempDir);
        final Path sourceFile = writeTestSource(paths, AT_GENERATE_CRUD);

        STACK.compile(paths, sourceFile);

        final String adapter = readGenerated(paths, INPUT_ADAPTER_SUFFIX);
        assertThat(adapter).contains("InputAdapterFindAllFiltered<");
        assertThat(adapter).contains("findAllFilteredOutputAdapters");
        assertThat(adapter).contains("getInputPortFindAllFiltered");
    }

    @Test
    @DisplayName("@GenerateStack emits MvcControllerFindAll on the controller with the FindAllQuery binding")
    void shouldEmitMvcControllerFindAllOnController(@TempDir final Path tempDir) throws IOException {

        final CompilationPaths paths = CompilationPaths.under(tempDir);
        final Path sourceFile = writeTestSource(paths, AT_GENERATE_CRUD);

        STACK.compile(paths, sourceFile);

        final String controller = readGenerated(paths, CONTROLLER_SUFFIX);
        assertThat(controller).contains(MVC_CONTROLLER_FIND_ALL);
        assertThat(controller).contains("getInputAdapterFindAllFiltered");
    }

    @Test
    @DisplayName("@Queryable(pagination = \"OFFSET\") produces the same codegen as plain @GenerateStack")
    void shouldAcceptExplicitOffsetPaginationAttribute(@TempDir final Path tempDir) throws IOException {

        final CompilationPaths paths = CompilationPaths.under(tempDir);
        final Path sourceFile
            = writeTestSource(paths, CRUD_QUERYABLE_PREFIX + MODE_OFFSET + QUERYABLE_PAGINATION_SUFFIX, true);

        STACK.compile(paths, sourceFile);

        assertThat(readGenerated(paths, REPOSITORY_SUFFIX)).contains(REPOSITORY_FIND_ALL);
        assertThat(readGenerated(paths, SERVICE_SUFFIX)).contains(SERVICE_FIND_ALL);
        assertThat(readGenerated(paths, CONTROLLER_SUFFIX)).contains(MVC_CONTROLLER_FIND_ALL);
    }

    @Test
    @DisplayName("@Queryable(pagination = \"CURSOR\") generates the same chain as offset")
    void shouldGenerateFindAllChainForCursorPagination(@TempDir final Path tempDir) throws IOException {

        final CompilationPaths paths = CompilationPaths.under(tempDir);
        final Path sourceFile
            = writeTestSource(paths, CRUD_QUERYABLE_PREFIX + MODE_CURSOR + QUERYABLE_PAGINATION_SUFFIX, true);

        STACK.compile(paths, sourceFile);

        assertThat(readGenerated(paths, REPOSITORY_SUFFIX)).contains(REPOSITORY_FIND_ALL);
        assertThat(readGenerated(paths, SERVICE_SUFFIX)).contains(SERVICE_FIND_ALL);
        assertThat(readGenerated(paths, CONTROLLER_SUFFIX)).contains(MVC_CONTROLLER_FIND_ALL);
    }

    @Test
    @DisplayName("@Queryable(pagination = \"UNKNOWN\") is rejected with a clear compile error")
    void shouldRejectUnknownPaginationModeWithClearError(@TempDir final Path tempDir) throws IOException {

        final CompilationPaths paths = CompilationPaths.under(tempDir);
        final Path sourceFile
            = writeTestSource(paths, CRUD_QUERYABLE_PREFIX + MODE_UNKNOWN_KEYSET + QUERYABLE_PAGINATION_SUFFIX, true);

        final CompilationResult result = STACK.compile(paths, sourceFile);

        assertThat(result.diagnostics()).anyMatch(d -> d.getKind() == Diagnostic.Kind.ERROR
            && d.getMessage(null).contains(MODE_UNKNOWN_KEYSET)
            && d.getMessage(null).contains("unknown pagination mode"));
    }

    private static String testSource(final String annotationBlock, final boolean withQueryableImport) {

        final String extraImport;

        if (withQueryableImport) {

            extraImport = "import dev.daymor.ultimanexus.jvm.annotation.Queryable;\n";
        } else {

            extraImport = "";
        }
        return "package test.model;\n"
            + "\n"
            + "import java.util.UUID;\n"
            + "import org.jspecify.annotations.Nullable;\n"
            + "import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;\n"
            + "import dev.daymor.ultimanexus.jvm.annotation.GenerateDto;\n"
            + "import dev.daymor.ultimanexus.jvm.annotation.GenerateDtoMode;\n"
            + extraImport
            + "import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;\n"
            + "\n"
            + annotationBlock
            + "\n"
            + "@GenerateDto(mode = GenerateDtoMode.NONE)\n"
            + "public record TestCompany(\n"
            + "    @Nullable UUID id,\n"
            + "    @Nullable String name\n"
            + ") implements Identifiable<UUID> {\n"
            + "\n"
            + "    @Override\n"
            + "    public int compareTo(final Identifiable<UUID> o) {\n"
            + "        return 0;\n"
            + "    }\n"
            + "}\n";
    }

    private static Path writeTestSource(final CompilationPaths paths, final String annotationBlock) throws IOException {

        return writeTestSource(paths, annotationBlock, false);
    }

    private static Path writeTestSource(
        final CompilationPaths paths, final String annotationBlock, final boolean withQueryableImport)
        throws IOException {

        return paths.writeSource(PACKAGE_PATH + "/" + TEST_CLASS + JAVA_EXT,
            testSource(annotationBlock, withQueryableImport));
    }

    private static String readGenerated(final CompilationPaths paths, final String suffix) throws IOException {

        final String relativePath = PACKAGE_PATH + "/" + TEST_CLASS + suffix + JAVA_EXT;
        assertThat(paths.generated(relativePath)).exists();
        return paths.readGenerated(relativePath);
    }
}
