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
 * Integration tests for {@code @ManyToMany} relationship
 * processing in {@link StackProcessor}. Verifies end-to-end
 * annotation processing with the real Java compiler using
 * two source types linked by a {@code @ManyToMany} relationship
 * with {@code link = true}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class StackProcessorManyToManyIT {

    /** Runs only the stack processor, processing without compiling. */
    private static final ProcessorCompilation STACK = ProcessorCompilation.of(StackProcessor.class);

    /** Test package path. */
    private static final String PKG_PATH = "test/model";

    /** Java file extension. */
    private static final String JAVA = ".java";

    /** Student source class name. */
    private static final String STUDENT = "TestStudent";

    /** Course source class name. */
    private static final String COURSE = "TestCourse";

    /** Common nullable UUID id component. */
    private static final String ID_COMPONENT = "    @Nullable UUID id,\n";

    /** Common annotation import prefix. */
    private static final String ANNOT_IMPORT = "import dev.daymor";

    /** Join repository file path fragment. */
    private static final String JOIN_REPO_PATH = "/TestStudentTestCourseRepository";

    /** Link controller file path fragment. */
    private static final String LINK_CTRL_PATH = "/TestStudentTestCourseLinkController";

    /** Output port simple name fragment. */
    private static final String OUTPUT_PORT_PATH = "/TestStudentTestCourseOutputPort";

    /** Method-call literal asserted on the output port and the controller. */
    private static final String FIND_LINKED_CALL = "findLinked(";

    @Test
    @DisplayName("Should generate join entity with @EmbeddedId " + "when ManyToMany with link=true")
    void shouldGenerateJoinEntity(@TempDir final Path tempDir) throws IOException {

        // Arrange
        final CompilationPaths paths = CompilationPaths.under(tempDir);
        writeSource(paths, STUDENT, studentSource());
        writeSource(paths, COURSE, courseSource());

        // Act
        compile(paths);

        // Assert — join entity exists
        final Path joinEntity = paths.generatedDir().resolve(PKG_PATH + "/TestStudentTestCourseEntity" + JAVA);
        assertThat(joinEntity).exists();

        final String code = Files.readString(joinEntity);
        assertThat(code).contains("@Entity");
        assertThat(code).contains("@EmbeddedId");
        assertThat(code).contains("@ManyToOne(");
        assertThat(code).contains("FetchType.LAZY");
        assertThat(code).contains("@MapsId");
    }

    @Test
    @DisplayName("Should generate composite key class")
    void shouldGenerateCompositeKey(@TempDir final Path tempDir) throws IOException {

        // Arrange
        final CompilationPaths paths = CompilationPaths.under(tempDir);
        writeSource(paths, STUDENT, studentSource());
        writeSource(paths, COURSE, courseSource());

        // Act
        compile(paths);

        // Assert
        final Path keyClass = paths.generatedDir().resolve(PKG_PATH + "/TestStudentTestCourseId" + JAVA);
        assertThat(keyClass).exists();

        final String code = Files.readString(keyClass);
        assertThat(code).contains("@Embeddable");
        assertThat(code).contains("implements Serializable");
        assertThat(code).contains("equals(");
        assertThat(code).contains("hashCode(");
    }

    @Test
    @DisplayName("Should generate empty join repository carrying only RepositoryLink fragment")
    void shouldGenerateJoinRepository(@TempDir final Path tempDir) throws IOException {

        // Arrange
        final CompilationPaths paths = CompilationPaths.under(tempDir);
        writeSource(paths, STUDENT, studentSource());
        writeSource(paths, COURSE, courseSource());

        // Act
        compile(paths);

        // Assert — the join repo is now a pure RepositoryLink fragment;
        // count / exists / find sub-resource endpoints all route through
        // the target repository via the linkedTo(ownerId) Specification.
        final Path repo = paths.generatedDir().resolve(PKG_PATH + JOIN_REPO_PATH + JAVA);
        assertThat(repo).exists();

        final String code = Files.readString(repo);
        assertThat(code).contains("@Repository");
        assertThat(code).contains("RepositoryLink");
        assertThat(code).doesNotContain("countByTestStudentId");
        assertThat(code).doesNotContain("existsByTestStudentId");
        assertThat(code).doesNotContain("findLinked");
        assertThat(code).doesNotContain("@Query");
        assertThat(code).doesNotContain("@EntityGraph");
    }

    @Test
    @DisplayName("Should route find / count / exists sub-resource endpoints "
        + "through target repository via inline linkedTo() Specification")
    void shouldRouteAllReadSideThroughTargetRepositorySpecification(@TempDir final Path tempDir) throws IOException {

        // Arrange
        final CompilationPaths paths = CompilationPaths.under(tempDir);
        writeSource(paths, STUDENT, studentSource());
        writeSource(paths, COURSE, courseSource());

        // Act
        compile(paths);

        // Assert — output port carries find / count / exists delegations
        // sharing the inline linkedTo() Specification factory.
        final Path outputPort = paths.generatedDir().resolve(PKG_PATH + OUTPUT_PORT_PATH + JAVA);
        assertThat(outputPort).exists();

        final String code = Files.readString(outputPort);
        assertThat(code).contains(FIND_LINKED_CALL);
        assertThat(code).contains("testCourseRepository.findAll(linkedTo(testStudentId), query.cast())");
        assertThat(code).contains("testCourseRepository.count(linkedTo(testStudentId))");
        assertThat(code).contains("testCourseRepository.exists(linkedTo(testStudentId))");
        assertThat(code).contains("Specification<TestCourseEntity> linkedTo(");
        assertThat(code).contains("builder.exists(subquery)");
    }

    @Test
    @DisplayName("Should generate link controller with single find-linked endpoint")
    void shouldGenerateLinkController(@TempDir final Path tempDir) throws IOException {

        // Arrange
        final CompilationPaths paths = CompilationPaths.under(tempDir);
        writeSource(paths, STUDENT, studentSource());
        writeSource(paths, COURSE, courseSource());

        // Act
        compile(paths);

        // Assert
        final Path controller = paths.generatedDir().resolve(PKG_PATH + LINK_CTRL_PATH + JAVA);
        assertThat(controller).exists();

        final String code = Files.readString(controller);
        assertThat(code).contains("@RestController");
        assertThat(code).contains("MvcControllerLink");
        assertThat(code).contains("@GetMapping");
        assertThat(code).contains(FIND_LINKED_CALL);
        assertThat(code).contains("count(");
        assertThat(code).contains("hasAny(");
        assertThat(code).contains("/count");
        assertThat(code).contains("RequestMethod.HEAD");
        assertThat(code).doesNotContain("findLinkedWithRelations");
        assertThat(code).doesNotContain("\"expand\"");
    }

    private static String studentSource() {

        final String relImport = ANNOT_IMPORT
            + ".ultimanexus.jvm.annotation.Relationship;\n"
            + ANNOT_IMPORT
            + ".ultimanexus.jvm.annotation.RelationshipFeature;\n"
            + ANNOT_IMPORT
            + ".ultimanexus.jvm.annotation.RelationshipType;\n"
            + "import java.util.Set;\n";

        return crudRecord(STUDENT,
            ID_COMPONENT
                + "    @Nullable String name,\n"
                + "    @Relationship(type = RelationshipType"
                + ".MANY_TO_MANY, generate = {"
                + "RelationshipFeature.LINK, "
                + "RelationshipFeature.FIND, "
                + "RelationshipFeature.COUNT, "
                + "RelationshipFeature.EXISTS})\n"
                + "    @Nullable Set<"
                + COURSE
                + "> courses\n",
            relImport);
    }

    private static String courseSource() {

        return crudRecord(COURSE, ID_COMPONENT + "    @Nullable String title\n");
    }

    private static String crudRecord(final String name, final String components) {

        return crudRecord(name, components, "");
    }

    private static String crudRecord(final String name, final String components, final String extraImports) {

        return "package test.model;\n\n"
            + "import java.util.UUID;\n"
            + "import org.jspecify.annotations.Nullable;\n"
            + "import dev.daymor.ultimanexus.jvm.annotation"
            + ".GenerateStack;\n"
            + extraImports
            + "import dev.daymor.ultimanexus.jvm.domain"
            + ".identifiable.Identifiable;\n\n"
            + "@GenerateStack\n"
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

    private static void writeSource(final CompilationPaths paths, final String name, final String source)
        throws IOException {

        paths.writeSource(PKG_PATH + "/" + name + JAVA, source);
    }

    private static void compile(final CompilationPaths paths) throws IOException {

        STACK.compile(paths, paths.sourceDir().resolve(PKG_PATH + "/" + STUDENT + JAVA),
            paths.sourceDir().resolve(PKG_PATH + "/" + COURSE + JAVA));
    }
}
