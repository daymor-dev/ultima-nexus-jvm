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
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import dev.daymor.ultimanexus.jvm.processor.common.testing.CompilationPaths;
import dev.daymor.ultimanexus.jvm.processor.common.testing.ProcessorCompilation;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Structural integration tests for {@link PatchApplierGenerator}
 * verifying the {@code *PatchApplier} shape across four
 * representative entity layouts: scalars-only, with an
 * {@code @ElementCollection} of strings, with a single-FK
 * {@code @ManyToOne} relationship, and with a wholesale-replace
 * {@code @ManyToMany} relationship.
 *
 * <p>
 * These tests trip on any structural regression in the
 * RFC 7396 / RFC 6902 / partial-DTO branches of the generated
 * applier: missing dispatch methods, dropped element-collection
 * cases, dropped relationship cases, or accidentally-skipped
 * patchable opt-in checks. They sit alongside the end-to-end
 * annotation example FT (which catches behavioural regressions)
 * by isolating which generator emitted the bad output when a
 * future refactor breaks the chain.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class PatchApplierGeneratorIT {

    /** Runs only the stack processor, processing without compiling. */
    private static final ProcessorCompilation STACK = ProcessorCompilation.of(StackProcessor.class);

    /** Test package path. */
    private static final String PACKAGE_PATH = "test/model";

    /** Java file extension. */
    private static final String JAVA_EXT = ".java";

    /** Suffix appended by the generator for the applier class name. */
    private static final String APPLIER_SUFFIX = "PatchApplier";

    /** Sentinel for the generated class declaration. */
    private static final String CLASS_HEADER = "public final class ";

    /** Sentinel for the partial-DTO entry point produced by every applier. */
    private static final String APPLY_MERGE_DTO_FRAGMENT = "applyMergeDto(";

    /** Sentinel for the RFC 7396 entry point produced by every applier. */
    private static final String APPLY_MERGE_PATCH_FRAGMENT = "applyMergePatch(";

    /** Sentinel for the RFC 6902 entry point produced by every applier. */
    private static final String APPLY_JSON_PATCH_FRAGMENT = "applyJsonPatch(";

    /** Sentinel for the single-statement filtered-PATCH analysis entry point produced by every applier. */
    private static final String AS_SCALAR_ASSIGNMENTS_FRAGMENT = "asScalarAssignments(";

    /** Sentinel for the partial-DTO branch of the scalar-assignment analysis. */
    private static final String MERGE_DTO_SCALAR_FRAGMENT = "mergeDtoScalarAssignments(";

    /** Sentinel for the RFC 7396 branch of the scalar-assignment analysis. */
    private static final String MERGE_PATCH_SCALAR_FRAGMENT = "mergePatchScalarAssignments(";

    /** Sentinel for the conservative empty result of the scalar-assignment analysis. */
    private static final String EMPTY_OPTIONAL_FRAGMENT = "Optional.empty()";

    /** Sentinel marking the framework-generated header. */
    private static final String GENERATED_FRAGMENT = "@Generated(";

    /** Sentinel marking the Spring stereotype on every generated applier. */
    private static final String COMPONENT_FRAGMENT = "@Component";

    /** Source-fragment constants reused in every fixture (extracted to satisfy MultipleStringLiterals). */
    private static final String GENERATE_CRUD_LINE = "@GenerateStack\n";

    /** Source-fragment constant. */
    private static final String PATCH_ALL_THREE_LINE
        = "@Patch(allowed = { PatchStrategy.MERGE_DTO, PatchStrategy.MERGE_PATCH, PatchStrategy.JSON_PATCH })\n";

    /** Source-fragment constant. */
    private static final String NULLABLE_ID_LINE = "    @Nullable UUID id,\n";

    /** Source-fragment constant. */
    private static final String NULLABLE_NAME_LINE = "    @Nullable String name,\n";

    /** Source-fragment constant. */
    private static final String IMPLEMENTS_IDENTIFIABLE_LINE = ") implements Identifiable<UUID> {\n";

    /** Source-fragment constant. */
    private static final String OVERRIDE_LINE = "    @Override\n";

    /** Source-fragment constant. */
    private static final String COMPARE_TO_LINE
        = "    public int compareTo(final Identifiable<UUID> o) { return 0; }\n";

    /** Closing record brace + trailing newline shared by every fixture. */
    private static final String CLOSING_BRACE_LINE = "}\n";

    /** Common header (package + jspecify import + Identifiable import + @GenerateStack) shared by every fixture. */
    private static final String COMMON_HEADER = "package test.model;\n"
        + "\n"
        + "import java.util.List;\n"
        + "import java.util.Set;\n"
        + "import java.util.UUID;\n"
        + "\n"
        + "import jakarta.persistence.ElementCollection;\n"
        + "import jakarta.persistence.ManyToMany;\n"
        + "import jakarta.persistence.ManyToOne;\n"
        + "\n"
        + "import org.jspecify.annotations.Nullable;\n"
        + "\n"
        + "import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;\n"
        + "import dev.daymor.ultimanexus.jvm.annotation.Patch;\n"
        + "import dev.daymor.ultimanexus.jvm.annotation.PatchStrategy;\n"
        + "import dev.daymor.ultimanexus.jvm.annotation.Relationship;\n"
        + "import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;\n"
        + "\n";

    /** Class name for the scalar-only fixture. */
    private static final String SCALARS_ONLY_NAME = "ScalarsOnly";

    /** Class name for the element-collection fixture. */
    private static final String WITH_TAGS_NAME = "EntityWithTags";

    /** Class name for the @ManyToOne fixture. */
    private static final String WITH_PARENT_NAME = "EntityWithParent";

    /** Class name for the wholesale-replace @ManyToMany fixture. */
    private static final String WITH_CATEGORIES_NAME = "EntityWithCategories";

    private static String sourceFor(final String className) {

        return switch (className) {

            case SCALARS_ONLY_NAME -> COMMON_HEADER
                + GENERATE_CRUD_LINE
                + PATCH_ALL_THREE_LINE
                + "public record ScalarsOnly(\n"
                + NULLABLE_ID_LINE
                + NULLABLE_NAME_LINE
                + "    @Nullable String description\n"
                + IMPLEMENTS_IDENTIFIABLE_LINE
                + "\n"
                + OVERRIDE_LINE
                + COMPARE_TO_LINE
                + CLOSING_BRACE_LINE;

            case WITH_TAGS_NAME -> COMMON_HEADER
                + GENERATE_CRUD_LINE
                + PATCH_ALL_THREE_LINE
                + "public record EntityWithTags(\n"
                + NULLABLE_ID_LINE
                + NULLABLE_NAME_LINE
                + "    @Nullable @ElementCollection Set<String> tags\n"
                + IMPLEMENTS_IDENTIFIABLE_LINE
                + "\n"
                + OVERRIDE_LINE
                + COMPARE_TO_LINE
                + CLOSING_BRACE_LINE;

            case WITH_PARENT_NAME -> COMMON_HEADER
                + GENERATE_CRUD_LINE
                + PATCH_ALL_THREE_LINE
                + "public record EntityWithParent(\n"
                + NULLABLE_ID_LINE
                + NULLABLE_NAME_LINE
                + "    @Nullable @ManyToOne @Relationship(patchable = true) ScalarsOnly parent\n"
                + IMPLEMENTS_IDENTIFIABLE_LINE
                + "\n"
                + OVERRIDE_LINE
                + COMPARE_TO_LINE
                + CLOSING_BRACE_LINE;

            case WITH_CATEGORIES_NAME -> COMMON_HEADER
                + GENERATE_CRUD_LINE
                + PATCH_ALL_THREE_LINE
                + "public record EntityWithCategories(\n"
                + NULLABLE_ID_LINE
                + NULLABLE_NAME_LINE
                + "    @Nullable @ManyToMany @Relationship(patchable = true) Set<ScalarsOnly> categories\n"
                + IMPLEMENTS_IDENTIFIABLE_LINE
                + "\n"
                + OVERRIDE_LINE
                + COMPARE_TO_LINE
                + CLOSING_BRACE_LINE;

            default -> throw new IllegalArgumentException("Unknown fixture: " + className);
        };
    }

    private static String readApplier(final CompilationPaths paths, final String className) throws IOException {

        final Path applierFile
            = paths.generatedDir().resolve(PACKAGE_PATH + "/" + className + APPLIER_SUFFIX + JAVA_EXT);
        assertThat(applierFile).exists();
        return Files.readString(applierFile);
    }

    private static Path writeSource(final CompilationPaths paths, final String className) throws IOException {

        return paths.writeSource(PACKAGE_PATH + "/" + className + JAVA_EXT, sourceFor(className));
    }

    @Nested
    class ScalarOnlyEntity {

        @Test
        @DisplayName("Emits all three apply* dispatchers and no relationship cases")
        void shouldEmitAllThreeDispatchersForScalarEntity(@TempDir final Path tempDir) throws IOException {

            final CompilationPaths paths = CompilationPaths.under(tempDir);
            final Path sourceFile = writeSource(paths, SCALARS_ONLY_NAME);

            STACK.compile(paths, sourceFile);

            final String applierContent = readApplier(paths, SCALARS_ONLY_NAME);
            assertThat(applierContent).contains(CLASS_HEADER + SCALARS_ONLY_NAME + APPLIER_SUFFIX);
            assertThat(applierContent).contains(GENERATED_FRAGMENT);
            assertThat(applierContent).contains(COMPONENT_FRAGMENT);
            assertThat(applierContent).contains(APPLY_MERGE_DTO_FRAGMENT);
            assertThat(applierContent).contains(APPLY_MERGE_PATCH_FRAGMENT);
            assertThat(applierContent).contains(APPLY_JSON_PATCH_FRAGMENT);
            assertThat(applierContent).contains(AS_SCALAR_ASSIGNMENTS_FRAGMENT);
            assertThat(applierContent).contains(MERGE_DTO_SCALAR_FRAGMENT);
            assertThat(applierContent).contains(MERGE_PATCH_SCALAR_FRAGMENT);
            assertThat(applierContent).contains("ScalarAssignment.scalar(\"name\",");
            assertThat(applierContent).contains("ScalarAssignment.scalar(\"description\",");
            assertThat(applierContent).doesNotContain("ManyToMany");
            assertThat(applierContent).doesNotContain("ManyToOne");
        }
    }

    @Nested
    class WithElementCollectionOfStrings {

        @Test
        @DisplayName("Emits Set-typed wholesale replace + per-element JSON patch cases")
        void shouldEmitElementCollectionCases(@TempDir final Path tempDir) throws IOException {

            final CompilationPaths paths = CompilationPaths.under(tempDir);
            final Path sourceFile = writeSource(paths, WITH_TAGS_NAME);

            STACK.compile(paths, sourceFile);

            final String applierContent = readApplier(paths, WITH_TAGS_NAME);
            assertThat(applierContent).contains(APPLY_MERGE_DTO_FRAGMENT);
            assertThat(applierContent).contains(APPLY_MERGE_PATCH_FRAGMENT);
            assertThat(applierContent).contains(APPLY_JSON_PATCH_FRAGMENT);
            assertThat(applierContent).contains(AS_SCALAR_ASSIGNMENTS_FRAGMENT);
            assertThat(applierContent).contains(".tags(");
            assertThat(applierContent).contains("Set");
            assertThat(applierContent).contains(EMPTY_OPTIONAL_FRAGMENT);
        }
    }

    @Nested
    class WithSingleFkRelationship {

        @Test
        @DisplayName("Emits @ManyToOne wholesale-replace dispatch through the parent() builder setter")
        void shouldEmitParentWholesaleReplace(@TempDir final Path tempDir) throws IOException {

            final CompilationPaths paths = CompilationPaths.under(tempDir);
            final Path sourceFile = writeSource(paths, WITH_PARENT_NAME);

            STACK.compile(paths, sourceFile);

            final String applierContent = readApplier(paths, WITH_PARENT_NAME);
            assertThat(applierContent).contains(APPLY_MERGE_DTO_FRAGMENT);
            assertThat(applierContent).contains(APPLY_MERGE_PATCH_FRAGMENT);
            assertThat(applierContent).contains(APPLY_JSON_PATCH_FRAGMENT);
            assertThat(applierContent).contains(AS_SCALAR_ASSIGNMENTS_FRAGMENT);
            assertThat(applierContent).contains(MERGE_DTO_SCALAR_FRAGMENT);
            assertThat(applierContent).contains(MERGE_PATCH_SCALAR_FRAGMENT);
            assertThat(applierContent).contains(".parent(");
        }
    }

    @Nested
    class WithWholesaleReplaceManyToMany {

        @Test
        @DisplayName("Emits Set wholesale-replace branch when @Relationship(patchable = true) is on a @ManyToMany")
        void shouldEmitWholesaleReplaceForPatchableManyToMany(@TempDir final Path tempDir) throws IOException {

            final CompilationPaths paths = CompilationPaths.under(tempDir);
            final Path sourceFile = writeSource(paths, WITH_CATEGORIES_NAME);

            STACK.compile(paths, sourceFile);

            final String applierContent = readApplier(paths, WITH_CATEGORIES_NAME);
            assertThat(applierContent).contains(APPLY_MERGE_DTO_FRAGMENT);
            assertThat(applierContent).contains(APPLY_MERGE_PATCH_FRAGMENT);
            assertThat(applierContent).contains(APPLY_JSON_PATCH_FRAGMENT);
            assertThat(applierContent).contains(AS_SCALAR_ASSIGNMENTS_FRAGMENT);
            assertThat(applierContent).contains(".categories(");
            assertThat(applierContent).contains(EMPTY_OPTIONAL_FRAGMENT);
        }
    }
}
