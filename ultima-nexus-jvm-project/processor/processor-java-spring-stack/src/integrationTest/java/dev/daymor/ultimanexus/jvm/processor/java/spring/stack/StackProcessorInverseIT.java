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
 * Integration tests for {@link StackProcessor} verifying the
 * {@code {Entity}InverseRegistry} class generated for entities that
 * are referenced by another entity's owning-side relationship with
 * the default {@code @Filter(inverseRegister = true)}.
 *
 * <p>
 * The processor walks owning-side relationships, derives the inverse
 * path name (from {@code @Relationship.mappedBy} when set, otherwise
 * from the owner's simple name plus an {@code "s"} suffix), and
 * emits a registry on the target entity mapping the inverse path to
 * a {@code Registration(ownerEntityClass, ownerFieldName)} pair. The
 * runtime consumes this registry to render
 * {@code WHERE EXISTS (SELECT 1 FROM Owner o WHERE o.field = root)}
 * subqueries when the target's filter request carries an
 * inverse-side criterion.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class StackProcessorInverseIT {

    /** Runs only the stack processor, processing without compiling. */
    private static final ProcessorCompilation STACK = ProcessorCompilation.of(StackProcessor.class);

    /** Test package path. */
    private static final String PACKAGE_PATH = "test/model";

    /** Java file extension. */
    private static final String JAVA_EXT = ".java";

    /** Inverse-registry file suffix. */
    private static final String INVERSE_REGISTRY_SUFFIX = "InverseRegistry";

    /** Inverse-registry runtime FQN. */
    private static final String INVERSE_REGISTRY_FQN
        = "dev.daymor.ultimanexus.jvm.infrastructure.spring.data.filter.InverseRelationshipRegistry";

    /** Project file path within the package. */
    private static final String PROJECT_FILE = "/TestProject" + JAVA_EXT;

    /** Task file path within the package. */
    private static final String TASK_FILE = "/TestTask" + JAVA_EXT;

    /** Common record body — fixed compareTo implementation used by every fixture. */
    private static final String RECORD_FOOTER
        = ") implements Identifiable<UUID> {\n\n    @Override\n    public int compareTo(final Identifiable<UUID> o) {\n"
            + "        return 0;\n    }\n}\n";

    /** Shared package + imports used across both fixtures. */
    private static final String COMMON_IMPORTS
        = "package test.model;\n\nimport java.util.Set;\nimport java.util.UUID;\n"
            + "import org.jspecify.annotations.Nullable;\n"
            + "import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;\n"
            + "import dev.daymor.ultimanexus.jvm.annotation.Queryable;\n"
            + "import dev.daymor.ultimanexus.jvm.annotation.Relationship;\n"
            + "import dev.daymor.ultimanexus.jvm.annotation.RelationshipFeature;\n"
            + "import dev.daymor.ultimanexus.jvm.annotation.RelationshipType;\n"
            + "import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;\n";

    /** Annotation header for both filterable test records. */
    private static final String FILTERABLE_HEADER = "\n@GenerateStack\n@Queryable(filterable = true)\npublic record ";

    @Test
    @DisplayName("Owner-side @Relationship emits a populated InverseRegistry on the target entity")
    void shouldEmitPopulatedInverseRegistryOnTargetEntity(@TempDir final Path tempDir) throws IOException {

        final CompilationPaths paths = CompilationPaths.under(tempDir);
        final List<Path> sources = writeOwnerAndTargetSources(paths);

        STACK.compile(paths, sources);

        final String registry = readGenerated(paths, "TestProject", INVERSE_REGISTRY_SUFFIX);
        assertThat(registry).contains("public final class TestProjectInverseRegistry");
        assertThat(registry).contains("import " + INVERSE_REGISTRY_FQN + ";");
        assertThat(registry).contains("public static final InverseRelationshipRegistry INSTANCE");
        assertThat(registry).contains("Map.entry(\"testTasks\"");
        assertThat(registry).contains("new InverseRelationshipRegistry.Registration(TestTaskEntity.class");
        assertThat(registry).contains("\"project\"");
    }

    @Test
    @DisplayName("Owner entity emits an empty InverseRegistry when nothing points back to it")
    void shouldEmitEmptyInverseRegistryOnOwnerEntity(@TempDir final Path tempDir) throws IOException {

        final CompilationPaths paths = CompilationPaths.under(tempDir);
        final List<Path> sources = writeOwnerAndTargetSources(paths);

        STACK.compile(paths, sources);

        final String registry = readGenerated(paths, "TestTask", INVERSE_REGISTRY_SUFFIX);
        assertThat(registry).contains("public final class TestTaskInverseRegistry");
        assertThat(registry).contains("InverseRelationshipRegistry.empty()");
    }

    private static List<Path> writeOwnerAndTargetSources(final CompilationPaths paths) throws IOException {

        return List.of(paths.writeSource(PACKAGE_PATH + PROJECT_FILE, projectSource()),
            paths.writeSource(PACKAGE_PATH + TASK_FILE, taskSource()));
    }

    private static String projectSource() {

        return COMMON_IMPORTS
            + FILTERABLE_HEADER
            + "TestProject(\n    @Nullable UUID id,\n    String name,\n"
            + "    @Relationship(\n        type = RelationshipType.ONE_TO_MANY,\n"
            + "        bidirectional = true,\n        mappedBy = \"project\"\n"
            + "    ) @Nullable Set<TestTask> testTasks\n"
            + RECORD_FOOTER;
    }

    private static String taskSource() {

        return COMMON_IMPORTS
            + FILTERABLE_HEADER
            + "TestTask(\n    @Nullable UUID id,\n    String description,\n"
            + "    @Relationship(generate = RelationshipFeature.FIND) @Nullable TestProject project\n"
            + RECORD_FOOTER;
    }

    private static String readGenerated(final CompilationPaths paths, final String className, final String suffix)
        throws IOException {

        final String relativePath = PACKAGE_PATH + "/" + className + suffix + JAVA_EXT;
        assertThat(paths.generated(relativePath)).exists();
        return paths.readGenerated(relativePath);
    }
}
