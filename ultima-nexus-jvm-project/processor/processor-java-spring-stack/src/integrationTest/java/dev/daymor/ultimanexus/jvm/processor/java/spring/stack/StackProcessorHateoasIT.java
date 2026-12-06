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
 * Integration tests for {@link StackProcessor} covering the
 * {@link dev.daymor.ultimanexus.jvm.annotation.Queryable#hateoas()}
 * codegen weave: per-entity {@code {Entity}LinkBuilder} emission,
 * controller field injection, per-surface {@code EntityModel} /
 * {@code PagedModel} / {@code CursorPagedModel} response wrapping,
 * and write-affordance generation gated on the {@code CrudOperation}
 * mix.
 *
 * <p>
 * Each test compiles a small {@code @GenerateStack} source through
 * the processor and asserts shape-level properties of the generated
 * {@code {Entity}Controller} and (when HATEOAS is on) the
 * {@code {Entity}LinkBuilder}. Runtime behaviour of the wrapped
 * responses is exercised by the example-project functional tests.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class StackProcessorHateoasIT {

    /** Runs only the stack processor, processing without compiling. */
    private static final ProcessorCompilation STACK = ProcessorCompilation.of(StackProcessor.class);

    /** Test package path. */
    private static final String PACKAGE_PATH = "test/model";

    /** Java file extension. */
    private static final String JAVA_EXT = ".java";

    /** Test class name. */
    private static final String TEST_CLASS = "TestCompany";

    /** Controller file suffix. */
    private static final String CONTROLLER_SUFFIX = "Controller";

    /** Link-builder file suffix. */
    private static final String LINK_BUILDER_SUFFIX = "LinkBuilder";

    /** Reusable {@code @Queryable(hateoas = true)} annotation literal. */
    private static final String AT_QUERYABLE_HATEOAS = "@Queryable(hateoas = true)";

    /** {@code @GenerateStack} alone — defaults to all 7 CRUD operations. */
    private static final String CRUD_DEFAULT = "@GenerateStack";

    /** Shared {@code @GenerateStack} annotation literal — kept distinct from {@code SRC_GENERATE_CRUD_IMPORT}. */
    private static final String GENERATE_CRUD_LINE = "@GenerateStack\n";

    /** {@code @GenerateStack} + {@code @Queryable(hateoas = true)} — full ops + HATEOAS on. */
    private static final String CRUD_HATEOAS = GENERATE_CRUD_LINE + AT_QUERYABLE_HATEOAS;

    /** {@code @GenerateStack} + {@code @Queryable(filterable = true, hateoas = true)} — adds find-all-filtered. */
    private static final String CRUD_HATEOAS_FILTERED = "@GenerateStack\n@Queryable(filterable = true, hateoas = true)";

    /** {@code @GenerateStack(operations = {FIND_BY_ID, FIND_ALL})} + HATEOAS — read-only, no write affordances. */
    private static final String CRUD_HATEOAS_READ_ONLY
        = "@GenerateStack(operations = {CrudOperation.FIND_BY_ID, CrudOperation.FIND_ALL})\n" + AT_QUERYABLE_HATEOAS;

    /** {@code @GenerateStack(operations = {SAVE, FIND_BY_ID, ...})} + HATEOAS — no FIND_ALL → no page wrap emitted. */
    private static final String CRUD_HATEOAS_NO_FIND_ALL
        = "@GenerateStack(operations = {CrudOperation.SAVE, CrudOperation.FIND_BY_ID, "
            + "CrudOperation.UPDATE_BY_ID, CrudOperation.PATCH_BY_ID, CrudOperation.DELETE_BY_ID})\n"
            + AT_QUERYABLE_HATEOAS;

    /** Snippet emitted by the find-by-id HATEOAS override — the self-link wrap. */
    private static final String EXPECTED_ENTITY_MODEL_WRAP = "EntityModel.of(entity).add(selfLink)";

    /** Snippet emitted by the find-by-id HATEOAS override — the affordances builder. */
    private static final String EXPECTED_AFFORDANCES_BUILDER = "Affordances.of(linkBuilder.selfFor(";

    /** Snippet emitted by the find-by-id HATEOAS override — the {@code PUT} affordance. */
    private static final String EXPECTED_HTTP_METHOD_PUT = "HttpMethod.PUT";

    /** Snippet emitted by the find-by-id HATEOAS override — the {@code PATCH} affordance. */
    private static final String EXPECTED_HTTP_METHOD_PATCH = "HttpMethod.PATCH";

    /** Snippet emitted by the find-by-id HATEOAS override — the {@code DELETE} affordance. */
    private static final String EXPECTED_HTTP_METHOD_DELETE = "HttpMethod.DELETE";

    /** Snippet emitted by the page-wrapping override — the cursor-branch instanceof guard. */
    private static final String EXPECTED_CURSOR_BRANCH = "if (raw.getBody() instanceof CursoredPage<?> cursored)";

    /** Snippet emitted by the page-wrapping override — the offset-branch instanceof guard. */
    private static final String EXPECTED_OFFSET_BRANCH = "if (raw.getBody() instanceof Page<?> page)";

    /** Snippet emitted by the page-wrapping override — the cursor-branch assembler call. */
    private static final String EXPECTED_CURSOR_ASSEMBLE
        = "CursorPagedModelAssembler.assemble(cursored, cursorEncoder, urlPrefix,";

    /** Snippet emitted by the page-wrapping override — the offset-branch model construction. */
    private static final String EXPECTED_PAGED_MODEL_OF = "PagedModel.of(content, metadata)";

    /**
     * Minimum count of {@link #EXPECTED_AFFORDANCES_BUILDER} occurrences in the generated controller when the
     * operation set is "all" — one per entity-shaping surface (findById + save + updateById + patchById +
     * paged-row offset + paged-row cursor = 6).
     */
    private static final long MIN_AFFORDANCES = 6L;

    /** Snippet emitted by every entity-shaping HATEOAS override — the IANA {@code edit} link rel. */
    private static final String EXPECTED_EDIT_LINK = "entityModel.add(linkBuilder.editFor(urlPrefix, entity.getId()))";

    /** Snippet emitted by every entity-shaping HATEOAS override — the IANA {@code collection} link rel. */
    private static final String EXPECTED_COLLECTION_LINK = "entityModel.add(linkBuilder.collectionTemplate(urlPrefix))";

    /** Snippet emitted by the offset-paged branch — the IANA {@code search} link rel. */
    private static final String EXPECTED_SEARCH_LINK_PAGED = "paged.add(linkBuilder.searchTemplate(urlPrefix))";

    /** Snippet emitted by the cursor-paged branch — the IANA {@code search} link rel. */
    private static final String EXPECTED_SEARCH_LINK_CURSOR = "cursorModel.add(linkBuilder.searchTemplate(urlPrefix))";

    /**
     * Minimum count of {@link #EXPECTED_EDIT_LINK} / {@link #EXPECTED_COLLECTION_LINK} occurrences when the
     * operation set is "all" — one per single-entity surface (findById + save + updateById + patchById = 4).
     */
    private static final long MIN_ENTITY_RELS = 4L;

    /** Snippet emitted by the link builder for every relationship-link method declaration. */
    private static final String EXPECTED_REL_LINKS_METHOD = "public LinkBag relationshipLinks(";

    /** Snippet emitted by the link builder for the singular {@code owner} link bag entry. */
    private static final String EXPECTED_OWNER_BAG_ADD = "bagBuilder.add(\"owner\"";

    /** Pre-allocated capacity for the {@code @Relationship(...)} attribute-list builder — covers the longest case. */
    private static final int REL_ATTRS_CAPACITY = 64;

    /** Length of an empty {@code "()"} attribute list — the gate for emitting bare {@code @Relationship}. */
    private static final int EMPTY_REL_ATTRS_LEN = 2;

    /** Shared package declaration for every generated source-string template the IT compiles. */
    private static final String SRC_PACKAGE_DECL = "package test.model;\n";

    /** Shared {@code java.util.UUID} import for every generated source-string template. */
    private static final String SRC_UUID_IMPORT = "import java.util.UUID;\n";

    /** Shared {@code @Nullable} import for every generated source-string template. */
    private static final String SRC_NULLABLE_IMPORT = "import org.jspecify.annotations.Nullable;\n";

    /** Shared {@code @GenerateStack} import for every generated source-string template. */
    private static final String SRC_GENERATE_CRUD_IMPORT
        = "import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;\n";

    /** Shared {@code @Queryable} import for source templates that opt into the query surface. */
    private static final String SRC_QUERYABLE_IMPORT = "import dev.daymor.ultimanexus.jvm.annotation.Queryable;\n";

    /** Shared {@code @GenerateDto} + {@code GenerateDtoMode} imports pinning fixtures to the classic SAME shape. */
    private static final String SRC_GENERATE_DTO_IMPORTS = "import dev.daymor.ultimanexus.jvm.annotation.GenerateDto;\n"
        + "import dev.daymor.ultimanexus.jvm.annotation.GenerateDtoMode;\n";

    /** Shared {@code @GenerateDto(mode = NONE)} pin keeping the HATEOAS fixtures on the entity-typed stack. */
    private static final String SRC_GENERATE_DTO_NONE = "@GenerateDto(mode = GenerateDtoMode.NONE)\n";

    /** Shared {@code Identifiable} import for every generated source-string template. */
    private static final String SRC_IDENTIFIABLE_IMPORT
        = "import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;\n";

    /** Shared header for the {@code TestCompany} record declaration line. */
    private static final String SRC_TEST_COMPANY_RECORD_HEADER = "public record TestCompany(\n";

    /** Shared {@code id} record component used by every generated source-string template. */
    private static final String SRC_ID_COMPONENT = "    @Nullable UUID id,\n";

    /** Shared {@code name} component used by the simple no-relationship templates (terminal — no trailing comma). */
    private static final String SRC_NAME_COMPONENT_TERMINAL = "    @Nullable String name\n";

    /** Shared {@code Identifiable<UUID>} closing block (record signature suffix + compareTo override). */
    private static final String SRC_IDENTIFIABLE_CLOSE = ") implements Identifiable<UUID> {\n"
        + "\n"
        + "    @Override\n"
        + "    public int compareTo(final Identifiable<UUID> o) {\n"
        + "        return 0;\n"
        + "    }\n"
        + "}\n";

    @Test
    @DisplayName("@GenerateStack without @Queryable(hateoas = true) emits no link builder + no HATEOAS imports")
    void shouldEmitNoHateoasArtefactsByDefault(@TempDir final Path tempDir) throws IOException {

        final CompilationPaths paths = CompilationPaths.under(tempDir);
        writeTestSource(paths, CRUD_DEFAULT, false);

        STACK.compileAll(paths);

        assertThat(generatedFile(paths, LINK_BUILDER_SUFFIX)).doesNotExist();
        final String controller = readGenerated(paths, CONTROLLER_SUFFIX);
        assertThat(controller).doesNotContain("EntityModel");
        assertThat(controller).doesNotContain("PagedModel");
        assertThat(controller).doesNotContain("CursorPagedModelAssembler");
        assertThat(controller).doesNotContain("LinkBuilder linkBuilder");
        assertThat(controller).doesNotContain("HateoasLinkContextResolver");
        assertThat(controller).doesNotContain("editFor(");
        assertThat(controller).doesNotContain("collectionTemplate(");
        assertThat(controller).doesNotContain("searchTemplate(");
    }

    @Test
    @DisplayName("@Queryable(hateoas = true) with all ops emits link builder + write affordances + cursor branch")
    void shouldEmitFullHateoasWeaveWithWriteAffordances(@TempDir final Path tempDir) throws IOException {

        final CompilationPaths paths = CompilationPaths.under(tempDir);
        writeTestSource(paths, CRUD_HATEOAS, true);

        STACK.compileAll(paths);

        assertThat(generatedFile(paths, LINK_BUILDER_SUFFIX)).exists();
        final String linkBuilder = readGenerated(paths, LINK_BUILDER_SUFFIX);
        assertThat(linkBuilder).contains("public final class TestCompanyLinkBuilder");
        assertThat(linkBuilder).contains("LinkContributionRegistry");
        assertThat(linkBuilder).contains("public Link selfFor(");
        assertThat(linkBuilder).contains("public Link editFor(");
        assertThat(linkBuilder).contains("public Link collectionTemplate(");
        assertThat(linkBuilder).contains("public List<Link> pageLinks(");

        final String controller = readGenerated(paths, CONTROLLER_SUFFIX);
        assertThat(controller).contains("private final TestCompanyLinkBuilder linkBuilder;");
        assertThat(controller).contains("private final HateoasLinkContextResolver hateoasLinkContextResolver;");
        assertThat(controller).contains("private final CursorEncoder cursorEncoder;");
        assertThat(controller).contains(EXPECTED_ENTITY_MODEL_WRAP);
        assertThat(controller).contains(EXPECTED_AFFORDANCES_BUILDER);
        assertThat(controller).contains(EXPECTED_HTTP_METHOD_PUT);
        assertThat(controller).contains(EXPECTED_HTTP_METHOD_PATCH);
        assertThat(controller).contains(EXPECTED_HTTP_METHOD_DELETE);
        assertThat(controller).contains(EXPECTED_CURSOR_BRANCH);
        assertThat(controller).contains(EXPECTED_OFFSET_BRANCH);
        assertThat(controller).contains(EXPECTED_CURSOR_ASSEMBLE);
        assertThat(controller).contains(EXPECTED_PAGED_MODEL_OF);
        // Affordances must appear on EVERY HATEOAS-emitting surface — not only findById, but also
        // save, updateById, patchById, and on each row of paged responses (offset + cursor).
        assertThat(controller.lines().filter(line -> line.contains(EXPECTED_AFFORDANCES_BUILDER)).count())
            .as("Affordances chain emitted on every entity-shaping surface (findById + save + update + patch "
                + "+ paged-row offset + paged-row cursor)")
            .isGreaterThanOrEqualTo(MIN_AFFORDANCES);
        assertThat(controller).contains("Affordances.of(linkBuilder.selfFor(urlPrefix, row.getId()))");
        assertThat(controller).contains("Affordances.of(linkBuilder.selfFor(urlPrefix, typedRow.getId()))");
        // IANA edit + collection rels — emitted on every single-entity wrap (findById + save + update + patch).
        assertThat(controller.lines().filter(line -> line.contains(EXPECTED_EDIT_LINK)).count())
            .as("edit rel emitted on every single-entity wrap (findById + save + updateById + patchById)")
            .isGreaterThanOrEqualTo(MIN_ENTITY_RELS);
        assertThat(controller.lines().filter(line -> line.contains(EXPECTED_COLLECTION_LINK)).count())
            .as("collection rel emitted on every single-entity wrap (findById + save + updateById + patchById)")
            .isGreaterThanOrEqualTo(MIN_ENTITY_RELS);
    }

    @Test
    @DisplayName("@Queryable(hateoas = true) with read-only ops emits link builder but no write affordances")
    void shouldNotEmitWriteAffordancesWhenOnlyReadOpsRequested(@TempDir final Path tempDir) throws IOException {

        final CompilationPaths paths = CompilationPaths.under(tempDir);
        writeTestSource(paths, CRUD_HATEOAS_READ_ONLY, true);

        STACK.compileAll(paths);

        assertThat(generatedFile(paths, LINK_BUILDER_SUFFIX)).exists();
        final String controller = readGenerated(paths, CONTROLLER_SUFFIX);
        assertThat(controller).contains(EXPECTED_ENTITY_MODEL_WRAP);
        assertThat(controller).doesNotContain(EXPECTED_AFFORDANCES_BUILDER);
        assertThat(controller).doesNotContain(EXPECTED_HTTP_METHOD_PUT);
        assertThat(controller).doesNotContain(EXPECTED_HTTP_METHOD_PATCH);
        assertThat(controller).doesNotContain(EXPECTED_HTTP_METHOD_DELETE);
        // Read-only entities still get the collection rel (always-on for single-entity wraps), but no edit rel.
        assertThat(controller).contains(EXPECTED_COLLECTION_LINK);
        assertThat(controller).doesNotContain(EXPECTED_EDIT_LINK);
    }

    @Test
    @DisplayName("@Queryable(hateoas = true) without FIND_ALL emits link builder but no page wrap override")
    void shouldNotEmitPageWrapOverrideWhenFindAllDisabled(@TempDir final Path tempDir) throws IOException {

        final CompilationPaths paths = CompilationPaths.under(tempDir);
        writeTestSource(paths, CRUD_HATEOAS_NO_FIND_ALL, true);

        STACK.compileAll(paths);

        assertThat(generatedFile(paths, LINK_BUILDER_SUFFIX)).exists();
        final String controller = readGenerated(paths, CONTROLLER_SUFFIX);
        assertThat(controller).contains(EXPECTED_ENTITY_MODEL_WRAP);
        assertThat(controller).doesNotContain(EXPECTED_PAGED_MODEL_OF);
        assertThat(controller).doesNotContain(EXPECTED_CURSOR_BRANCH);
        assertThat(controller).doesNotContain(EXPECTED_OFFSET_BRANCH);
    }

    @Test
    @DisplayName("@Relationship(generate = FIND) on a *ToOne emits a singular relationship link in the link builder")
    void shouldEmitSingularRelationshipLinkWhenRelationshipFindEnabled(@TempDir final Path tempDir) throws IOException {

        final CompilationPaths paths = CompilationPaths.under(tempDir);
        writeRelationshipTestSource(paths, true, false);

        STACK.compileAll(paths);

        assertThat(generatedFile(paths, LINK_BUILDER_SUFFIX)).exists();
        final String linkBuilder = readGenerated(paths, LINK_BUILDER_SUFFIX);
        // Relationship-derived link rel + URL + null-guard around the dereference.
        assertThat(linkBuilder).contains(EXPECTED_REL_LINKS_METHOD);
        assertThat(linkBuilder).contains("entity.getOwner() != null");
        assertThat(linkBuilder).contains(EXPECTED_OWNER_BAG_ADD);
        assertThat(linkBuilder).contains("\"/owners/\"");

        // Controller wires the relationshipLinks call into every entity-shaping wrap.
        final String controller = readGenerated(paths, CONTROLLER_SUFFIX);
        assertThat(controller).contains("linkBuilder.relationshipLinks(entity, urlPrefix)");
    }

    @Test
    @DisplayName("@Relationship(hateoasLink = false) suppresses the relationship link from the link builder")
    void shouldNotEmitRelationshipLinkWhenHateoasLinkOptedOut(@TempDir final Path tempDir) throws IOException {

        final CompilationPaths paths = CompilationPaths.under(tempDir);
        writeRelationshipTestSource(paths, true, true);

        STACK.compileAll(paths);

        final String linkBuilder = readGenerated(paths, LINK_BUILDER_SUFFIX);
        // Method exists for the caller's convenience but emits no entry for the opted-out relationship.
        assertThat(linkBuilder).contains(EXPECTED_REL_LINKS_METHOD);
        assertThat(linkBuilder).doesNotContain(EXPECTED_OWNER_BAG_ADD);
    }

    @Test
    @DisplayName("@Queryable(filterable = true, hateoas = true) emits cursor + offset branches in findAllFiltered")
    void shouldEmitCursorAndOffsetBranchesInFindAllFilteredOverride(@TempDir final Path tempDir) throws IOException {

        final CompilationPaths paths = CompilationPaths.under(tempDir);
        writeTestSource(paths, CRUD_HATEOAS_FILTERED, true);

        STACK.compileAll(paths);

        final String controller = readGenerated(paths, CONTROLLER_SUFFIX);
        assertThat(controller).contains("MvcControllerFindAllFiltered.super.findAllFiltered(filter, query)");
        assertThat(controller).contains(EXPECTED_CURSOR_BRANCH);
        assertThat(controller).contains(EXPECTED_OFFSET_BRANCH);
        assertThat(controller).contains(EXPECTED_CURSOR_ASSEMBLE);
        // IANA search rel — emitted on both the offset (paged) and cursor branches when filterable.
        assertThat(controller).contains(EXPECTED_SEARCH_LINK_PAGED);
        assertThat(controller).contains(EXPECTED_SEARCH_LINK_CURSOR);
        // The filter-request component names appear inside the URI Template Level 3 SEARCH_TEMPLATE constant
        // on the link builder — assert it landed on the link builder source.
        final String linkBuilder = readGenerated(paths, LINK_BUILDER_SUFFIX);
        assertThat(linkBuilder).contains("public Link searchTemplate(");
        assertThat(linkBuilder).contains("SEARCH_TEMPLATE");
    }

    private static String testSource(final String annotationBlock, final boolean withQueryableImport) {

        final String extraImport;

        if (withQueryableImport) {

            extraImport = SRC_QUERYABLE_IMPORT + "import dev.daymor.ultimanexus.jvm.annotation.CrudOperation;\n";
        } else {

            extraImport = "";
        }
        return SRC_PACKAGE_DECL
            + "\n"
            + SRC_UUID_IMPORT
            + SRC_NULLABLE_IMPORT
            + SRC_GENERATE_CRUD_IMPORT
            + SRC_GENERATE_DTO_IMPORTS
            + extraImport
            + SRC_IDENTIFIABLE_IMPORT
            + "\n"
            + annotationBlock
            + "\n"
            + SRC_GENERATE_DTO_NONE
            + SRC_TEST_COMPANY_RECORD_HEADER
            + SRC_ID_COMPONENT
            + SRC_NAME_COMPONENT_TERMINAL
            + SRC_IDENTIFIABLE_CLOSE;
    }

    private static Path writeTestSource(
        final CompilationPaths paths, final String annotationBlock, final boolean withQueryableImport)
        throws IOException {

        return paths.writeSource(PACKAGE_PATH + "/" + TEST_CLASS + JAVA_EXT,
            testSource(annotationBlock, withQueryableImport));
    }

    /**
     * Writes two source files: a {@code TestCompany} entity declaring a {@code @Relationship(generate = FIND)}
     * to a generated {@code Owner} target, and the {@code Owner} entity itself. This is the minimal shape needed
     * to exercise relationship-link emission end-to-end through the processor pipeline.
     *
     * @param  paths       the compilation directories.
     * @param  withFind    when {@code true} the relationship declares {@code generate = FIND}; otherwise the
     *                     relationship has no codegen flags (no reachable endpoint).
     * @param  withOptOut  when {@code true} the relationship sets {@code hateoasLink = false} to suppress the
     *                     link emission.
     * @throws IOException when the source files cannot be written.
     */
    private static
        void writeRelationshipTestSource(final CompilationPaths paths, final boolean withFind, final boolean withOptOut)
            throws IOException {

        paths.writeSource(PACKAGE_PATH + "/" + TEST_CLASS + JAVA_EXT, relationshipCompanySource(withFind, withOptOut));
        paths.writeSource(PACKAGE_PATH + "/Owner" + JAVA_EXT, ownerSource());
    }

    private static String relationshipCompanySource(final boolean withFind, final boolean withOptOut) {

        final StringBuilder relAttrs = new StringBuilder(REL_ATTRS_CAPACITY).append('(');

        if (withFind) {

            relAttrs.append("generate = RelationshipFeature.FIND");
        }

        if (withOptOut) {

            if (withFind) {

                relAttrs.append(", ");
            }
            relAttrs.append("hateoasLink = false");
        }
        relAttrs.append(')');
        final String relAnnotation;

        if (relAttrs.length() == EMPTY_REL_ATTRS_LEN) {

            relAnnotation = "@Relationship\n";
        } else {

            relAnnotation = "@Relationship" + relAttrs + "\n";
        }
        return SRC_PACKAGE_DECL
            + "\n"
            + SRC_UUID_IMPORT
            + SRC_NULLABLE_IMPORT
            + SRC_GENERATE_CRUD_IMPORT
            + SRC_QUERYABLE_IMPORT
            + SRC_GENERATE_DTO_IMPORTS
            + "import dev.daymor.ultimanexus.jvm.annotation.Relationship;\n"
            + "import dev.daymor.ultimanexus.jvm.annotation.RelationshipFeature;\n"
            + SRC_IDENTIFIABLE_IMPORT
            + "\n"
            + GENERATE_CRUD_LINE
            + SRC_GENERATE_DTO_NONE
            + "@Queryable(filterable = true, hateoas = true)\n"
            + SRC_TEST_COMPANY_RECORD_HEADER
            + SRC_ID_COMPONENT
            + "    @Nullable String name,\n"
            + "    "
            + relAnnotation
            + "    @Nullable Owner owner\n"
            + SRC_IDENTIFIABLE_CLOSE;
    }

    private static String ownerSource() {

        return SRC_PACKAGE_DECL
            + "\n"
            + SRC_UUID_IMPORT
            + SRC_NULLABLE_IMPORT
            + SRC_GENERATE_CRUD_IMPORT
            + SRC_GENERATE_DTO_IMPORTS
            + SRC_IDENTIFIABLE_IMPORT
            + "\n"
            + GENERATE_CRUD_LINE
            + SRC_GENERATE_DTO_NONE
            + "public record Owner(\n"
            + SRC_ID_COMPONENT
            + SRC_NAME_COMPONENT_TERMINAL
            + SRC_IDENTIFIABLE_CLOSE;
    }

    private static Path generatedFile(final CompilationPaths paths, final String suffix) {

        return paths.generated(PACKAGE_PATH + "/" + TEST_CLASS + suffix + JAVA_EXT);
    }

    private static String readGenerated(final CompilationPaths paths, final String suffix) throws IOException {

        final Path file = generatedFile(paths, suffix);
        assertThat(file).exists();
        return Files.readString(file);
    }
}
