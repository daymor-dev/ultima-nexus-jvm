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
 * Integration tests for {@link StackProcessor} covering the
 * {@link dev.daymor.ultimanexus.jvm.annotation.Bulk} annotation's
 * predicate-driven filtered-write operations
 * ({@code UPDATE_FILTERED}, {@code PATCH_FILTERED},
 * {@code DELETE_FILTERED}) and their wiring across the repository,
 * output port, service, input adapter, and controller layers.
 *
 * <p>
 * Verifies that {@code @Bulk(operations = {UPDATE_FILTERED,
 * PATCH_FILTERED, DELETE_FILTERED})} combined with
 * {@code @Queryable(filterable = true)} produces the filtered-write
 * superinterfaces on every generated stack class and that the whole
 * stack compiles cleanly.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class StackProcessorBulkIT {

    /** Runs only the stack processor, processing without compiling. */
    private static final ProcessorCompilation STACK = ProcessorCompilation.of(StackProcessor.class);

    /** Test package path. */
    private static final String PACKAGE_PATH = "test/model";

    /** Java file extension. */
    private static final String JAVA_EXT = ".java";

    /** Test class name. */
    private static final String TEST_CLASS = "TestCompany";

    /** Generated repository file suffix. */
    private static final String REPOSITORY_SUFFIX = "Repository";

    /** Generated output-port interface file suffix. */
    private static final String OUTPUT_PORT_SUFFIX = "OutputPort";

    /** Generated persistence-adapter file suffix (concrete output-port impl). */
    private static final String PERSISTENCE_ADAPTER_SUFFIX = "PersistenceAdapter";

    /** Generated service file suffix. */
    private static final String SERVICE_SUFFIX = "Service";

    /** Generated input-adapter file suffix. */
    private static final String INPUT_ADAPTER_SUFFIX = "InputAdapter";

    /** Generated controller file suffix. */
    private static final String CONTROLLER_SUFFIX = "Controller";

    /** {@code getBulkProperties()} accessor signature shared by the bulk-support assertions. */
    private static final String GET_BULK_PROPERTIES = "BulkProperties getBulkProperties()";

    /** {@code getBulkPreferHeaderParser()} accessor signature shared by the bulk-support assertions. */
    private static final String GET_PREFER_PARSER = "BulkPreferHeaderParser getBulkPreferHeaderParser()";

    /** {@code getBulkSafetyValidator()} accessor signature shared by the bulk-support assertions. */
    private static final String GET_SAFETY_VALIDATOR = "BulkSafetyValidator getBulkSafetyValidator()";

    /** {@code getBulkResponseEncoder()} accessor signature shared by the bulk-support assertions. */
    private static final String GET_RESPONSE_ENCODER = "BulkResponseEncoder getBulkResponseEncoder()";

    /** The {@code @Bulk} import line shared by the fixtures. */
    private static final String BULK_IMPORT = "import dev.daymor.ultimanexus.jvm.annotation.Bulk;\n";

    /** The stack declaration the fixtures share. */
    private static final String GENERATE_STACK = "@GenerateStack\n";

    /** Imports + record footer shared by the {@code @Bulk} fixtures. */
    private static final String SOURCE_PREAMBLE = "package test.model;\n\nimport java.util.UUID;\n"
        + "import org.jspecify.annotations.Nullable;\n"
        + BULK_IMPORT
        + "import dev.daymor.ultimanexus.jvm.annotation.BulkOperation;\n"
        + "import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;\n"
        + "import dev.daymor.ultimanexus.jvm.annotation.GenerateDto;\n"
        + "import dev.daymor.ultimanexus.jvm.annotation.GenerateDtoMode;\n"
        + "import dev.daymor.ultimanexus.jvm.annotation.Queryable;\n"
        + "import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;\n\n"
        + GENERATE_STACK
        + "@GenerateDto(mode = GenerateDtoMode.NONE)\n";

    /** Record body + footer shared by the {@code @Bulk} fixtures. */
    private static final String SOURCE_FOOTER = "public record TestCompany(\n    @Nullable UUID id,\n"
        + "    @Nullable String name\n) implements Identifiable<UUID> {\n\n    @Override\n"
        + "    public int compareTo(final Identifiable<UUID> o) {\n        return 0;\n    }\n}\n";

    /** The documented refusal of a reused idempotency key. */
    private static final String KEY_REUSE_REFUSAL
        = "The Idempotency-Key was already used with a different request body";

    /** The generated bulk-save contract fragment. */
    private static final String SAVE_ALL_FRAGMENT = "SaveAll";

    /** {@code @Queryable(filterable = true)} annotation line shared by the filtered fixtures. */
    private static final String QUERYABLE_LINE = "@Queryable(filterable = true)\n";

    /** Trailing fragment of a {@code @Bulk(operations = {...DELETE_FILTERED})} declaration. */
    private static final String DELETE_FILTERED_TAIL = "BulkOperation.DELETE_FILTERED})\n";

    /** Generated {@code RepositoryDeleteFiltered} superinterface assertion fragment. */
    private static final String REPOSITORY_DELETE_FILTERED = "RepositoryDeleteFiltered<UUID, TestCompanyEntity>";

    /** Generated {@code RepositoryDeleteAllById} superinterface assertion fragment. */
    private static final String REPOSITORY_DELETE_ALL_BY_ID = "RepositoryDeleteAllById<UUID, TestCompanyEntity>";

    /** Generated {@code RepositorySaveAll} superinterface assertion fragment. */
    private static final String REPOSITORY_SAVE_ALL = "RepositorySaveAll<UUID, TestCompanyEntity>";

    /** Generated {@code OutputPortDeleteFiltered} superinterface assertion fragment. */
    private static final String OUTPUT_PORT_DELETE_FILTERED = "OutputPortDeleteFiltered<UUID>";

    /** Generated {@code OutputPortDeleteAllById} superinterface assertion fragment. */
    private static final String OUTPUT_PORT_DELETE_ALL_BY_ID = "OutputPortDeleteAllById<UUID>";

    /** Source for a {@code @Bulk} entity exposing all three filtered-write operations. */
    private static final String FILTERED_BULK_SOURCE = SOURCE_PREAMBLE
        + QUERYABLE_LINE
        + "@Bulk(operations = {BulkOperation.UPDATE_FILTERED, BulkOperation.PATCH_FILTERED, "
        + DELETE_FILTERED_TAIL
        + SOURCE_FOOTER;

    /** Source for a {@code @Bulk} entity persisted by Spring Data JDBC rather than JPA. */
    private static final String JDBC_BULK_SOURCE = SOURCE_PREAMBLE
        .replace(BULK_IMPORT, BULK_IMPORT + "import dev.daymor.ultimanexus.jvm.annotation.PersistJdbc;\n")
        .replace(GENERATE_STACK, GENERATE_STACK + "@PersistJdbc\n")
        + "@Bulk(operations = {BulkOperation.SAVE_ALL})\n"
        + SOURCE_FOOTER;

    /** Opening of an {@code @Bulk} declaration listing the create, replace and patch envelope operations. */
    private static final String ENVELOPE_BULK_HEAD
        = "@Bulk(operations = {BulkOperation.SAVE_ALL, BulkOperation.UPDATE_ALL, BulkOperation.PATCH_ALL, ";

    /** The generated bulk delete-by-ids call fragment. */
    private static final String DELETE_ALL_BY_ID_CALL = "deleteAllById(";

    /** Source for a {@code @Bulk} entity exposing the four envelope-bulk operations. */
    private static final String ENVELOPE_BULK_SOURCE
        = SOURCE_PREAMBLE + ENVELOPE_BULK_HEAD + "BulkOperation.DELETE_ALL_BY_ID})\n" + SOURCE_FOOTER;

    /**
     * Source for a {@code @Bulk} entity exposing both a body-driven {@code DELETE_ALL_BY_ID} and a
     * predicate-driven {@code DELETE_FILTERED} — the combination whose generated repository must
     * extend both delete superinterfaces without an inherited-defaults clash.
     */
    private static final String DUAL_DELETE_BULK_SOURCE = SOURCE_PREAMBLE
        + QUERYABLE_LINE
        + "@Bulk(operations = {BulkOperation.SAVE_ALL, BulkOperation.DELETE_ALL_BY_ID, "
        + DELETE_FILTERED_TAIL
        + SOURCE_FOOTER;

    /** Source for a {@code @Bulk} entity that overrides the body-driven item cap. */
    private static final String OVERRIDDEN_BULK_SOURCE = SOURCE_PREAMBLE
        + "@Bulk(operations = {BulkOperation.SAVE_ALL, BulkOperation.UPDATE_ALL}, maxItemsPerRequest = 25)\n"
        + SOURCE_FOOTER;

    /** Source for an {@code @OwnedBy} entity exposing every envelope and filtered bulk operation. */
    private static final String OWNED_BULK_SOURCE = SOURCE_PREAMBLE
        .replace(BULK_IMPORT,
            BULK_IMPORT
                + "import dev.daymor.ultimanexus.jvm.annotation.OwnedBy;\n"
                + "import dev.daymor.ultimanexus.jvm.annotation.Patch;\n"
                + "import dev.daymor.ultimanexus.jvm.annotation.PatchStrategy;\n")
        .replace("GenerateDtoMode.NONE", "GenerateDtoMode.SINGLE")
        + QUERYABLE_LINE
        + "@OwnedBy(value = \"owner\", sharedRoles = \"ADMIN\")\n"
        // A record cannot be rebuilt field by field, so the fixture patches by document rather than by DTO merge.
        + "@Patch(value = PatchStrategy.MERGE_PATCH,\n"
        + "    allowed = {PatchStrategy.MERGE_PATCH, PatchStrategy.JSON_PATCH})\n"
        + ENVELOPE_BULK_HEAD
        + "BulkOperation.DELETE_ALL_BY_ID, BulkOperation.UPDATE_FILTERED, BulkOperation.PATCH_FILTERED, "
        + DELETE_FILTERED_TAIL
        + SOURCE_FOOTER.replace("    @Nullable String name\n",
            "    @Nullable String name,\n    @Nullable String owner\n");

    @Test
    @DisplayName("@Bulk on an @OwnedBy entity compiles and wires the owner-deciding bulk services")
    void shouldWireOwnerDecidingBulkServicesOnOwnedEntity(@TempDir final Path tempDir) throws IOException {

        final CompilationPaths paths = CompilationPaths.under(tempDir);
        final Path sourceFile = writeTestSource(paths, OWNED_BULK_SOURCE);

        final CompilationResult result = STACK.compile(paths, sourceFile);

        // Generated at all proves the processor no longer refuses the combination.
        assertThat(processorErrors(result)).isEmpty();
        final String service = readLayered(paths, SERVICE_SUFFIX);
        assertThat(service).contains("ServiceSaveAllOwned<UUID,")
            .contains("ServiceUpdateAllOwned<UUID,")
            .contains("ServicePatchAllOwned<UUID,")
            .contains("ServiceDeleteAllByIdOwned<UUID,");

        final String persistenceAdapter = readLayered(paths, PERSISTENCE_ADAPTER_SUFFIX);
        assertThat(persistenceAdapter).contains("deleteAllFiltered(filter, limits, ownership.writable())")
            .doesNotContain(DELETE_ALL_BY_ID_CALL);
    }

    @Test
    @DisplayName("An idempotent entity documents 422 for a reused Idempotency-Key on its bulk operations")
    void shouldDocumentKeyReuseRefusalOnIdempotentBulkOperations(@TempDir final Path tempDir) throws IOException {

        final CompilationPaths paths = CompilationPaths.under(tempDir);
        final String idempotent = SOURCE_PREAMBLE
            .replace(BULK_IMPORT, BULK_IMPORT + "import dev.daymor.ultimanexus.jvm.annotation.ApiMeta;\n")
            .replace(GENERATE_STACK, GENERATE_STACK + "@ApiMeta(idempotent = true)\n")
            + "@Bulk(operations = {BulkOperation.SAVE_ALL, BulkOperation.UPDATE_ALL})\n"
            + SOURCE_FOOTER;

        STACK.compile(paths, writeTestSource(paths, idempotent));

        assertThat(readGenerated(paths, CONTROLLER_SUFFIX)).contains(KEY_REUSE_REFUSAL);
    }

    @Test
    @DisplayName("An entity that is not idempotent does not document the key-reuse refusal")
    void shouldNotDocumentKeyReuseRefusalWhenEntityIsNotIdempotent(@TempDir final Path tempDir) throws IOException {

        final CompilationPaths paths = CompilationPaths.under(tempDir);

        STACK.compile(paths, writeTestSource(paths, ENVELOPE_BULK_SOURCE));

        assertThat(readGenerated(paths, CONTROLLER_SUFFIX)).doesNotContain(KEY_REUSE_REFUSAL);
    }

    @Test
    @DisplayName("@Bulk SAVE_ALL on a @PersistJdbc entity wires the port surface the service requires")
    void shouldWireSaveAllOnJdbcOutputPort(@TempDir final Path tempDir) throws IOException {

        final CompilationPaths paths = CompilationPaths.under(tempDir);
        final Path sourceFile = writeTestSource(paths, JDBC_BULK_SOURCE);

        STACK.compile(paths, sourceFile);

        final String entity = readGenerated(paths, "Entity");
        assertThat(entity).as("the entity is Spring Data JDBC mapped").contains("relational.core.mapping.Table");
        assertThat(entity).as("no JPA mapping").doesNotContain("jakarta.persistence");

        // The generated service declares the SaveAll contract, so the output port must supply it —
        // otherwise the generated application does not compile at all.
        assertThat(readGenerated(paths, SERVICE_SUFFIX)).as("service requires the bulk save")
            .contains(SAVE_ALL_FRAGMENT);
        assertThat(readGenerated(paths, OUTPUT_PORT_SUFFIX)).as("port provides the bulk save")
            .contains(SAVE_ALL_FRAGMENT);
    }

    @Test
    @DisplayName("@Bulk filtered-write ops wire the Repository*Filtered superinterfaces + their default methods")
    void shouldWireFilteredWriteRepository(@TempDir final Path tempDir) throws IOException {

        final CompilationPaths paths = CompilationPaths.under(tempDir);
        final Path sourceFile = writeTestSource(paths, FILTERED_BULK_SOURCE);

        STACK.compile(paths, sourceFile);

        final String repository = readGenerated(paths, REPOSITORY_SUFFIX);
        assertThat(repository).contains("RepositoryUpdateFiltered<UUID, TestCompanyEntity>");
        assertThat(repository).contains("RepositoryPatchFiltered<UUID, TestCompanyEntity>");
        assertThat(repository).contains(REPOSITORY_DELETE_FILTERED);
        assertThat(repository).contains("Class<TestCompanyEntity> entityClass()");
        assertThat(repository).contains("TestCompanyEntity rebuildWithIdentity(");
        assertThat(repository).contains("return template.toBuilder().id(row.getId()).build()");
        assertThat(repository).contains("TestCompanyEntity mergeKeepingMissing(");
        assertThat(repository).contains("row.toBuilder()");
        assertThat(repository).contains("PatchApplier<TestCompanyEntity> patchApplier()");
        assertThat(repository).contains("PatchApplierHolder.forEntity(TestCompanyEntity.class)");
    }

    @Test
    @DisplayName("@Bulk filtered-write ops wire OutputPortUpdate/Patch/DeleteFiltered + delegation methods")
    void shouldWireFilteredWriteOutputPort(@TempDir final Path tempDir) throws IOException {

        final CompilationPaths paths = CompilationPaths.under(tempDir);
        final Path sourceFile = writeTestSource(paths, FILTERED_BULK_SOURCE);

        STACK.compile(paths, sourceFile);

        final String outputPort = readGenerated(paths, OUTPUT_PORT_SUFFIX);
        assertThat(outputPort).contains("OutputPortUpdateFiltered<UUID, TestCompanyEntity>");
        assertThat(outputPort).contains("OutputPortPatchFiltered<UUID, TestCompanyEntity>");
        assertThat(outputPort).contains(OUTPUT_PORT_DELETE_FILTERED);

        final String persistenceAdapter = readGenerated(paths, PERSISTENCE_ADAPTER_SUFFIX);
        assertThat(persistenceAdapter).contains("public BulkResult<TestCompanyEntity> updateAllFiltered(");
        assertThat(persistenceAdapter).contains("public BulkResult<TestCompanyEntity> patchAllFiltered(");
        assertThat(persistenceAdapter).contains("public BulkResult<UUID> deleteAllFiltered(");
    }

    @Test
    @DisplayName("@Bulk filtered-write ops wire Service + InputAdapter + Controller filtered-write contracts")
    void shouldWireFilteredWriteServiceAdapterController(@TempDir final Path tempDir) throws IOException {

        final CompilationPaths paths = CompilationPaths.under(tempDir);
        final Path sourceFile = writeTestSource(paths, FILTERED_BULK_SOURCE);

        STACK.compile(paths, sourceFile);

        final String service = readGenerated(paths, SERVICE_SUFFIX);
        assertThat(service).contains("ServiceUpdateFiltered<UUID, TestCompanyEntity>");
        assertThat(service).contains("ServicePatchFiltered<UUID, TestCompanyEntity>");
        assertThat(service).contains("ServiceDeleteFiltered<UUID>");
        assertThat(service).contains("getOutputPortUpdateFiltered()");
        assertThat(service).contains("getOutputPortPatchFiltered()");
        assertThat(service).contains("getOutputPortDeleteFiltered()");

        final String inputAdapter = readGenerated(paths, INPUT_ADAPTER_SUFFIX);
        assertThat(inputAdapter).contains("InputAdapterUpdateFiltered<TestCompanyFilterRequest, UUID, UUID,"
            + " TestCompanyEntity, TestCompanyEntity, BulkResponseBody>");
        assertThat(inputAdapter).contains(
            "InputAdapterPatchFiltered<TestCompanyFilterRequest, UUID, UUID, TestCompanyEntity, BulkResponseBody>");
        assertThat(inputAdapter)
            .contains("InputAdapterDeleteFiltered<TestCompanyFilterRequest, UUID, UUID, BulkResponseBody>");
        assertThat(inputAdapter).contains("getInputPortUpdateFiltered()");
        assertThat(inputAdapter).contains("getInputPortPatchFiltered()");
        assertThat(inputAdapter).contains("getInputPortDeleteFiltered()");
        assertThat(inputAdapter).contains("updateFilteredInputAdapters(");
        assertThat(inputAdapter).contains("Adaptable<TestCompanyEntity, TestCompanyEntity, BulkResponseBody>");
        assertThat(inputAdapter).contains("patchFilteredInputAdapters(");
        assertThat(inputAdapter).contains("patchFilteredOutputAdapters(");
        assertThat(inputAdapter).contains("deleteFilteredInputAdapters(");
        assertThat(inputAdapter).contains("deleteFilteredOutputAdapters(");
        assertThat(inputAdapter).contains("return Adaptable.from(TestCompanyFilterRequest::toFilterRequest)");
        assertThat(inputAdapter).contains("updateFilteredOutputAdapters(");

        final String controller = readGenerated(paths, CONTROLLER_SUFFIX);
        assertThat(controller)
            .contains("MvcControllerUpdateFiltered<TestCompanyFilterRequest, UUID, UUID, TestCompanyEntity, "
                + "TestCompanyEntity>");
        assertThat(controller)
            .contains("MvcControllerPatchFiltered<TestCompanyFilterRequest, UUID, UUID, TestCompanyEntity>");
        assertThat(controller).contains("MvcControllerDeleteFiltered<TestCompanyFilterRequest, UUID, UUID>");
        assertThat(controller).contains("getInputAdapterUpdateFiltered(");
        assertThat(controller).contains("getInputAdapterPatchFiltered(");
        assertThat(controller).contains("getInputAdapterDeleteFiltered(");
        assertThat(controller).contains("PatchPayloadParser getPatchPayloadParser()");
        assertThat(controller).contains("Set<PatchStrategy> getAllowedStrategies()");
        assertThat(controller).contains(GET_RESPONSE_ENCODER);
    }

    @Test
    @DisplayName("@Bulk envelope-bulk ops wire the Repository*All / OutputPort*All / Service*All superinterfaces")
    void shouldWireEnvelopeBulkDataLayer(@TempDir final Path tempDir) throws IOException {

        final CompilationPaths paths = CompilationPaths.under(tempDir);
        final Path sourceFile = writeTestSource(paths, ENVELOPE_BULK_SOURCE);

        STACK.compile(paths, sourceFile);

        final String repository = readGenerated(paths, REPOSITORY_SUFFIX);
        assertThat(repository).contains(REPOSITORY_SAVE_ALL);
        assertThat(repository).contains("RepositoryUpdateAll<UUID, TestCompanyEntity>");
        assertThat(repository).contains("RepositoryPatchAll<UUID, TestCompanyEntity>");
        assertThat(repository).contains(REPOSITORY_DELETE_ALL_BY_ID);

        final String outputPort = readGenerated(paths, OUTPUT_PORT_SUFFIX);
        assertThat(outputPort).contains("OutputPortSaveAll<TestCompanyEntity>");
        assertThat(outputPort).contains("OutputPortUpdateAll<UUID, TestCompanyEntity>");
        assertThat(outputPort).contains("OutputPortPatchAll<UUID, TestCompanyEntity>");
        assertThat(outputPort).contains(OUTPUT_PORT_DELETE_ALL_BY_ID);

        final String persistenceAdapter = readGenerated(paths, PERSISTENCE_ADAPTER_SUFFIX);
        assertThat(persistenceAdapter).contains("saveAll(");
        assertThat(persistenceAdapter).contains(DELETE_ALL_BY_ID_CALL);

        final String service = readGenerated(paths, SERVICE_SUFFIX);
        assertThat(service).contains("ServiceSaveAll<UUID, TestCompanyEntity>");
        assertThat(service).contains("ServiceUpdateAll<UUID, TestCompanyEntity>");
        assertThat(service).contains("ServicePatchAll<UUID, TestCompanyEntity>");
        assertThat(service).contains("ServiceDeleteAllById<UUID, TestCompanyEntity>");
        assertThat(service).contains("getPatchApplier()");
        assertThat(service).contains("BulkStrategy defaultBulkStrategy()");
    }

    @Test
    @DisplayName("@Bulk envelope-bulk ops wire the InputAdapter*All / MvcController*All superinterfaces + DI deps")
    void shouldWireEnvelopeBulkHttpLayer(@TempDir final Path tempDir) throws IOException {

        final CompilationPaths paths = CompilationPaths.under(tempDir);
        final Path sourceFile = writeTestSource(paths, ENVELOPE_BULK_SOURCE);

        STACK.compile(paths, sourceFile);

        final String inputAdapter = readGenerated(paths, INPUT_ADAPTER_SUFFIX);
        assertThat(inputAdapter)
            .contains("InputAdapterSaveAll<UUID, UUID, TestCompanyEntity, TestCompanyEntity, BulkResponseBody>");
        assertThat(inputAdapter)
            .contains("InputAdapterUpdateAll<UUID, UUID, TestCompanyEntity, TestCompanyEntity, BulkResponseBody>");
        assertThat(inputAdapter).contains("InputAdapterPatchAll<UUID, UUID, TestCompanyEntity, BulkResponseBody>");
        assertThat(inputAdapter).contains("InputAdapterDeleteAllById<UUID, UUID, BulkResponseBody>");
        assertThat(inputAdapter).contains("getInputPortSaveAll()");
        assertThat(inputAdapter).contains("getInputPortPatchAll()");
        assertThat(inputAdapter).contains("getInputPortDeleteAllById()");
        assertThat(inputAdapter).contains("saveAllInputAdapters(");
        assertThat(inputAdapter).contains("saveAllOutputAdapters(");
        assertThat(inputAdapter).contains("updateAllOutputAdapters(");
        assertThat(inputAdapter).contains("patchAllOutputAdapters(");
        assertThat(inputAdapter).contains("deleteAllByIdOutputAdapters(");
        assertThat(inputAdapter)
            .contains("Adaptable<BulkRequest<TestCompanyEntity>, BulkRequest<TestCompanyEntity>, BulkResponseBody>");
        assertThat(inputAdapter).doesNotContain("BulkResponseEncoder");

        final String controller = readGenerated(paths, CONTROLLER_SUFFIX);
        assertThat(controller).contains("MvcControllerSaveAll<UUID, UUID, TestCompanyEntity, TestCompanyEntity>");
        assertThat(controller).contains("MvcControllerUpdateAll<UUID, UUID, TestCompanyEntity, TestCompanyEntity>");
        assertThat(controller).contains("MvcControllerPatchAll<UUID, UUID, TestCompanyEntity>");
        assertThat(controller).contains("MvcControllerDeleteAllById<UUID, UUID>");
        assertThat(controller).contains("getInputAdapterSaveAll(");
        assertThat(controller).contains("getInputAdapterPatchAll(");
        assertThat(controller).contains("getInputAdapterDeleteAllById(");
        assertThat(controller).contains("PatchContentTypeNegotiator getPatchContentTypeNegotiator()");
        assertThat(controller).contains("BodyDeserializer getBodyDeserializer()");
        assertThat(controller).contains("BulkRequestParser getBulkRequestParser()");
        assertThat(controller).contains("ConversionService getConversionService()");
        assertThat(controller).contains("Class<UUID> getIdAdaptedType()");
        assertThat(controller).contains("return UUID.class");
        assertThat(controller).contains(GET_BULK_PROPERTIES);
        assertThat(controller).contains(GET_PREFER_PARSER);
        assertThat(controller).contains(GET_SAFETY_VALIDATOR);
        assertThat(controller).contains(GET_RESPONSE_ENCODER);
        assertThat(controller).contains("return bulkProperties;");
    }

    @Test
    @DisplayName("@Bulk per-entity safety overrides emit a withEntityOverrides(...) call in getBulkProperties()")
    void shouldLayerPerEntityBulkOverridesInController(@TempDir final Path tempDir) throws IOException {

        final CompilationPaths paths = CompilationPaths.under(tempDir);
        final Path sourceFile = writeTestSource(paths, OVERRIDDEN_BULK_SOURCE);

        STACK.compile(paths, sourceFile);

        final String controller = readGenerated(paths, CONTROLLER_SUFFIX);
        assertThat(controller).contains(GET_BULK_PROPERTIES);
        assertThat(controller)
            .contains("return bulkProperties.withEntityOverrides(25, -1, BulkSafety.INHERIT, BulkSafety.INHERIT)");
        assertThat(controller).contains(GET_PREFER_PARSER);
        assertThat(controller).contains(GET_SAFETY_VALIDATOR);
    }

    @Test
    @DisplayName("@Bulk with DELETE_ALL_BY_ID + DELETE_FILTERED wires both delete superinterfaces compatibly")
    void shouldWireBodyDrivenAndFilteredDeleteSurfacesTogether(@TempDir final Path tempDir) throws IOException {

        final CompilationPaths paths = CompilationPaths.under(tempDir);
        final Path sourceFile = writeTestSource(paths, DUAL_DELETE_BULK_SOURCE);

        STACK.compile(paths, sourceFile);

        final String repository = readGenerated(paths, REPOSITORY_SUFFIX);
        assertThat(repository).contains(REPOSITORY_DELETE_ALL_BY_ID);
        assertThat(repository).contains(REPOSITORY_DELETE_FILTERED);
        assertThat(repository).contains(REPOSITORY_SAVE_ALL);

        final String outputPort = readGenerated(paths, OUTPUT_PORT_SUFFIX);
        assertThat(outputPort).contains(OUTPUT_PORT_DELETE_ALL_BY_ID);
        assertThat(outputPort).contains(OUTPUT_PORT_DELETE_FILTERED);
    }

    // A separate DTO topology moves the generated stack into the entity's persistence package.
    private static String readLayered(final CompilationPaths paths, final String suffix) throws IOException {

        return readExisting(paths, PACKAGE_PATH + "/persistence/" + TEST_CLASS + suffix + JAVA_EXT);
    }

    private static String readGenerated(final CompilationPaths paths, final String suffix) throws IOException {

        return readExisting(paths, PACKAGE_PATH + "/" + TEST_CLASS + suffix + JAVA_EXT);
    }

    private static String readExisting(final CompilationPaths paths, final String relativePath) throws IOException {

        assertThat(paths.generated(relativePath)).exists();
        return paths.readGenerated(relativePath);
    }

    private static Path writeTestSource(final CompilationPaths paths, final String source) throws IOException {

        return paths.writeSource(PACKAGE_PATH + "/" + TEST_CLASS + JAVA_EXT, source);
    }

    // -proc:only never resolves the runtime modules the generated sources import, so javac always reports
    // missing packages and symbols; only an error raised on the fixture itself comes from the processor.
    private static List<String> processorErrors(final CompilationResult result) {

        return result.diagnostics()
            .stream()
            .filter(diagnostic -> diagnostic.getKind() == Diagnostic.Kind.ERROR)
            .filter(diagnostic -> diagnostic.getSource() != null
                && diagnostic.getSource().getName().endsWith(TEST_CLASS + JAVA_EXT))
            .map(diagnostic -> diagnostic.getMessage(Locale.ROOT))
            .filter(message -> !message.contains("does not exist") && !message.contains("cannot find symbol"))
            .toList();
    }
}
