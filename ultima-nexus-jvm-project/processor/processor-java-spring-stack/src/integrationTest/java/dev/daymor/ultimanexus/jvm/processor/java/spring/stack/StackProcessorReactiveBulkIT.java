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

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import dev.daymor.ultimanexus.jvm.processor.common.testing.CompilationPaths;
import dev.daymor.ultimanexus.jvm.processor.common.testing.CompilationResult;
import dev.daymor.ultimanexus.jvm.processor.common.testing.ProcessorCompilation;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Integration tests for {@link StackProcessor} covering {@code @Bulk} on a reactive entity: the reactive service
 * mixins, the reactive controller and its collaborators, the predicate-driven writes, and the refusal of an
 * operation whose single-row write is not exposed.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class StackProcessorReactiveBulkIT {

    /** Runs only the stack processor, processing without compiling. */
    private static final ProcessorCompilation STACK = ProcessorCompilation.of(StackProcessor.class);

    /** Test package path. */
    private static final String PACKAGE_PATH = "test/model";

    /** Java file extension. */
    private static final String JAVA_EXT = ".java";

    /** The suffix of the generated controller. */
    private static final String CONTROLLER = "Controller";

    /** The suffix of the generated service. */
    private static final String SERVICE = "Service";

    /** A generated type the plain bulk create must not reference. */
    private static final String SAVE_ALL = "SaveAll";

    /** A generated type only an owned entity references. */
    private static final String SAVE_ALL_OWNED = "SaveAllOwned";

    /** The last bulk operation of a list and the end of the declaration. */
    private static final String DELETE_BY_ID_AND_CLOSE = "BulkOperation.DELETE_ALL_BY_ID})\n";

    /** The entity under test. */
    private static final String ENTITY = "TestNote";

    /** The imports every fixture shares. */
    private static final String IMPORTS = "package test.model;\n\nimport java.util.UUID;\n"
        + "import org.jspecify.annotations.Nullable;\n"
        + "import dev.daymor.ultimanexus.jvm.annotation.Bulk;\n"
        + "import dev.daymor.ultimanexus.jvm.annotation.BulkOperation;\n"
        + "import dev.daymor.ultimanexus.jvm.annotation.BulkStrategy;\n"
        + "import dev.daymor.ultimanexus.jvm.annotation.ExposeReactiveRest;\n"
        + "import dev.daymor.ultimanexus.jvm.annotation.GenerateDto;\n"
        + "import dev.daymor.ultimanexus.jvm.annotation.GenerateDtoMode;\n"
        + "import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;\n"
        + "import dev.daymor.ultimanexus.jvm.annotation.OwnedBy;\n"
        + "import dev.daymor.ultimanexus.jvm.annotation.PersistR2dbc;\n"
        + "import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;\n\n";

    /** The record body every fixture shares. */
    private static final String BODY = "public record TestNote(\n    @Nullable UUID id,\n    @Nullable String text,\n"
        + "    @Nullable String owner\n) implements Identifiable<UUID> {\n\n    @Override\n"
        + "    public int compareTo(final Identifiable<UUID> o) {\n        return 0;\n    }\n}\n";

    /** The end of the annotation listing the three predicate-driven operations. */
    private static final String DELETE_FILTERED_END = "BulkOperation.DELETE_FILTERED})\n";

    /** The reactive filtered-delete controller interface as generated. */
    private static final String DELETE_FILTERED_CONTROLLER
        = "ReactiveControllerDeleteFiltered<TestNoteFilterRequest, UUID>";

    /** The reactive filtered-delete service interface as generated. */
    private static final String DELETE_FILTERED_SERVICE = "ReactiveServiceDeleteFiltered<UUID, TestNoteEntity>";

    /** The filterable declaration the predicate-driven writes need. */
    private static final String QUERYABLE = "@dev.daymor.ultimanexus.jvm.annotation.Queryable(filterable = true)\n";

    /** The declarations every fixture shares. */
    private static final String STACK_ANNOTATIONS
        = "@GenerateDto(mode = GenerateDtoMode.NONE)\n@GenerateStack\n@PersistR2dbc\n@ExposeReactiveRest\n";

    @Test
    @DisplayName("@Bulk(SAVE_ALL) on a reactive entity serves the bulk route through the reactive mixins")
    void shouldServeTheBulkCreateOnReactiveEntity(@TempDir final Path tempDir) throws IOException {

        final CompilationPaths paths = CompilationPaths.under(tempDir);

        final CompilationResult result = STACK.compile(paths, source(paths, STACK_ANNOTATIONS
            + "@Bulk(operations = BulkOperation.SAVE_ALL, defaultStrategy = BulkStrategy.ALL_OR_NOTHING)\n"));

        assertThat(processorErrors(result)).isEmpty();
        final String controller = read(paths, CONTROLLER);
        assertThat(controller)
            .contains("ReactiveControllerSaveAll<UUID, TestNoteEntity, TestNoteEntity, TestNoteEntity>")
            .contains("ReactiveInputPortSaveAll<UUID, TestNoteEntity> getReactiveInputPortSaveAll()")
            .contains("BulkProperties getBulkProperties()")
            .contains("BulkPreferHeaderParser getBulkPreferHeaderParser()")
            .contains("BulkSafetyValidator getBulkSafetyValidator()")
            .contains("BulkResponseEncoder getBulkResponseEncoder()")
            .contains("final BulkProperties bulkProperties")
            .doesNotContain(SAVE_ALL_OWNED);
        final String service = read(paths, SERVICE);
        assertThat(service).contains("ReactiveServiceSaveAll<UUID, TestNoteEntity>")
            .contains("BulkStrategy defaultBulkStrategy()")
            .contains("BulkStrategy.ALL_OR_NOTHING")
            .doesNotContain(SAVE_ALL_OWNED);
    }

    @Test
    @DisplayName("Reactive bulk handlers carry the same OpenAPI response matrix the blocking ones do")
    void shouldDocumentTheBulkHandlersInOpenApiOnReactiveEntity(@TempDir final Path tempDir) throws IOException {

        final CompilationPaths paths = CompilationPaths.under(tempDir);

        final CompilationResult result
            = STACK.compile(paths,
                source(paths, STACK_ANNOTATIONS
                    + "@Bulk(operations = {BulkOperation.SAVE_ALL, BulkOperation.UPDATE_ALL, BulkOperation.PATCH_ALL, "
                    + DELETE_BY_ID_AND_CLOSE));

        assertThat(processorErrors(result)).isEmpty();
        final String controller = read(paths, CONTROLLER);
        assertThat(controller).contains("Mono<ResponseEntity<?>> saveAll(")
            .contains("ReactiveControllerSaveAll.super.saveAll(request, preferHeaders, queryParams)")
            .contains("ReactiveControllerUpdateAll.super.updateAll(request, preferHeaders, queryParams)")
            .contains("ReactiveControllerPatchAll.super.patchAll(body, contentType, preferHeaders, queryParams)")
            .contains("ReactiveControllerDeleteAllById.super.deleteAllById(request, preferHeaders, queryParams)")
            .contains("@ApiResponses")
            .contains("@ApiResponse(responseCode = \"207\"")
            .contains("BulkResult.class");
    }

    @Test
    @DisplayName("@Bulk(SAVE_ALL) on a reactive @OwnedBy entity serves the scope-taking bulk create")
    void shouldServeTheOwnedBulkCreateForReactiveOwnedEntity(@TempDir final Path tempDir) throws IOException {

        final CompilationPaths paths = CompilationPaths.under(tempDir);

        final CompilationResult result = STACK.compile(paths,
            source(paths, STACK_ANNOTATIONS + "@OwnedBy(\"owner\")\n@Bulk(operations = BulkOperation.SAVE_ALL)\n"));

        assertThat(processorErrors(result)).isEmpty();
        assertThat(read(paths, CONTROLLER))
            .contains("ReactiveControllerSaveAllOwned<UUID, TestNoteEntity, TestNoteEntity, TestNoteEntity>")
            .contains("ReactiveInputPortSaveAllOwned<UUID, TestNoteEntity> getReactiveInputPortSaveAllOwned()");
        assertThat(read(paths, SERVICE)).contains("ReactiveServiceSaveAllOwned<UUID, TestNoteEntity>");
    }

    @Test
    @DisplayName("A reactive entity without @Bulk serves no bulk route")
    void shouldServeNoBulkRouteWithoutBulk(@TempDir final Path tempDir) throws IOException {

        final CompilationPaths paths = CompilationPaths.under(tempDir);

        STACK.compile(paths, source(paths, STACK_ANNOTATIONS));

        assertThat(read(paths, CONTROLLER)).doesNotContain(SAVE_ALL).doesNotContain("BulkProperties");
        assertThat(read(paths, SERVICE)).doesNotContain(SAVE_ALL);
    }

    @Test
    @DisplayName("@Bulk(UPDATE_FILTERED, PATCH_FILTERED, DELETE_FILTERED) serves the three predicate-driven routes")
    void shouldServeFilteredWritesOnReactiveEntity(@TempDir final Path tempDir) throws IOException {

        final CompilationPaths paths = CompilationPaths.under(tempDir);

        final CompilationResult result = STACK.compile(paths,
            source(paths,
                STACK_ANNOTATIONS
                    + QUERYABLE
                    + "@Bulk(operations = {BulkOperation.UPDATE_FILTERED, BulkOperation.PATCH_FILTERED, "
                    + DELETE_FILTERED_END));

        assertThat(processorErrors(result)).isEmpty();
        assertThat(read(paths, CONTROLLER))
            .contains("ReactiveControllerUpdateFiltered<TestNoteFilterRequest, UUID, TestNoteEntity, TestNoteEntity>")
            .contains("ReactiveControllerPatchFiltered<TestNoteFilterRequest, UUID, TestNoteEntity>")
            .contains(DELETE_FILTERED_CONTROLLER)
            .contains("getReactiveInputPortUpdateFiltered(")
            .contains("getReactiveInputPortPatchFiltered(")
            .contains("getReactiveInputPortDeleteFiltered(")
            .doesNotContain("unfilteredDeleteOperation");
        assertThat(read(paths, SERVICE)).contains("ReactiveServiceUpdateFiltered<UUID, TestNoteEntity>")
            .contains("ReactiveServicePatchFiltered<UUID, TestNoteEntity>")
            .contains(DELETE_FILTERED_SERVICE)
            .contains("TestNoteEntity rebuildWithIdentity(")
            .contains("TestNoteEntity mergeKeepingMissing(");
    }

    @Test
    @DisplayName("@Bulk(DELETE_ALL) serves the filtered delete route and lets DELETE_ALL's policy guard it")
    void shouldServeDeleteAllThroughTheFilteredDeleteRoute(@TempDir final Path tempDir) throws IOException {

        final CompilationPaths paths = CompilationPaths.under(tempDir);

        final CompilationResult result = STACK.compile(paths,
            source(paths, STACK_ANNOTATIONS + QUERYABLE + "@Bulk(operations = BulkOperation.DELETE_ALL)\n"));

        assertThat(processorErrors(result)).isEmpty();
        assertThat(read(paths, CONTROLLER)).contains(DELETE_FILTERED_CONTROLLER)
            .contains("BulkOperation unfilteredDeleteOperation()")
            .contains("return BulkOperation.DELETE_ALL");
        assertThat(read(paths, SERVICE)).contains(DELETE_FILTERED_SERVICE);
    }

    @Test
    @DisplayName("The owned reactive entity gets the scope-narrowing filtered write services")
    void shouldServeOwnedFilteredWritesOnReactiveOwnedEntity(@TempDir final Path tempDir) throws IOException {

        final CompilationPaths paths = CompilationPaths.under(tempDir);

        final CompilationResult result = STACK.compile(paths, source(paths, STACK_ANNOTATIONS
            + QUERYABLE
            + "@OwnedBy(\"owner\")\n@Bulk(operations = {BulkOperation.UPDATE_FILTERED, BulkOperation.PATCH_FILTERED, "
            + DELETE_FILTERED_END));

        assertThat(processorErrors(result)).isEmpty();
        assertThat(read(paths, SERVICE)).contains("ReactiveServiceUpdateFilteredOwned<UUID, TestNoteEntity>")
            .contains("ReactiveServicePatchFilteredOwned<UUID, TestNoteEntity>")
            .contains("ReactiveServiceDeleteFilteredOwned<UUID, TestNoteEntity>");
    }

    @Test
    @DisplayName("@Bulk(UPDATE_ALL, PATCH_ALL, DELETE_ALL_BY_ID) on a reactive entity serves the three bulk routes")
    void shouldServeReplacePatchAndDeleteOnReactiveEntity(@TempDir final Path tempDir) throws IOException {

        final CompilationPaths paths = CompilationPaths.under(tempDir);

        final CompilationResult result = STACK.compile(paths,
            source(paths,
                STACK_ANNOTATIONS
                    + "@Bulk(operations = {BulkOperation.UPDATE_ALL, BulkOperation.PATCH_ALL, "
                    + DELETE_BY_ID_AND_CLOSE));

        assertThat(processorErrors(result)).isEmpty();
        assertThat(read(paths, CONTROLLER))
            .contains("ReactiveControllerUpdateAll<UUID, TestNoteEntity, TestNoteEntity,")
            .contains("ReactiveControllerPatchAll<UUID, TestNoteEntity,")
            .contains("ReactiveControllerDeleteAllById<UUID>")
            .contains("getIdAdaptedType()");
        assertThat(read(paths, SERVICE)).contains("ReactiveServiceUpdateAll<UUID, TestNoteEntity>")
            .contains("ReactiveServicePatchAll<UUID, TestNoteEntity>")
            .contains("ReactiveServiceDeleteAllById<UUID, TestNoteEntity>");
    }

    private static Path source(final CompilationPaths paths, final String declarations) throws IOException {

        return paths.writeSource(PACKAGE_PATH + "/" + ENTITY + JAVA_EXT, IMPORTS + declarations + BODY);
    }

    private static String read(final CompilationPaths paths, final String suffix) throws IOException {

        final Path generated = paths.generated(PACKAGE_PATH + "/" + ENTITY + suffix + JAVA_EXT);
        assertThat(generated).exists();
        return Files.readString(generated);
    }

    private static List<String> processorErrors(final CompilationResult result) {

        return result.diagnostics()
            .stream()
            .filter(diagnostic -> diagnostic.getKind() == Diagnostic.Kind.ERROR)
            .filter(diagnostic -> diagnostic.getSource() != null
                && diagnostic.getSource().getName().endsWith(ENTITY + JAVA_EXT))
            .map(diagnostic -> diagnostic.getMessage(Locale.ROOT))
            .filter(message -> !message.contains("does not exist") && !message.contains("cannot find symbol"))
            .toList();
    }
}
