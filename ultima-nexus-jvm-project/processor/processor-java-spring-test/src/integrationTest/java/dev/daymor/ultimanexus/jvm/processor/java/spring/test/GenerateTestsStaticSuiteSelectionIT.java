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

package dev.daymor.ultimanexus.jvm.processor.java.spring.test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import dev.daymor.ultimanexus.jvm.processor.common.testing.CompilationPaths;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Integration tests proving the functional-test generator selects its suites from the
 * facts it holds about the entity, instead of emitting a test that can only skip at run time.
 *
 * <p>
 * An entity with no enum field is not given the enum PATCH suites, one that is not
 * auditable or versioned is given no validator suite, one that is not idempotent no
 * {@code Idempotency-Key} suite, one without read roles no role-gated read suite, and one whose filter
 * field withholds an operator no suite for it. The entity that does carry the fact is given the suite, so the
 * selection is proven in both directions.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class GenerateTestsStaticSuiteSelectionIT {

    /** The PATCH suites that exist only for a patchable enum field. */
    private static final String[] ENUM_SUITES = {
        "FTPatchEnumJsonPatchTest", "FTPatchEnumMergePatchTest", "FTPatchEnumPreconditionTest"
    };

    /** The suites that exist only for a validator the controller stamps. */
    private static final String[] VALIDATOR_SUITES = {
        "FTConditionalEtagTest", "FTConditionalEtagMutationTest", "FTConditionalLastModifiedTest"
    };

    /** The idempotency-key collision suite. */
    private static final String IDEMPOTENCY_SUITE = "FTPatchIdempotencyKeyTest";

    /** The record components of an entity with a single string. */
    private static final String NAME_ONLY = "String name";

    /** The secured access suite. */
    private static final String SECURED_SUITE = "FTSecuredAccessTest";

    /** The cross-site write suite, generated for every secured entity that saves. */
    private static final String BEARER_SUITE = "FTBearerWriteTest";

    /** The embeddable deep-merge suite. */
    private static final String EMBEDDABLE_SUITE = "FTPatchEmbeddableMergePatchTest";

    /** The role-gated read suite. */
    private static final String READ_ROLE_SUITE = "FTSecuredReadRoleTest";

    /** The queryable annotation that makes the collection filterable. */
    private static final String FILTERABLE = "@Queryable(filterable = true)\n";

    /** The record components of an entity whose name field is curated to two operators. */
    private static final String CURATED_NAME = "@Filter(operators = { Operator.EQ, Operator.STARTS_WITH }) String name";

    /** The inequality operator suite. */
    private static final String NEQ_SUITE = "FTFilterableNeqTest";

    /** The prefix operator suite. */
    private static final String STARTS_WITH_SUITE = "FTFilterableStartsWithTest";

    /** The membership operator suite. */
    private static final String IN_SUITE = "FTFilterableInTest";

    /** The case-insensitive contains operator suite. */
    private static final String CASE_INSENSITIVE_SUITE = "FTFilterableCaseInsensitiveContainsTest";

    /** The negating contains operator suite. */
    private static final String NOT_CONTAINS_SUITE = "FTFilterableNotContainsTest";

    /** The operator suites of the filterable matrix. */
    private static final String[] OPERATOR_SUITES = {
        NEQ_SUITE, STARTS_WITH_SUITE, IN_SUITE, CASE_INSENSITIVE_SUITE, NOT_CONTAINS_SUITE
    };

    /** The standalone count suite. */
    private static final String COUNT_SUITE = "FTFilterableCountTest";

    /** The partial-failure suites of the body-driven bulk writes. */
    private static final String PARTIAL_FAILURE_SUITE = "FTBulkSavePartialFailureTest";

    /** The suites asserting the answer to a filtered write without a filter. */
    private static final String UNFILTERED_UPDATE_SUITE = "FTFilteredUpdateUnfilteredTest";

    /** The suite asserting the Cache-Control header of a cached entity. */
    private static final String CACHE_CONTROL_SUITE = "FTCacheControlHeaderTest";

    /** The suite asserting no Cache-Control max-age on an entity that opts into none. */
    private static final String UNCACHED_SUITE = "FTUncachedResourceTest";

    /** The suite asserting {@code Cache-Control: no-store}. */
    private static final String NO_STORE_SUITE = "FTCacheNoStoreTest";

    /** The suites for a store-backed entity's missing-id answers. */
    private static final String[] NOT_FOUND_SUITES = {
        "FTUpdateByIdNotFoundTest", "FTDeleteByIdNotFoundTest"
    };

    /** The whole-embeddable JSON Patch suite. */
    private static final String EMBEDDABLE_OPS_JSON_SUITE = "FTPatchEmbeddableOpsJsonPatchTest";

    /** The whole-embeddable Merge Patch suite. */
    private static final String EMBEDDABLE_OPS_MERGE_SUITE = "FTPatchEmbeddableOpsMergePatchTest";

    /** The whole-embeddable suites, one per served strategy. */
    private static final String[] EMBEDDABLE_OPS_SUITES = {
        EMBEDDABLE_OPS_JSON_SUITE, EMBEDDABLE_OPS_MERGE_SUITE
    };

    /** The move/copy suite, which needs JSON Patch. */
    private static final String MOVE_COPY_SUITE = "FTPatchMoveCopyOpsTest";

    /** The hook naming the embeddable the whole-embeddable suites patch. */
    private static final String EMBEDDABLE_HOOK = "getEmbeddableOpsField";

    /** The hook supplying the bulk-save partial-failure suite's mixed body. */
    private static final String MIXED_BODY_HOOK = "getMixedBulkSaveBody";

    /** The hook supplying the partial-failure suites' expected failure count. */
    private static final String MIXED_FAILURE_HOOK = "getExpectedMixedFailureCount";

    /** The record components of an entity with an embeddable. */
    private static final String NAME_AND_ADDRESS = "String name, Address address";

    /** The sub-directory of the entity without the fact. */
    private static final String PLAIN = "plain";

    /** The embeddable the probe entity holds, a top-level type: one nested in an entity is an entity itself. */
    private static final String ADDRESS_SOURCE = "package test.model;\n\npublic record Address(String city) {}\n";

    /** The relative path of the embeddable's source. */
    private static final String ADDRESS_PATH = "test/model/Address.java";

    /** The stack attribute restricting the operations to a read of the collection, so no count is served. */
    private static final String READ_ONLY_STACK = "operations = CrudOperation.FIND_ALL";

    /** The scalar PATCH suites every patchable entity gets. */
    private static final String[] SCALAR_SUITES = {
        "FTPatchScalarJsonPatchTest", "FTPatchScalarMergePatchTest", "FTPatchJsonPatchByIdTest",
        "FTPatchMergePatchByIdTest", "FTPatchTestPreconditionTest"
    };

    @Test
    @DisplayName("Should generate none of the fact-dependent suites for an entity that carries none of the facts")
    void shouldGenerateNoFactDependentSuiteWhenEntityCarriesNoFact(@TempDir final Path tempDir) throws IOException {

        final String ft = generate(tempDir, new Shape("", "", "", NAME_ONLY));

        assertThat(ft).contains(SCALAR_SUITES)
            .doesNotContain(ENUM_SUITES)
            .doesNotContain(VALIDATOR_SUITES)
            .doesNotContain(IDEMPOTENCY_SUITE, EMBEDDABLE_SUITE, READ_ROLE_SUITE, "isEnumPatchSupported",
                "isIdempotencyEnforced", "isLastModifiedValidatorEnabled")
            .doesNotContain(BEARER_SUITE, SECURED_SUITE)
            .doesNotContain(EMBEDDABLE_OPS_SUITES)
            .doesNotContain(OPERATOR_SUITES)
            .doesNotContain(PARTIAL_FAILURE_SUITE, NO_STORE_SUITE, CACHE_CONTROL_SUITE);
    }

    @Test
    @DisplayName("Should give an unsecured entity neither the secured-access nor the cross-site write suite")
    void shouldGenerateNoSecuredSuiteWhenEntityIsNotSecured(@TempDir final Path tempDir) throws IOException {

        final String unsecured = generate(tempDir.resolve("unsecured"), new Shape("", "", "", NAME_ONLY));
        final String secured = generate(tempDir.resolve("secured"), new Shape("", "@Secured\n", "", NAME_ONLY));

        assertThat(unsecured).doesNotContain(SECURED_SUITE, BEARER_SUITE);
        assertThat(secured).contains(SECURED_SUITE, BEARER_SUITE);
    }

    @Test
    @DisplayName("Should generate the whole-embeddable and move/copy suites for an entity with an embeddable")
    void shouldGenerateEmbeddableSuitesWhenEntityHasEmbeddable(@TempDir final Path tempDir) throws IOException {

        final String embedded
            = generateWithAddress(tempDir.resolve("embedded"), new Shape("", "", "", NAME_AND_ADDRESS));
        final String plain = generate(tempDir.resolve(PLAIN), new Shape("", "", "", NAME_ONLY));

        assertThat(embedded).contains(EMBEDDABLE_SUITE)
            .contains(EMBEDDABLE_OPS_SUITES)
            .contains(MOVE_COPY_SUITE, EMBEDDABLE_HOOK, "getMoveCopyEmbeddedPointer");
        assertThat(plain).doesNotContain(EMBEDDABLE_SUITE)
            .doesNotContain(EMBEDDABLE_OPS_SUITES)
            .doesNotContain(MOVE_COPY_SUITE, EMBEDDABLE_HOOK);
    }

    @Test
    @DisplayName("Should generate the embeddable suites of the served PATCH strategies only")
    void shouldGenerateEmbeddableSuitesOfServedStrategiesOnly(@TempDir final Path tempDir) throws IOException {

        final String mergeOnly
            = generateWithAddress(tempDir, new Shape("", "@Patch(PatchStrategy.MERGE_PATCH)\n", "", NAME_AND_ADDRESS));

        assertThat(mergeOnly).contains(EMBEDDABLE_OPS_MERGE_SUITE, EMBEDDABLE_SUITE)
            .doesNotContain(EMBEDDABLE_OPS_JSON_SUITE, MOVE_COPY_SUITE);
    }

    @Test
    @DisplayName("Should generate an operator suite per operator the filter field exposes, and the count on demand")
    void shouldGenerateOperatorSuitesOnlyForExposedOperators(@TempDir final Path tempDir) throws IOException {

        final String everyOperator = generate(tempDir.resolve("all"), new Shape("", FILTERABLE, "", NAME_ONLY));
        final String readOnly
            = generate(tempDir.resolve("readonly"), new Shape(READ_ONLY_STACK, FILTERABLE, "", NAME_ONLY));
        final String curated = generate(tempDir.resolve("curated"), new Shape("", FILTERABLE, "", CURATED_NAME));

        assertThat(everyOperator).contains(OPERATOR_SUITES).contains(COUNT_SUITE);
        assertThat(readOnly).contains(OPERATOR_SUITES).doesNotContain(COUNT_SUITE);
        assertThat(curated).contains(STARTS_WITH_SUITE, COUNT_SUITE)
            .doesNotContain(NEQ_SUITE, IN_SUITE, CASE_INSENSITIVE_SUITE, NOT_CONTAINS_SUITE);
    }

    @Test
    @DisplayName("Should generate the cache suite that matches what the entity's HTTP policy emits")
    void shouldGenerateTheCacheSuiteMatchingTheEmittedHeader(@TempDir final Path tempDir) throws IOException {

        final String cached = generate(tempDir.resolve("cached"), new Shape("", "@Cached\n", "", NAME_ONLY));
        final String noStore = generate(tempDir.resolve("nostore"),
            new Shape("", "@Cached(httpCacheControl = HttpCachePolicy.NO_STORE)\n", "", NAME_ONLY));
        final String uncached = generate(tempDir.resolve("uncached"), new Shape("", "", "", NAME_ONLY));

        assertThat(cached).contains(CACHE_CONTROL_SUITE, "expectedCacheControlValue")
            .doesNotContain(UNCACHED_SUITE, NO_STORE_SUITE);
        assertThat(noStore).contains(NO_STORE_SUITE).doesNotContain(CACHE_CONTROL_SUITE, UNCACHED_SUITE);
        assertThat(uncached).contains(UNCACHED_SUITE).doesNotContain(CACHE_CONTROL_SUITE, NO_STORE_SUITE);
    }

    @Test
    @DisplayName("Should generate the partial-failure suite only where the over-width value reaches the database")
    void shouldGeneratePartialFailureSuiteOnlyWhenTheValueReachesTheDatabase(@TempDir final Path tempDir)
        throws IOException {

        final String bulk = "@Bulk(operations = BulkOperation.SAVE_ALL)\n";
        final String plain = generate(tempDir.resolve(PLAIN), new Shape("", bulk, "", NAME_ONLY));
        final String guarded
            = generate(tempDir.resolve("guarded"), new Shape("", bulk, "public Widget {\n}\n", NAME_ONLY));

        assertThat(plain).contains(PARTIAL_FAILURE_SUITE, MIXED_BODY_HOOK, MIXED_FAILURE_HOOK);
        assertThat(guarded).doesNotContain(PARTIAL_FAILURE_SUITE, MIXED_BODY_HOOK, MIXED_FAILURE_HOOK);
    }

    @Test
    @DisplayName("Should tell the unfiltered-write suite what the entity's filter-required policy demands")
    void shouldTellTheUnfilteredWriteSuiteWhatThePolicyDemands(@TempDir final Path tempDir) throws IOException {

        final String enforced = generate(tempDir.resolve("enforced"), filteredUpdate("BulkSafety.ENFORCE"));
        final String warned = generate(tempDir.resolve("warned"), filteredUpdate("BulkSafety.WARN"));
        final String inherited = generate(tempDir.resolve("inherited"), filteredUpdate("BulkSafety.INHERIT"));

        assertThat(enforced).contains(UNFILTERED_UPDATE_SUITE, "UnfilteredWriteOutcome.REFUSED");
        assertThat(warned).contains(UNFILTERED_UPDATE_SUITE, "UnfilteredWriteOutcome.PERMITTED");
        assertThat(inherited).contains(UNFILTERED_UPDATE_SUITE, "UnfilteredWriteOutcome.EITHER");
        assertThat(enforced).doesNotContain("isFilterRequiredEnforced");
    }

    @Test
    @DisplayName("Should give a store-backed entity the missing-id suites")
    void shouldGenerateNotFoundSuitesForStoreBackedEntity(@TempDir final Path tempDir) throws IOException {

        final String ft = generate(tempDir, new Shape("", "", "", NAME_ONLY));

        assertThat(ft).contains(NOT_FOUND_SUITES).doesNotContain("persistsEntities");
    }

    @Test
    @DisplayName("Should generate the enum suites for an entity with a patchable enum field")
    void shouldGenerateEnumSuitesWhenEntityHasEnumField(@TempDir final Path tempDir) throws IOException {

        final String ft
            = generate(tempDir, new Shape("", "", "public enum Mode { FIRST, SECOND }\n", "String name, Mode mode"));

        assertThat(ft).contains(ENUM_SUITES).contains("getEnumPointer", "getPreconditionEnumPointer");
    }

    @Test
    @DisplayName("Should generate the validator and idempotency suites for a versioned, auditable, idempotent entity")
    void shouldGenerateValidatorSuitesWhenEntityIsVersionedAndAuditable(@TempDir final Path tempDir)
        throws IOException {

        final String ft = generate(tempDir, new Shape("entity = @EntityConfig(versioned = true, auditable = true)",
            "@ApiMeta(idempotent = true)\n", "", NAME_ONLY));

        assertThat(ft).contains(VALIDATOR_SUITES).contains(IDEMPOTENCY_SUITE);
    }

    @Test
    @DisplayName("Should generate the role-gated read suite only for an entity declaring read roles")
    void shouldGenerateReadRoleSuiteOnlyWhenEntityDeclaresReadRoles(@TempDir final Path tempDir) throws IOException {

        final String gated = generate(tempDir.resolve("gated"),
            new Shape("", "@Secured(readRoles = \"USER\", writeRoles = \"ADMIN\")\n", "", NAME_ONLY));
        final String writeOnly = generate(tempDir.resolve("writeonly"),
            new Shape("", "@Secured(writeRoles = \"ADMIN\")\n", "", NAME_ONLY));

        assertThat(gated).contains(SECURED_SUITE, READ_ROLE_SUITE, BEARER_SUITE);
        assertThat(writeOnly).contains(SECURED_SUITE, BEARER_SUITE).doesNotContain(READ_ROLE_SUITE);
    }

    private static String generateWithAddress(final Path tempDir, final Shape shape) throws IOException {

        final CompilationPaths paths = CompilationPaths.under(tempDir);

        GenerateTestsProcessorBundleIT.GENERATE_TESTS.compile(paths,
            GenerateTestsProcessorBundleIT.writeEntity(paths, source(shape)),
            paths.writeSource(ADDRESS_PATH, ADDRESS_SOURCE));
        return Files
            .readString(GenerateTestsProcessorBundleIT.generated(paths, GenerateTestsProcessorBundleIT.FT_SUFFIX));
    }

    private static String generate(final Path tempDir, final Shape shape) throws IOException {

        final CompilationPaths paths = CompilationPaths.under(tempDir);

        GenerateTestsProcessorBundleIT.GENERATE_TESTS.compile(paths,
            GenerateTestsProcessorBundleIT.writeEntity(paths, source(shape)));
        return Files
            .readString(GenerateTestsProcessorBundleIT.generated(paths, GenerateTestsProcessorBundleIT.FT_SUFFIX));
    }

    private static Shape filteredUpdate(final String policy) {

        return new Shape("",
            FILTERABLE + "@Bulk(operations = BulkOperation.UPDATE_FILTERED, filterRequiredPolicy = " + policy + ")\n",
            "", NAME_ONLY);
    }

    private static String source(final Shape shape) {

        return "package test.model;\n"
            + "\n"
            + "import java.util.UUID;\n"
            + "import org.jspecify.annotations.Nullable;\n"
            + "import dev.daymor.ultimanexus.jvm.annotation.ApiMeta;\n"
            + "import dev.daymor.ultimanexus.jvm.annotation.Bulk;\n"
            + "import dev.daymor.ultimanexus.jvm.annotation.BulkOperation;\n"
            + "import dev.daymor.ultimanexus.jvm.annotation.BulkSafety;\n"
            + "import dev.daymor.ultimanexus.jvm.annotation.Cached;\n"
            + "import dev.daymor.ultimanexus.jvm.annotation.CrudOperation;\n"
            + "import dev.daymor.ultimanexus.jvm.annotation.Filter;\n"
            + "import dev.daymor.ultimanexus.jvm.annotation.HttpCachePolicy;\n"
            + "import dev.daymor.ultimanexus.jvm.annotation.Operator;\n"
            + "import dev.daymor.ultimanexus.jvm.annotation.Patch;\n"
            + "import dev.daymor.ultimanexus.jvm.annotation.PatchStrategy;\n"
            + "import dev.daymor.ultimanexus.jvm.annotation.Queryable;\n"
            + "import dev.daymor.ultimanexus.jvm.annotation.EntityConfig;\n"
            + "import dev.daymor.ultimanexus.jvm.annotation.GenerateDto;\n"
            + "import dev.daymor.ultimanexus.jvm.annotation.GenerateDtoMode;\n"
            + "import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;\n"
            + "import dev.daymor.ultimanexus.jvm.annotation.GenerateTests;\n"
            + "import dev.daymor.ultimanexus.jvm.annotation.Secured;\n"
            + "\n"
            + "@GenerateDto(mode = GenerateDtoMode.NONE)\n"
            + "@GenerateStack("
            + shape.stackAttributes()
            + ")\n"
            + shape.annotations()
            + "@GenerateTests\n"
            + "public record Widget(@Nullable UUID id, "
            + shape.components()
            + ") {"
            + shape.members()
            + "}\n";
    }

    /**
     * The source of the probe entity.
     *
     * @param stackAttributes the attributes of {@code @GenerateStack}
     * @param annotations     further annotations on the entity
     * @param members         members of the record body
     * @param components      the record components after the id
     */
    private record Shape(String stackAttributes, String annotations, String members, String components) {}
}
