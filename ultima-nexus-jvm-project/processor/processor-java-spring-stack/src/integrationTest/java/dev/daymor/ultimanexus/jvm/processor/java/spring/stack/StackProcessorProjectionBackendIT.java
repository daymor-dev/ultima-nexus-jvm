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
import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import dev.daymor.ultimanexus.jvm.processor.common.testing.CompilationPaths;
import dev.daymor.ultimanexus.jvm.processor.common.testing.ProcessorCompilation;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Integration tests for the backend check of {@link ProjectionPrecondition}: named projections have a runtime
 * on JPA and on R2DBC, so an entity on Spring Data JDBC or jOOQ is refused with an error naming the store, a JPA or
 * R2DBC entity is accepted, and an R2DBC projection component must be a column of the entity's own row that is not
 * read-restricted.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class StackProcessorProjectionBackendIT {

    /** Runs only the stack processor, processing without compiling. */
    private static final ProcessorCompilation STACK = ProcessorCompilation.of(StackProcessor.class);

    /** Message fragment every backend refusal carries. */
    private static final String REFUSAL = "@Queryable(projections = ...) on entity Company is not supported on ";

    /** Package and UUID import shared by every fixture source. */
    private static final String HEADER = "package test.model;\n\nimport java.util.UUID;\n";

    /** The R2DBC persistence annotations of a fixture. */
    private static final String R2DBC_PERSIST = "@PersistR2dbc\n@ExposeReactiveRest\n";

    /** The imports of {@link #R2DBC_PERSIST}. */
    private static final String R2DBC_IMPORTS = "import dev.daymor.ultimanexus.jvm.annotation.PersistR2dbc;\n"
        + "import dev.daymor.ultimanexus.jvm.annotation.ExposeReactiveRest;\n";

    /** Message fragment pointing at the supported store. */
    private static final String REMEDY = "Persist the entity with @PersistJpa";

    /** The source file of the entity every fixture declares. */
    private static final String COMPANY_FILE = "test/model/Company.java";

    /** The source file of the entity's projection. */
    private static final String SUMMARY_FILE = "test/model/CompanySummary.java";

    /** The import every projection source starts with. */
    private static final String PROJECTION_IMPORT
        = "import dev.daymor.ultimanexus.jvm.application.contract.projection.Projection;\n\n";

    /** The {@code @GenerateStack} import. */
    private static final String GENERATE_STACK_IMPORT = "import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;\n";

    /** The imports the entity fixtures share. */
    private static final String ENTITY_IMPORTS = "import org.jspecify.annotations.Nullable;\n"
        + GENERATE_STACK_IMPORT
        + "import dev.daymor.ultimanexus.jvm.annotation.Queryable;\n"
        + "import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;\n";

    /** The {@code @Queryable} line naming the company projection. */
    private static final String QUERYABLE_COMPANY_SUMMARY = "@Queryable(projections = { CompanySummary.class })\n";

    /** The tail every entity fixture closes with. */
    private static final String COMPARE_TO
        = "    @Override\n    public int compareTo(final Identifiable<UUID> o) {\n        return 0;\n    }\n}\n";

    /** The stack annotation line. */
    private static final String GENERATE_STACK = "\n@GenerateStack\n";

    @Test
    @DisplayName("A projection on a Spring Data JDBC entity is refused, naming @PersistJdbc")
    void shouldRefuseProjectionOnJdbc(@TempDir final Path tempDir) throws IOException {

        assertThat(errorsOf(tempDir, "@PersistJdbc\n", "import dev.daymor.ultimanexus.jvm.annotation.PersistJdbc;\n"))
            .anyMatch(m -> m.contains(REFUSAL + "the Spring Data JDBC store (@PersistJdbc)") && m.contains(REMEDY));
    }

    @Test
    @DisplayName("A projection on a jOOQ entity is refused, naming @PersistJooq")
    void shouldRefuseProjectionOnJooq(@TempDir final Path tempDir) throws IOException {

        assertThat(errorsOf(tempDir, "@PersistJooq\n", "import dev.daymor.ultimanexus.jvm.annotation.PersistJooq;\n"))
            .anyMatch(m -> m.contains(REFUSAL + "the jOOQ store (@PersistJooq)") && m.contains(REMEDY));
    }

    @Test
    @DisplayName("A projection on an R2DBC entity raises no backend error and generates the reactive stack")
    void shouldAcceptProjectionOnR2dbc(@TempDir final Path tempDir) throws IOException {

        final CompilationPaths paths = CompilationPaths.under(tempDir);
        writeCompany(paths, R2DBC_PERSIST, R2DBC_IMPORTS);

        assertThat(STACK.compileAll(paths).errors()).noneMatch(m -> m.contains(REFUSAL));
        assertThat(paths.generated("test/model/CompanySummaryRepository.java")).exists()
            .content()
            .contains("R2dbcProjectionReader")
            .contains("implements ReactiveOutputPortFindByIdProjected");
        assertThat(paths.generated("test/model/CompanySummaryController.java")).exists()
            .content()
            .contains("ReactiveControllerFindByIdProjected");
    }

    @Test
    @DisplayName("An R2DBC projection naming a value across a relationship is refused: the store reads one row")
    void shouldRefuseComponentAcrossRelationshipOnR2dbc(@TempDir final Path tempDir) throws IOException {

        assertThat(departmentErrors(tempDir, "UUID id, String companyName"))
            .anyMatch(m -> m.contains("component 'companyName' is not a column of the entity's own row"));
    }

    @Test
    @DisplayName("An R2DBC projection naming a read-restricted property is refused: the response carries no mask")
    void shouldRefuseReadRestrictedComponentOnR2dbc(@TempDir final Path tempDir) throws IOException {

        final CompilationPaths paths = CompilationPaths.under(tempDir);
        paths.writeSource(COMPANY_FILE, entity(R2DBC_PERSIST, R2DBC_IMPORTS)
            .replace(GENERATE_STACK_IMPORT,
                GENERATE_STACK_IMPORT
                    + "import dev.daymor.ultimanexus.jvm.annotation.RestrictedField;\n"
                    + "import dev.daymor.ultimanexus.jvm.annotation.Secured;\n")
            .replace("@Queryable(projections",
                "@Secured(readRoles = \"USER\", fieldAccess = true)\n@Queryable(projections")
            .replace("    String name\n", "    String name,\n    @RestrictedField(roles = \"ADMIN\") String salary\n"));
        paths.writeSource(SUMMARY_FILE,
            HEADER
                + PROJECTION_IMPORT
                + "public record CompanySummary(UUID id, String salary)"
                + " implements Projection<CompanyEntity> {}\n");

        assertThat(STACK.compileAll(paths).errors())
            .anyMatch(m -> m.contains("component 'salary' is a @RestrictedField(onRead = true) property"));
    }

    @Test
    @DisplayName("An R2DBC projection naming the id of a to-one relationship is accepted")
    void shouldAcceptProjectionOfToOneIdOnR2dbc(@TempDir final Path tempDir) throws IOException {

        assertThat(departmentErrors(tempDir, "UUID id, UUID companyId")).noneMatch(m -> m.contains("own row"));
    }

    @Test
    @DisplayName("A projection on an explicit @PersistJpa entity raises no backend error")
    void shouldAcceptProjectionOnJpa(@TempDir final Path tempDir) throws IOException {

        assertThat(errorsOf(tempDir, "@PersistJpa\n", "import dev.daymor.ultimanexus.jvm.annotation.PersistJpa;\n"))
            .noneMatch(m -> m.contains(REFUSAL));
    }

    private static List<String> departmentErrors(final Path tempDir, final String components) throws IOException {

        final CompilationPaths paths = CompilationPaths.under(tempDir);
        paths.writeSource(COMPANY_FILE,
            entity(R2DBC_PERSIST, R2DBC_IMPORTS).replace(QUERYABLE_COMPANY_SUMMARY, "@Queryable\n"));
        paths.writeSource("test/model/Department.java",
            HEADER
                + ENTITY_IMPORTS
                + "import dev.daymor.ultimanexus.jvm.annotation.Relationship;\n"
                + "import dev.daymor.ultimanexus.jvm.annotation.RelationshipFeature;\n"
                + R2DBC_IMPORTS
                + GENERATE_STACK
                + R2DBC_PERSIST
                + "@Queryable(projections = { DepartmentSummary.class })\n"
                + "public record Department(\n    @Nullable UUID id,\n    String name,\n"
                + "    @Relationship(generate = RelationshipFeature.FIND) @Nullable Company company\n"
                + ") implements Identifiable<UUID> {\n\n"
                + COMPARE_TO);
        paths.writeSource("test/model/DepartmentSummary.java",
            HEADER
                + PROJECTION_IMPORT
                + "public record DepartmentSummary("
                + components
                + ") implements Projection<DepartmentEntity> {}\n");
        return STACK.compileAll(paths).errors();
    }

    private static void writeCompany(final CompilationPaths paths, final String persist, final String imports)
        throws IOException {

        paths.writeSource(COMPANY_FILE, entity(persist, imports));
        paths.writeSource(SUMMARY_FILE,
            HEADER
                + PROJECTION_IMPORT
                + "public record CompanySummary(UUID id, String name) implements Projection<CompanyEntity> {}\n");
    }

    private static List<String> errorsOf(final Path tempDir, final String persist, final String imports)
        throws IOException {

        final CompilationPaths paths = CompilationPaths.under(tempDir);
        writeCompany(paths, persist, imports);
        return STACK.compileAll(paths).errors();
    }

    private static String entity(final String persist, final String imports) {

        return HEADER
            + ENTITY_IMPORTS
            + imports
            + GENERATE_STACK
            + persist
            + QUERYABLE_COMPANY_SUMMARY
            + "public record Company(\n    @Nullable UUID id,\n    String name\n) implements Identifiable<UUID> {\n\n"
            + COMPARE_TO;
    }
}
