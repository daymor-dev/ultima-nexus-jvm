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
import java.io.StringWriter;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

import javax.tools.Diagnostic;
import javax.tools.DiagnosticCollector;
import javax.tools.JavaCompiler;
import javax.tools.JavaFileObject;
import javax.tools.SimpleJavaFileObject;
import javax.tools.ToolProvider;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Runs {@link StackProcessor} on a {@code @TenantScoped} probe entity on every store and proves the scope is refused
 * at compile time wherever no store confines the rows by tenant, and accepted where one does: on JPA, where
 * Hibernate confines them, and on Spring Data JDBC, jOOQ and R2DBC, whose generated adapters state the tenant column
 * under the row-level strategy and run on the tenant's routed schema under the schema strategy.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class StackProcessorTenantBackendTest {

    /** The words every tenancy refusal states. */
    private static final String REFUSAL = "cannot be applied to";

    /** The store every refusal names as the remedy, and the one the accepted probe declares. */
    private static final String PERSIST_JPA = "@PersistJpa";

    /**
     * The stack every probe generates. It generates no update or patch, which would ask the record for a builder
     * this probe does not need.
     */
    private static final String STACK = "@GenerateStack(operations = {CrudOperation.SAVE, CrudOperation.FIND_BY_ID, "
        + "CrudOperation.FIND_ALL, CrudOperation.DELETE_BY_ID})";

    /** The directory the processor writes its sources to. */
    private static final String GENERATED_DIR = "generated";

    /** The default, row-level tenant scope. */
    private static final String ROW_LEVEL = "@TenantScoped";

    /** The generated adapter. */
    private static final String ADAPTER = "InvoicePersistenceAdapter.java";

    /** The generated entity. */
    private static final String ENTITY = "InvoiceEntity.java";

    /** The schema-isolated tenant scope. */
    private static final String SCHEMA_SCOPE = "@TenantScoped(strategy = \"SCHEMA\")";

    /** The Spring Data JDBC store. */
    private static final String PERSIST_JDBC = "@PersistJdbc";

    /** The R2DBC store on the reactive transport. */
    private static final String PERSIST_R2DBC = "@PersistR2dbc @ExposeReactiveRest";

    /** The template assignment of a JDBC adapter that guards its aggregate template. */
    private static final String CONFINED_TEMPLATE = "this.template = this.tenancy.confine(aggregateTemplate);";

    /** The marker of the JDBC tenant column. */
    private static final String JDBC_TENANT_COLUMN = "@JdbcTenantColumn";

    /** The marker of the R2DBC tenant column. */
    private static final String R2DBC_TENANT_COLUMN = "@R2dbcTenantColumn";

    /** What an assertion on the tenant column says. */
    private static final String MAPS_TENANT_COLUMN = "the entity maps the tenant column";

    /** What an assertion on a schema-routed adapter says. */
    private static final String NO_PREDICATE
        = "the adapter states no predicate and refuses a statement with no tenant bound";

    /** What an assertion on a schema-isolated entity says. */
    private static final String NO_TENANT_COLUMN = "the tenant's schema holds no tenant column";

    /** The location of the probe source. */
    private static final URI PROBE_URI = URI.create("string:///probe/Invoice.java");

    @Test
    void shouldGenerateTenantConfinedAdapterWhenStoreIsR2dbc(@TempDir final Path directory) throws IOException {

        // Arrange
        final String probe = probeSource(ROW_LEVEL, PERSIST_R2DBC);

        // Act
        final List<String> errors = errorsOnProbe(process(probe, directory));

        // Assert
        assertThat(errors).isEmpty();
        assertThat(generated(directory, ADAPTER))
            .as("the adapter states the tenant of the subscribing pipeline in every statement")
            .contains("this.template = R2dbcTenancy.rowLevel(tenantContext).confine(entityTemplate);");
        assertThat(generated(directory, ENTITY)).as(MAPS_TENANT_COLUMN).contains(R2DBC_TENANT_COLUMN);
    }

    @Test
    void shouldGenerateSchemaRoutedAdapterWhenStoreIsR2dbcUnderTheSchemaStrategy(@TempDir final Path directory)
        throws IOException {

        // Arrange
        final String probe = probeSource(SCHEMA_SCOPE, PERSIST_R2DBC);

        // Act
        final List<String> errors = errorsOnProbe(process(probe, directory));

        // Assert
        assertThat(errors).isEmpty();
        assertThat(generated(directory, ADAPTER)).as(NO_PREDICATE)
            .contains(
                "this.template = R2dbcTenancy.schema(tenantContext, InvoiceEntity.class).confine(entityTemplate);");
        assertThat(generated(directory, ENTITY)).as(NO_TENANT_COLUMN).doesNotContain(R2DBC_TENANT_COLUMN);
    }

    @Test
    void shouldAcceptTenantScopeWhenStoreIsJpa(@TempDir final Path directory) throws IOException {

        // Arrange
        final String probe = probeSource(ROW_LEVEL, PERSIST_JPA);

        // Act
        final List<String> errors = errorsOnProbe(process(probe, directory));

        // Assert
        assertThat(errors).noneSatisfy(message -> assertThat(message).contains(REFUSAL));
        assertThat(errors).isEmpty();
    }

    @Test
    void shouldGenerateTenantConfinedAdapterWhenStoreIsJdbc(@TempDir final Path directory) throws IOException {

        // Arrange
        final String probe = probeSource(ROW_LEVEL, PERSIST_JDBC);

        // Act
        final List<String> errors = errorsOnProbe(process(probe, directory));

        // Assert
        assertThat(errors).isEmpty();
        assertThat(generated(directory, ADAPTER)).as("the adapter states the request's tenant in every statement")
            .contains("this.tenancy = JdbcTenancy.of(tenantContext);")
            .contains(CONFINED_TEMPLATE);
        assertThat(generated(directory, ENTITY)).as(MAPS_TENANT_COLUMN).contains(JDBC_TENANT_COLUMN);
    }

    @Test
    void shouldGenerateSchemaRoutedAdapterWhenStoreIsJdbcUnderTheSchemaStrategy(@TempDir final Path directory)
        throws IOException {

        // Arrange
        final String probe = probeSource(SCHEMA_SCOPE, PERSIST_JDBC);

        // Act
        final List<String> errors = errorsOnProbe(process(probe, directory));

        // Assert
        assertThat(errors).isEmpty();
        assertThat(generated(directory, ADAPTER)).as(NO_PREDICATE)
            .contains("this.tenancy = JdbcTenancy.schema(tenantContext);")
            .contains(CONFINED_TEMPLATE)
            .contains("jdbcOperations = this.tenancy.confine(namedJdbcOperations);");
        assertThat(generated(directory, ENTITY)).as(NO_TENANT_COLUMN).doesNotContain(JDBC_TENANT_COLUMN);
    }

    @Test
    void shouldGenerateSchemaRoutedAdapterWhenStoreIsJooqUnderTheSchemaStrategy(@TempDir final Path directory)
        throws IOException {

        // Arrange
        final String probe = probeSource(SCHEMA_SCOPE, "@PersistJooq");

        // Act
        final List<String> errors = errorsOnProbe(process(probe, directory));

        // Assert
        assertThat(errors).isEmpty();
        assertThat(generated(directory, ADAPTER))
            .as("the adapter runs through a context that refuses a connection with no tenant bound")
            .contains("this.tenancy = JooqTenancy.schema(tenantContext);")
            .contains("final DSLContext dsl = this.tenancy.confine(injectedDsl);")
            .doesNotContain("TENANT_ID");
    }

    private static String probeSource(final String scope, final String declaration) {

        return String.join("\n", "package probe;", "import java.util.UUID;",
            "import dev.daymor.ultimanexus.jvm.annotation.CrudOperation;",
            "import dev.daymor.ultimanexus.jvm.annotation.ExposeReactiveRest;",
            "import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;",
            "import dev.daymor.ultimanexus.jvm.annotation.PersistJdbc;",
            "import dev.daymor.ultimanexus.jvm.annotation.PersistJooq;",
            "import dev.daymor.ultimanexus.jvm.annotation.PersistJpa;",
            "import dev.daymor.ultimanexus.jvm.annotation.PersistR2dbc;",
            "import dev.daymor.ultimanexus.jvm.annotation.TenantScoped;",
            "import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;", STACK, scope, declaration,
            "public record Invoice(UUID id, String label) implements Identifiable<UUID> {",
            "    @Override public UUID getId() { return id; }", "}");
    }

    private static String generated(final Path directory, final String fileName) throws IOException {

        try (Stream<Path> files = Files.walk(directory.resolve(GENERATED_DIR))) {

            final Path found = files.filter(file -> file.getFileName().toString().equals(fileName))
                .findFirst()
                .orElseThrow(() -> new AssertionError(fileName + " was not generated"));

            return Files.readString(found);
        }
    }

    private static DiagnosticCollector<JavaFileObject> process(final String code, final Path directory)
        throws IOException {

        final JavaCompiler compiler = ToolProvider.getSystemJavaCompiler();
        final Path sources = Files.createDirectories(directory.resolve(GENERATED_DIR));
        final Path classes = Files.createDirectories(directory.resolve("classes"));
        final JavaFileObject source = new SimpleJavaFileObject(PROBE_URI, JavaFileObject.Kind.SOURCE) {

            @Override
            public CharSequence getCharContent(final boolean ignoreEncodingErrors) {

                return code;
            }
        };
        final DiagnosticCollector<JavaFileObject> diagnostics = new DiagnosticCollector<>();
        final JavaCompiler.CompilationTask task
            = compiler.getTask(new StringWriter(), null, diagnostics, List.of("-proc:only", "-s", sources.toString(),
                "-d", classes.toString(), "-classpath", System.getProperty("java.class.path")), null, List.of(source));
        task.setProcessors(List.of(new StackProcessor()));
        task.call();
        return diagnostics;
    }

    // The generated sources refer to framework runtime types this test does not put on the classpath; only what the
    // processor reports against the probe itself is the verdict on the declaration.
    private static List<String> errorsOnProbe(final DiagnosticCollector<JavaFileObject> diagnostics) {

        return diagnostics.getDiagnostics()
            .stream()
            .filter(diagnostic -> diagnostic.getKind() == Diagnostic.Kind.ERROR)
            .filter(diagnostic -> diagnostic.getSource() != null && PROBE_URI.equals(diagnostic.getSource().toUri()))
            .map(diagnostic -> diagnostic.getMessage(null))
            .toList();
    }
}
