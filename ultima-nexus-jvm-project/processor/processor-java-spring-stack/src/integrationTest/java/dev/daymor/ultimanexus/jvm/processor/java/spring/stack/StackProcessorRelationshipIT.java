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
import java.util.Locale;

import javax.tools.Diagnostic;
import javax.tools.JavaFileObject;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import dev.daymor.ultimanexus.jvm.processor.common.testing.CompilationPaths;
import dev.daymor.ultimanexus.jvm.processor.common.testing.ProcessorCompilation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.fail;

/**
 * Integration tests for relationship detection in
 * {@link StackProcessor}. Verifies end-to-end annotation
 * processing with the real Java compiler using two source
 * types linked by a {@code @ManyToOne} relationship.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class StackProcessorRelationshipIT {

    /** Runs only the stack processor, processing without compiling. */
    private static final ProcessorCompilation STACK = ProcessorCompilation.of(StackProcessor.class);

    /** Test package path. */
    private static final String PKG_PATH = "test/model";

    /** Java file extension. */
    private static final String JAVA = ".java";

    /** Company source class name. */
    private static final String COMPANY = "TestCompany";

    /** Department source class name. */
    private static final String DEPARTMENT = "TestDepartment";

    /** Expected emitted controller-level method name for the M2O find endpoint. */
    private static final String FIND_BY_COMPANY = "findByCompanyId";

    /** Repository file suffix. */
    private static final String REPO = "Repository";

    /** OutputPort file suffix. */
    private static final String OUTPUT_PORT = "OutputPort";

    /** Service file suffix. */
    private static final String SERVICE = "Service";

    /** InputAdapter file suffix. */
    private static final String INPUT_ADAPTER = "InputAdapter";

    /** Controller file suffix. */
    private static final String CONTROLLER = "Controller";

    /** Common nullable UUID id component. */
    private static final String ID_COMPONENT = "    @Nullable UUID id,\n";

    /** Common annotation import prefix. */
    private static final String ANNOT_IMPORT = "import dev.daymor";

    /** The DTO mode that keeps the generated entity in the source package. */
    private static final String DTO_MODE_NONE = "NONE";

    /** The DTO mode that relocates the generated entity into its persistence sub-package. */
    private static final String DTO_MODE_SINGLE = "SINGLE";

    /** The DTO mode giving each direction its own record. */
    private static final String DTO_MODE_SPLIT = "SPLIT";

    /** The generated response-record suffix. */
    private static final String RESPONSE = "Response";

    /** The generated-source import prefix for the test package. */
    private static final String IMPORT_PREFIX = "import test.model.";

    /** The type annotation turning on filtering. */
    private static final String FILTERABLE = "@Queryable(filterable = true)\n";

    /** The sub-package a SINGLE-mode entity is emitted into. */
    private static final String PERSISTENCE_PKG = "persistence";

    /** Generated entity class-name suffix. */
    private static final String ENTITY = "Entity";

    /** The scalar component shared by the company source variants. */
    private static final String NAME_COMPONENT = "    @Nullable String name\n";

    @Test
    @DisplayName("Should generate @ManyToOne on entity when " + "source references another @GenerateStack type")
    void shouldGenerateManyToOneRelationship(@TempDir final Path tempDir) throws IOException {

        // Arrange
        final CompilationPaths paths = CompilationPaths.under(tempDir);
        writeSource(paths, COMPANY, companySource());
        writeSource(paths, DEPARTMENT, deptSource());

        // Act
        compile(paths);

        // Assert
        final String content = readGenerated(paths, DEPARTMENT + ENTITY);
        assertThat(content).contains("@ManyToOne(");
        assertThat(content).contains("FetchType.LAZY");
        assertThat(content).contains("@JoinColumn(");
        assertThat(content).contains("company_id");
    }

    @Test
    @DisplayName("Should use entity type for relationship field")
    void shouldUseEntityTypeForRelationshipField(@TempDir final Path tempDir) throws IOException {

        // Arrange
        final CompilationPaths paths = CompilationPaths.under(tempDir);
        writeSource(paths, COMPANY, companySource());
        writeSource(paths, DEPARTMENT, deptSource());

        // Act
        compile(paths);

        // Assert
        final String content = readGenerated(paths, DEPARTMENT + ENTITY);
        assertThat(content).contains("private TestCompanyEntity company");
        assertThat(content).doesNotContain("private TestCompany company");
    }

    @Test
    @DisplayName("Should not emit derived findByCompanyId on the repository")
    void shouldNotEmitDerivedFindByOnRepository(@TempDir final Path tempDir) throws IOException {

        // Arrange
        final CompilationPaths paths = CompilationPaths.under(tempDir);
        writeSource(paths, COMPANY, companySource());
        writeSource(paths, DEPARTMENT, deptSource());

        // Act
        compile(paths);

        // Assert — the repository no longer carries derived M2O
        // finders; the relationship endpoint composes a
        // FilterCriterion and routes through the filtered chain.
        final Path repoFile = paths.generatedDir().resolve(PKG_PATH + "/" + DEPARTMENT + REPO + JAVA);
        assertThat(repoFile).exists();
        final String code = Files.readString(repoFile);
        assertThat(code).doesNotContain(FIND_BY_COMPANY);
        assertThat(code).doesNotContain("@EntityGraph");
    }

    @Test
    @DisplayName("Should generate findAll in repository when FIND enabled")
    void shouldGenerateFindAllInRepository(@TempDir final Path tempDir) throws IOException {

        // Arrange
        final CompilationPaths paths = CompilationPaths.under(tempDir);
        writeSource(paths, COMPANY, companySource());
        writeSource(paths, DEPARTMENT, deptSource());

        // Act
        compile(paths);

        // Assert
        final Path repoFile = paths.generatedDir().resolve(PKG_PATH + "/" + DEPARTMENT + REPO + JAVA);
        assertThat(repoFile).exists();
        assertThat(Files.readString(repoFile)).contains("RepositoryFindAllFiltered");
    }

    @Test
    @DisplayName("Should not emit derived M2O methods through inner hexagonal layers")
    void shouldNotEmitDerivedM2oMethodsInInnerLayers(@TempDir final Path tempDir) throws IOException {

        // Arrange
        final CompilationPaths paths = CompilationPaths.under(tempDir);
        writeSource(paths, COMPANY, companySource());
        writeSource(paths, DEPARTMENT, deptSource());

        // Act
        compile(paths);

        // Assert — OutputPort, Service, and InputAdapter no
        // longer carry the derived M2O finder methods; the
        // controller composes a FilterCriterion and routes
        // through the entity's filtered chain instead.
        final Path outputPort = paths.generatedDir().resolve(PKG_PATH + "/" + DEPARTMENT + OUTPUT_PORT + JAVA);
        assertThat(outputPort).exists();
        assertThat(Files.readString(outputPort)).doesNotContain(FIND_BY_COMPANY);

        final Path service = paths.generatedDir().resolve(PKG_PATH + "/" + DEPARTMENT + SERVICE + JAVA);
        assertThat(service).exists();
        assertThat(Files.readString(service)).doesNotContain(FIND_BY_COMPANY);

        final Path adapter = paths.generatedDir().resolve(PKG_PATH + "/" + DEPARTMENT + INPUT_ADAPTER + JAVA);
        assertThat(adapter).exists();
        assertThat(Files.readString(adapter)).doesNotContain(FIND_BY_COMPANY);
    }

    @Test
    @DisplayName("Should expose relationship-id filter components on the typed filter-request record")
    void shouldExposeRelationshipIdComponentsOnTypedFilterRequest(@TempDir final Path tempDir) throws IOException {

        // Arrange
        final CompilationPaths paths = CompilationPaths.under(tempDir);
        writeSource(paths, COMPANY, companySource());
        writeSource(paths, DEPARTMENT, deptSource());

        // Act
        compile(paths);

        // Assert — the relationship-id auto-registration shows up as
        // companyIdEq/companyIdIn components on DepartmentFilterRequest;
        // the controller no longer carries dedicated findByCompanyId endpoints
        // because the typed record is the filter surface.
        final Path filterRequest = paths.generatedDir().resolve(PKG_PATH + "/" + DEPARTMENT + "FilterRequest" + JAVA);
        assertThat(filterRequest).exists();
        final String filterCode = Files.readString(filterRequest);
        assertThat(filterCode).contains("companyIdEq");
        assertThat(filterCode).contains("companyIdIn");
        assertThat(filterCode).contains("FilterCriterion.of(\"company.id\", Operator.EQ, companyIdEq)");

        final Path controller = paths.generatedDir().resolve(PKG_PATH + "/" + DEPARTMENT + CONTROLLER + JAVA);
        assertThat(controller).exists();
        final String controllerCode = Files.readString(controller);
        assertThat(controllerCode).doesNotContain(FIND_BY_COMPANY);
    }

    @Test
    @DisplayName("Should fail compilation when M2O finders requested without @Queryable(filterable=true)")
    void shouldFailWhenFilterableMissing(@TempDir final Path tempDir) throws IOException {

        // Arrange — Department uses @Relationship(FIND) but lacks
        // @Queryable(filterable = true).
        final CompilationPaths paths = CompilationPaths.under(tempDir);
        writeSource(paths, COMPANY, companySource());
        writeSource(paths, DEPARTMENT, deptSourceWithoutFiltering());

        // Act
        final List<Diagnostic<? extends JavaFileObject>> diagnostics = compileCollectingDiagnostics(paths);

        // Assert — a precondition error mentions the relationship
        // and points the user at the @Queryable(filterable=true)
        // requirement.
        final List<String> errorMessages = diagnostics.stream()
            .filter(d -> d.getKind() == Diagnostic.Kind.ERROR)
            .map(d -> d.getMessage(Locale.ROOT))
            .toList();

        for (final String m: errorMessages) {

            if (m.contains("Relationship 'company' requests")) {

                return;
            }
        }
        fail("expected precondition error not found in: " + errorMessages);
    }

    private static String companySource() {

        return crudRecord(COMPANY, ID_COMPONENT + NAME_COMPONENT, "", "");
    }

    private static String deptSource() {

        return crudRecord(DEPARTMENT, departmentComponents(), departmentImports(), FILTERABLE);
    }

    private static String deptSourceWithoutFiltering() {

        return crudRecord(DEPARTMENT, departmentComponents(), departmentImports(), "");
    }

    private static String departmentComponents() {

        return ID_COMPONENT
            + "    @Nullable String title,\n"
            + "    @Relationship(generate = {RelationshipFeature.FIND})\n"
            + "    @Nullable "
            + COMPANY
            + " company\n";
    }

    private static String departmentImports() {

        return ANNOT_IMPORT
            + ".ultimanexus.jvm.annotation.Queryable;\n"
            + ANNOT_IMPORT
            + ".ultimanexus.jvm.annotation.Relationship;\n"
            + ANNOT_IMPORT
            + ".ultimanexus.jvm.annotation.RelationshipFeature;\n";
    }

    private static String crudRecord(
        final String name, final String components, final String extraImports, final String extraTypeAnnotations) {

        return crudRecord(name, components, extraImports, extraTypeAnnotations, DTO_MODE_NONE);
    }

    private static String crudRecord(
        final String name, final String components, final String extraImports, final String extraTypeAnnotations,
        final String dtoMode) {

        return "package test.model;\n\n"
            + "import java.util.UUID;\n"
            + "import org.jspecify.annotations.Nullable;\n"
            + "import dev.daymor.ultimanexus.jvm.annotation"
            + ".GenerateStack;\n"
            + "import dev.daymor.ultimanexus.jvm.annotation.GenerateDto;\n"
            + "import dev.daymor.ultimanexus.jvm.annotation.GenerateDtoMode;\n"
            + extraImports
            + "import dev.daymor.ultimanexus.jvm.domain"
            + ".identifiable.Identifiable;\n\n"
            + "@GenerateStack\n"
            + "@GenerateDto(mode = GenerateDtoMode."
            + dtoMode
            + ")\n"
            + extraTypeAnnotations
            + "public record "
            + name
            + "(\n"
            + components
            + ") implements Identifiable<UUID> {\n\n"
            + "    @Override\n"
            + "    public int compareTo("
            + "final Identifiable<UUID> o) {\n"
            + "        return 0;\n    }\n}\n";
    }

    // Takes the path relative to the generated package so one reader serves the entity and the DTO
    // sub-package alike, rather than a near-duplicate per location.
    private static String readGenerated(final CompilationPaths paths, final String relativeName) throws IOException {

        final String relativePath = PKG_PATH + "/" + relativeName + JAVA;
        assertThat(paths.generated(relativePath)).exists();
        return paths.readGenerated(relativePath);
    }

    private static void writeSource(final CompilationPaths paths, final String name, final String source)
        throws IOException {

        paths.writeSource(PKG_PATH + "/" + name + JAVA, source);
    }

    private static void compile(final CompilationPaths paths) throws IOException {

        compileCollectingDiagnostics(paths);
    }

    private static List<Diagnostic<? extends JavaFileObject>> compileCollectingDiagnostics(final CompilationPaths paths)
        throws IOException {

        return STACK
            .compile(paths, paths.sourceDir().resolve(PKG_PATH + "/" + COMPANY + JAVA),
                paths.sourceDir().resolve(PKG_PATH + "/" + DEPARTMENT + JAVA))
            .diagnostics();
    }

    /**
     * Verifies that a relationship target's generated entity is
     * referenced in the package that target actually emits into,
     * which its own DTO mode decides.
     */
    @Nested
    class TargetDtoModeTest {

        @Test
        @DisplayName("Should publish the related entity's response record on a to-one response component")
        void shouldRetypeToOneResponseComponentToTheRelatedResponseRecord(@TempDir final Path tempDir)
            throws IOException {

            // Arrange — both sides declare a SPLIT topology, so each has a distinct response record
            // and the to-one component has a published shape available to point at.
            final CompilationPaths paths = CompilationPaths.under(tempDir);
            writeSource(paths, COMPANY, crudRecord(COMPANY, ID_COMPONENT + NAME_COMPONENT, "", "", DTO_MODE_SPLIT));
            writeSource(paths, DEPARTMENT,
                crudRecord(DEPARTMENT, departmentComponents(), departmentImports(), FILTERABLE, DTO_MODE_SPLIT));

            // Act
            compile(paths);

            // Assert — the component must carry CompanyResponse. Carrying the source record would
            // inline Company's declared shape, which never passes through response shaping, so its
            // own restricted and masked components would reach the wire through the relationship.
            final String response = readGenerated(paths, "dto/" + DEPARTMENT + RESPONSE);
            assertThat(response).as("the to-one component publishes the related response record")
                .contains(COMPANY + RESPONSE + " company");
            assertThat(response).as("and never the related source record")
                .doesNotContain(IMPORT_PREFIX + COMPANY + ";");
        }

        @Test
        @DisplayName("Should reference the persistence sub-package when the relationship target generates a DTO")
        void shouldResolveRelationshipTargetPackageFromTargetDtoMode(@TempDir final Path tempDir) throws IOException {

            // Arrange — the TARGET (company) is SINGLE-mode, so its entity
            // is emitted into test.model.persistence rather than test.model.
            final CompilationPaths paths = CompilationPaths.under(tempDir);
            writeSource(paths, COMPANY, crudRecord(COMPANY, ID_COMPONENT + NAME_COMPONENT, "", "", DTO_MODE_SINGLE));
            writeSource(paths, DEPARTMENT, deptSource());

            // Act
            compile(paths);

            // Assert — the referencing entity must name the target in the
            // package the target is actually emitted into. Asserting on the
            // generated text rather than on a clean compile is deliberate:
            // this harness runs -proc:only without the framework runtime on
            // the classpath, so unresolved framework types are expected.
            final String content = readGenerated(paths, DEPARTMENT + ENTITY);
            assertThat(content).contains("test.model." + PERSISTENCE_PKG + "." + COMPANY + ENTITY);
            assertThat(content).doesNotContain(IMPORT_PREFIX + COMPANY + ENTITY + ";");
        }
    }
}
