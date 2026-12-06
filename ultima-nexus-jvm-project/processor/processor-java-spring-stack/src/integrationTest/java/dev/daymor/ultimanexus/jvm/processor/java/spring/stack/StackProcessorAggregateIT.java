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
 * Integration tests for {@link StackProcessor} covering the
 * {@link dev.daymor.ultimanexus.jvm.annotation.Queryable#aggregate()}
 * attribute and the {@code AGGREGATE} operation wiring across
 * every hexagonal layer.
 *
 * <p>
 * Verifies that {@code @Queryable(aggregate = true)} combined with
 * per-property {@code @Aggregatable} / {@code @Groupable} markers
 * produces (1) a typed {@code {Entity}AggregateRequest} record
 * implementing {@code TypedAggregateRequest}
 * with the expected allowlist constants, and (2) the aggregate
 * superinterfaces wired through repository, output port, service,
 * input adapter, and controller.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class StackProcessorAggregateIT {

    /** Runs only the stack processor, processing without compiling. */
    private static final ProcessorCompilation STACK = ProcessorCompilation.of(StackProcessor.class);

    /** Test package path. */
    private static final String PACKAGE_PATH = "test/model";

    /** Java file extension. */
    private static final String JAVA_EXT = ".java";

    /** Test class name. */
    private static final String TEST_CLASS = "TestCompany";

    /** Generated record file suffix. */
    private static final String AGGREGATE_REQUEST_SUFFIX = "AggregateRequest";

    /** Generated repository file suffix. */
    private static final String REPOSITORY_SUFFIX = "Repository";

    /** Generated output-port file suffix. */
    private static final String OUTPUT_PORT_SUFFIX = "OutputPort";

    /** Generated service file suffix. */
    private static final String SERVICE_SUFFIX = "Service";

    /** Generated input-adapter file suffix. */
    private static final String INPUT_ADAPTER_SUFFIX = "InputAdapter";

    /** Generated controller file suffix. */
    private static final String CONTROLLER_SUFFIX = "Controller";

    /** Aggregate-chain marker emitted on the repository. */
    private static final String REPOSITORY_AGGREGATE_FILTERED = "RepositoryAggregateFiltered<";

    /** Aggregate-chain marker emitted on the output port. */
    private static final String OUTPUT_PORT_AGGREGATE_FILTERED = "OutputPortAggregateFiltered<";

    /** Aggregate-chain marker emitted on the service. */
    private static final String SERVICE_AGGREGATE_FILTERED = "ServiceAggregateFiltered<";

    /** Aggregate-chain marker emitted on the input adapter. */
    private static final String INPUT_ADAPTER_MARKER = "InputAdapterAggregateFiltered<";

    /** Aggregate-chain marker emitted on the controller. */
    private static final String MVC_CONTROLLER_MARKER = "MvcControllerAggregateFiltered<";

    /** Common record body — fixed compareTo implementation used by every fixture. */
    private static final String RECORD_FOOTER
        = ") implements Identifiable<UUID> {\n\n    @Override\n    public int compareTo(final Identifiable<UUID> o) {\n"
            + "        return 0;\n    }\n}\n";

    /** The {@code @Groupable} import line the reactive fixture anchors its extra imports on. */
    private static final String GROUPABLE_IMPORT = "import dev.daymor.ultimanexus.jvm.annotation.Groupable;\n";

    /** Record components carrying one groupable and one aggregatable field. */
    private static final String AGGREGATE_BODY = ",\n    @Nullable String name,\n"
        + "    @Groupable @Nullable String status,\n    @Aggregatable @Nullable BigDecimal revenue\n";

    /** Common imports + annotations + record opening shared across all aggregate-enabled fixtures. */
    private static final String AGGREGATE_PREAMBLE = "package test.model;\n\nimport java.math.BigDecimal;\n"
        + "import java.util.UUID;\nimport org.jspecify.annotations.Nullable;\n"
        + "import dev.daymor.ultimanexus.jvm.annotation.Aggregatable;\n"
        + "import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;\n"
        + "import dev.daymor.ultimanexus.jvm.annotation.GenerateDto;\n"
        + "import dev.daymor.ultimanexus.jvm.annotation.GenerateDtoMode;\n"
        + GROUPABLE_IMPORT
        + "import dev.daymor.ultimanexus.jvm.annotation.Queryable;\n"
        + "import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;\n\n@GenerateStack\n"
        + "@GenerateDto(mode = GenerateDtoMode.NONE)\n"
        + "@Queryable(filterable = true, aggregate = true)\npublic record TestCompany(\n    @Nullable UUID id";

    @Test
    @DisplayName("@Queryable(aggregate = true) emits the typed AggregateRequest record with allowlist constants")
    void shouldEmitTypedAggregateRequestRecord(@TempDir final Path tempDir) throws IOException {

        final CompilationPaths paths = CompilationPaths.under(tempDir);
        final Path sourceFile = writeAggregateSource(paths);

        STACK.compile(paths, sourceFile);

        final String record = readGenerated(paths, AGGREGATE_REQUEST_SUFFIX);
        assertThat(record).contains("public record TestCompanyAggregateRequest");
        assertThat(record).contains("implements TypedAggregateRequest {");
        assertThat(record).contains("@Nullable List<String> aggregate");
        assertThat(record).contains("@Nullable List<String> groupBy");
        assertThat(record).contains("private static final Set<String> AGGREGATABLE_FIELDS = Set.of(\"revenue\");");
        assertThat(record).contains("private static final Set<String> GROUPABLE_FIELDS = Set.of(\"status\");");
        assertThat(record).contains("public AggregateRequest toAggregateRequest()");
    }

    @Test
    @DisplayName("@Queryable(aggregate = true) wires the aggregate chain across all hexagonal layers")
    void shouldWireAggregateChainAcrossLayers(@TempDir final Path tempDir) throws IOException {

        final CompilationPaths paths = CompilationPaths.under(tempDir);
        final Path sourceFile = writeAggregateSource(paths);

        STACK.compile(paths, sourceFile);

        assertThat(readGenerated(paths, REPOSITORY_SUFFIX)).contains(REPOSITORY_AGGREGATE_FILTERED);
        assertThat(readGenerated(paths, OUTPUT_PORT_SUFFIX)).contains(OUTPUT_PORT_AGGREGATE_FILTERED);
        assertThat(readGenerated(paths, SERVICE_SUFFIX)).contains(SERVICE_AGGREGATE_FILTERED);
        assertThat(readGenerated(paths, INPUT_ADAPTER_SUFFIX)).contains(INPUT_ADAPTER_MARKER);
        assertThat(readGenerated(paths, CONTROLLER_SUFFIX)).contains(MVC_CONTROLLER_MARKER);
    }

    @Test
    @DisplayName("@Queryable(aggregate = true) emits empty allowlists when no marker annotations present")
    void shouldEmitEmptyAllowlistsWhenNoMarkersPresent(@TempDir final Path tempDir) throws IOException {

        final CompilationPaths paths = CompilationPaths.under(tempDir);
        final Path sourceFile = writeTestSource(paths, aggregateNoMarkersSource());

        STACK.compile(paths, sourceFile);

        final String record = readGenerated(paths, AGGREGATE_REQUEST_SUFFIX);
        assertThat(record).contains("private static final Set<String> AGGREGATABLE_FIELDS = Set.of();");
        assertThat(record).contains("private static final Set<String> GROUPABLE_FIELDS = Set.of();");
    }

    @Test
    @DisplayName("@Queryable(aggregate = true) on a reactive entity wires the aggregate chain over R2DBC")
    void shouldWireReactiveAggregateChainWhenEntityIsReactive(@TempDir final Path tempDir) throws IOException {

        final CompilationPaths paths = CompilationPaths.under(tempDir);
        final Path sourceFile = writeTestSource(paths, reactiveAggregateSource());

        STACK.compile(paths, sourceFile);

        final String chain = readGenerated(paths, OUTPUT_PORT_SUFFIX)
            + readGenerated(paths, "PersistenceAdapter")
            + readGenerated(paths, SERVICE_SUFFIX)
            + readGenerated(paths, CONTROLLER_SUFFIX);
        assertThat(chain).contains("ReactiveOutputPortAggregateFiltered<UUID>")
            .contains("aggregateExecutor.aggregate(aggregate, filter)")
            .contains("ReactiveServiceAggregateFiltered<UUID>")
            .contains("ReactiveControllerAggregateFiltered<TestCompanyFilterRequest, TestCompanyAggregateRequest,");
    }

    private static Path writeAggregateSource(final CompilationPaths paths) throws IOException {

        return writeTestSource(paths, AGGREGATE_PREAMBLE + AGGREGATE_BODY + RECORD_FOOTER);
    }

    private static Path writeTestSource(final CompilationPaths paths, final String source) throws IOException {

        return paths.writeSource(PACKAGE_PATH + "/" + TEST_CLASS + JAVA_EXT, source);
    }

    private static String reactiveAggregateSource() {

        final String reactivePreamble = AGGREGATE_PREAMBLE
            .replace(GROUPABLE_IMPORT,
                GROUPABLE_IMPORT
                    + "import dev.daymor.ultimanexus.jvm.annotation.PersistR2dbc;\n"
                    + "import dev.daymor.ultimanexus.jvm.annotation.ExposeReactiveRest;\n")
            .replace("@GenerateStack\n", "@GenerateStack\n@PersistR2dbc\n@ExposeReactiveRest\n");
        return reactivePreamble + AGGREGATE_BODY + RECORD_FOOTER;
    }

    private static String aggregateNoMarkersSource() {

        final String body = ",\n    @Nullable String name\n";
        return AGGREGATE_PREAMBLE + body + RECORD_FOOTER;
    }

    private static String readGenerated(final CompilationPaths paths, final String suffix) throws IOException {

        final String relativePath = PACKAGE_PATH + "/" + TEST_CLASS + suffix + JAVA_EXT;
        assertThat(paths.generated(relativePath)).exists();
        return paths.readGenerated(relativePath);
    }
}
