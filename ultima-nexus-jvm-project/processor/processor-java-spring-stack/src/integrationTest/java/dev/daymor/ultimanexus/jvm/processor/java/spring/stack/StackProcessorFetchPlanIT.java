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
 * Integration tests for {@link StackProcessor} verifying the
 * {@code {Entity}FetchPaths} utility class generated alongside the
 * filterable / queryable surface.
 *
 * <p>
 * Verifies that the constants surface contains the first segment
 * of every relationship path the processor discovers — both
 * collection attributes (e.g. {@code @ManyToMany} or
 * {@code @ElementCollection}) and the leading segment of singular
 * dotted scalar paths produced by {@code @Filter(traversable=true)}
 * on a singular relationship.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class StackProcessorFetchPlanIT {

    /** Runs only the stack processor, processing without compiling. */
    private static final ProcessorCompilation STACK = ProcessorCompilation.of(StackProcessor.class);

    /** Test package path. */
    private static final String PACKAGE_PATH = "test/model";

    /** Java file extension. */
    private static final String JAVA_EXT = ".java";

    /** Generated fetch-paths class file suffix. */
    private static final String FETCH_PATHS_SUFFIX = "FetchPaths";

    /** Comment marker emitted on the private constructor of every generated utility class. */
    private static final String NOT_INSTANTIABLE_MARKER = "// Not instantiable";

    /** Common record body — fixed compareTo implementation used by every fixture. */
    private static final String RECORD_FOOTER
        = ") implements Identifiable<UUID> {\n\n    @Override\n    public int compareTo(final Identifiable<UUID> o) {\n"
            + "        return 0;\n    }\n}\n";

    /** Shared imports + package declaration used across every test fixture. */
    private static final String COMMON_IMPORTS = "package test.model;\n\nimport java.util.UUID;\n"
        + "import org.jspecify.annotations.Nullable;\n"
        + "import dev.daymor.ultimanexus.jvm.annotation.Filter;\n"
        + "import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;\n"
        + "import dev.daymor.ultimanexus.jvm.annotation.Queryable;\n"
        + "import dev.daymor.ultimanexus.jvm.annotation.Relationship;\n"
        + "import dev.daymor.ultimanexus.jvm.annotation.RelationshipFeature;\n"
        + "import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;\n";

    /** Annotation header for all filterable test records. */
    private static final String FILTERABLE_HEADER = "\n@GenerateStack\n@Queryable(filterable = true)\npublic record ";

    @Test
    @DisplayName("@Queryable + traversable @Filter on singular relationship emits FetchPaths constant")
    void shouldEmitFetchPathsConstantForTraversableSingularRelationship(@TempDir final Path tempDir)
        throws IOException {

        final CompilationPaths paths = CompilationPaths.under(tempDir);
        writeOwnerAndTargetSources(paths);

        STACK.compileAll(paths);

        final String fetchPaths = readGenerated(paths, "TestTask", FETCH_PATHS_SUFFIX);
        assertThat(fetchPaths).contains("public final class TestTaskFetchPaths");
        assertThat(fetchPaths).contains(NOT_INSTANTIABLE_MARKER);
        assertThat(fetchPaths).contains("public static final String PROJECT = \"project\";");
    }

    @Test
    @DisplayName("Entity with no relationships emits an empty (constructor-only) FetchPaths utility")
    void shouldEmitEmptyFetchPathsForLeafEntity(@TempDir final Path tempDir) throws IOException {

        final CompilationPaths paths = CompilationPaths.under(tempDir);
        paths.writeSource(PACKAGE_PATH + "/TestLeaf" + JAVA_EXT, leafSource());

        STACK.compileAll(paths);

        final String fetchPaths = readGenerated(paths, "TestLeaf", FETCH_PATHS_SUFFIX);
        assertThat(fetchPaths).contains("public final class TestLeafFetchPaths");
        assertThat(fetchPaths).contains(NOT_INSTANTIABLE_MARKER);
        assertThat(fetchPaths).doesNotContain("public static final String");
    }

    private static void writeOwnerAndTargetSources(final CompilationPaths paths) throws IOException {

        paths.writeSource(PACKAGE_PATH + "/TestProject" + JAVA_EXT, projectSource());
        paths.writeSource(PACKAGE_PATH + "/TestTask" + JAVA_EXT, taskSource());
    }

    private static String projectSource() {

        return COMMON_IMPORTS
            + FILTERABLE_HEADER
            + "TestProject(\n    @Nullable UUID id,\n    String name\n"
            + RECORD_FOOTER;
    }

    private static String taskSource() {

        return COMMON_IMPORTS
            + FILTERABLE_HEADER
            + "TestTask(\n    @Nullable UUID id,\n    String description,\n"
            + "    @Filter(traversable = true)\n"
            + "    @Relationship(generate = RelationshipFeature.FIND) @Nullable TestProject project\n"
            + RECORD_FOOTER;
    }

    private static String leafSource() {

        return COMMON_IMPORTS
            + FILTERABLE_HEADER
            + "TestLeaf(\n    @Nullable UUID id,\n    @Nullable String name\n"
            + RECORD_FOOTER;
    }

    private static String readGenerated(final CompilationPaths paths, final String className, final String suffix)
        throws IOException {

        final String relativePath = PACKAGE_PATH + "/" + className + suffix + JAVA_EXT;
        assertThat(paths.generated(relativePath)).exists();
        return paths.readGenerated(relativePath);
    }
}
