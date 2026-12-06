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

package dev.daymor.ultimanexus.jvm.processor.java.spring;

import java.util.List;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.JavaFile;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.annotation.HttpCachePolicy;
import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.CustomDependency;
import dev.daymor.ultimanexus.jvm.processor.common.DtoConfig;
import dev.daymor.ultimanexus.jvm.processor.common.DtoContext;
import dev.daymor.ultimanexus.jvm.processor.common.DtoNamingConfig;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.SourceKind;
import dev.daymor.ultimanexus.jvm.processor.common.caching.CacheOperationsConfig;
import dev.daymor.ultimanexus.jvm.processor.common.caching.CachedBehaviour;
import dev.daymor.ultimanexus.jvm.processor.common.caching.CachedConfig;
import dev.daymor.ultimanexus.jvm.processor.common.event.EventsConfig;
import dev.daymor.ultimanexus.jvm.processor.common.logging.LoggedConfig;
import dev.daymor.ultimanexus.jvm.processor.common.observability.ObservedConfig;
import dev.daymor.ultimanexus.jvm.processor.common.security.SecurityConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link InputAdapterClassGenerator} verifying the
 * generated {@code @Component} input adapter class structure.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class InputAdapterClassGeneratorTest {

    /** Expected class declaration. */
    private static final String CLASS_DECL = "public class " + GeneratorTestHelper.ENTITY_NAME + "InputAdapter";

    /** Expected input adapter save fragment. */
    private static final String ADAPTER_SAVE = "InputAdapterSave<";

    /** Expected identity adapter fragment. */
    private static final String ADAPTABLE_IDENTITY = "Adaptable.identity()";

    /** Expected bi-adaptable identity fragment. */
    private static final String BI_ADAPTABLE_IDENTITY = "BiAdaptable.from(Function.identity()";

    /** Expected ok response adapter fragment. */
    private static final String RESPONSE_OK = "ResponseEntityAdapter.ok()";

    /** Multi-strategy PATCH accessor — apply-patch input port. */
    private static final String GET_INPUT_PORT_APPLY_PATCH = "getInputPortApplyPatchById(";

    /** Multi-strategy PATCH accessor — per-entity patch applier. */
    private static final String GET_PATCH_APPLIER = "getPatchApplier(";

    /** CRUD operation: SAVE. */
    private static final String OP_SAVE = "SAVE";

    /** CRUD operation: UPDATE_BY_ID. */
    private static final String OP_UPDATE_BY_ID = "UPDATE_BY_ID";

    /**
     * Shared CRUD-op fixture exposing only {@code findById}. Hoisted to outer scope to satisfy MultipleStringLiterals.
     */
    private static final CrudOperationSet FIND_BY_ID_ONLY = CrudOperationSet.of("FIND_BY_ID");

    private static String generate(final EntityMetadata meta) {

        final JavaFile file = new InputAdapterClassGenerator(meta, GeneratorTestHelper.PROCESSOR_NAME).generate();
        return file.toString();
    }

    @Nested
    class AllOperationsTests {

        @Test
        void shouldGenerateInputAdapterWithAllInterfaces() {

            // Arrange
            final EntityMetadata meta = GeneratorTestHelper.metadata(CrudOperationSet.all());

            // Act
            final String code = generate(meta);

            // Assert
            assertThat(code).contains(CLASS_DECL);
            assertThat(code).contains("@Component");
            assertThat(code).contains("@Generated");
            assertThat(code).contains(ADAPTER_SAVE);
            assertThat(code).contains("InputAdapterFindById<");
            assertThat(code).contains("InputAdapterExistsById<");
            assertThat(code).contains("InputAdapterUpdateById<");
            assertThat(code).contains("InputAdapterPatchById<");
            assertThat(code).contains("InputAdapterDeleteById<");
        }

        @Test
        void shouldGenerateConstructorWithService() {

            // Arrange
            final EntityMetadata meta = GeneratorTestHelper.metadata(CrudOperationSet.all());

            // Act
            final String code = generate(meta);

            // Assert
            assertThat(code).contains("CompanyService companyService");
            assertThat(code).contains("this.companyService = companyService");
        }

        @Test
        void shouldGenerateInputPortGetters() {

            // Arrange
            final EntityMetadata meta = GeneratorTestHelper.metadata(CrudOperationSet.all());

            // Act
            final String code = generate(meta);

            // Assert
            assertThat(code).contains("getInputPortSave(");
            assertThat(code).contains("getInputPortFindById(");
            assertThat(code).contains("getInputPortExistsById(");
            assertThat(code).contains("getInputPortUpdateById(");
            assertThat(code).contains(GET_INPUT_PORT_APPLY_PATCH);
            assertThat(code).contains(GET_PATCH_APPLIER);
            assertThat(code).contains("getInputPortDeleteById(");
        }
    }

    @Nested
    class DomainInvariantGuardTests {

        /** The try-block opener emitted by the guard lambda. */
        private static final String TRY_OPEN = "try {";

        /** The mapper invocation wrapped by the guard. */
        private static final String GUARDED_MAPPER_CALL = "return dtoMapper.toDomain(dto);";

        /** The catch-block opener emitted by the guard lambda. */
        private static final String CATCH_OPEN = "} catch (final IllegalArgumentException ex) {";

        /** The exception rethrow emitted by the guard lambda. */
        private static final String GUARDED_RETHROW = "throw new DomainInvariantException(ex.getMessage(), ex);";

        @Test
        void shouldWrapSaveMapperInvocationWithDomainInvariantGuardInSingleMode() {

            final EntityMetadata meta = GeneratorTestHelper.singleMetadata(CrudOperationSet.of(OP_SAVE));

            final String code = generate(meta);

            assertThat(code).contains("Adaptable.from(dto -> {")
                .contains(TRY_OPEN)
                .contains(GUARDED_MAPPER_CALL)
                .contains(CATCH_OPEN)
                .contains(GUARDED_RETHROW);
        }

        @Test
        void shouldWrapUpdateByIdMapperInvocationWithDomainInvariantGuardAndInjectPathIdInSplitMode() {

            final EntityMetadata meta
                = GeneratorTestHelper.splitMetadata(CrudOperationSet.of(OP_UPDATE_BY_ID), List.of(), SourceKind.RECORD);

            final String code = generate(meta);

            assertThat(code).contains("(id, dto) -> {")
                .contains(TRY_OPEN)
                .contains("BiAdaptableResult.continueWith(id, dtoMapper.toDomain(dto).toBuilder().id(id).build())")
                .contains(CATCH_OPEN)
                .contains(GUARDED_RETHROW);
        }

        @Test
        void shouldNotEmitGuardInSameModeBecauseNoMapperIsInvoked() {

            final EntityMetadata meta = GeneratorTestHelper.metadata(CrudOperationSet.of(OP_SAVE));

            final String code = generate(meta);

            assertThat(code).doesNotContain("DomainInvariantException");
            assertThat(code).doesNotContain("dtoMapper.toDomain");
        }
    }

    @Nested
    class SaveAdapterTests {

        @Test
        void shouldGenerateIdentityAdapterForSave() {

            // Arrange
            final EntityMetadata meta = GeneratorTestHelper.metadata(CrudOperationSet.of(OP_SAVE),
                List.of(GeneratorTestHelper.NAME_PROPERTY), SourceKind.RECORD);

            // Act
            final String code = generate(meta);

            // Assert - identity mapping (no record-to-entity conversion)
            assertThat(code).contains(ADAPTABLE_IDENTITY);
        }

        @Test
        void shouldGenerateCreatedResponseForSave() {

            // Arrange
            final EntityMetadata meta = GeneratorTestHelper.metadata(CrudOperationSet.of(OP_SAVE));

            // Act
            final String code = generate(meta);

            // Assert
            assertThat(code).contains("ResponseEntityAdapter.created(");
            assertThat(code).contains("MvcUriComponentsBuilder.fromController(CompanyController.class)");
        }
    }

    @Nested
    class FindByIdAdapterTests {

        @Test
        void shouldGenerateIdentityInputAdapterForFindById() {

            // Arrange
            final EntityMetadata meta = GeneratorTestHelper.metadata(FIND_BY_ID_ONLY);

            // Act
            final String code = generate(meta);

            // Assert
            assertThat(code).contains(ADAPTABLE_IDENTITY);
            assertThat(code).contains(RESPONSE_OK);
        }
    }

    /**
     * Tests for the HTTP {@code Cache-Control} header emission on
     * read endpoints when the entity carries {@code @Cached}.
     */
    @Nested
    class CacheControlTests {

        /** Default {@code max-age} the codegen bakes in when the annotation leaves {@code ttl()} blank. */
        private static final String DEFAULT_MAX_AGE = "600L";

        /** Fully-qualified {@code okWithCacheControl(} fragment used in positive assertions. */
        private static final String OK_WITH_CC_FQN = "CacheControlSupport.okWithCacheControl(";

        /** Trailing fragment marking a {@code public} scope literal. */
        private static final String PUBLIC_SCOPE_SUFFIX = "CacheScope.PUBLIC)";

        /** Trailing fragment marking a {@code private} scope literal. */
        private static final String PRIVATE_SCOPE_SUFFIX = "CacheScope.PRIVATE)";

        private static EntityMetadata cached(final CachedConfig config, final SecurityConfig security) {

            final DtoContext context = new DtoContext(DtoConfig.DEFAULT, DtoNamingConfig.DEFAULT, security,
                ObservedConfig.disabled(), LoggedConfig.disabled(), config, EventsConfig.disabled());
            return GeneratorTestHelper.metadataWithOpsAndDtoContext(FIND_BY_ID_ONLY, context);
        }

        private static CachedConfig cachedWithPolicy(final HttpCachePolicy policy) {

            final CachedBehaviour behaviour = new CachedBehaviour(true, true, policy);
            return new CachedConfig(true, "", "", true, true, CacheOperationsConfig.all(), behaviour);
        }

        @Test
        void shouldEmitPublicCacheControlByDefaultWhenUnsecured() {

            final String code = generate(cached(cachedWithPolicy(HttpCachePolicy.AUTO), SecurityConfig.disabled()));

            assertThat(code).contains(OK_WITH_CC_FQN).contains(DEFAULT_MAX_AGE).contains(PUBLIC_SCOPE_SUFFIX);
        }

        @Test
        void shouldEmitPrivateCacheControlWhenAutoPolicyAndSecured() {

            final String code = generate(cached(cachedWithPolicy(HttpCachePolicy.AUTO), SecurityConfig.bare()));

            assertThat(code).contains(OK_WITH_CC_FQN).contains(DEFAULT_MAX_AGE).contains(PRIVATE_SCOPE_SUFFIX);
        }

        @Test
        void shouldEmitPrivateCacheControlWhenAutoPolicyAndRowsBelongToOneCaller() {

            final DtoContext context = new DtoContext(DtoConfig.DEFAULT, DtoNamingConfig.DEFAULT,
                SecurityConfig.disabled(), ObservedConfig.disabled(), LoggedConfig.disabled(),
                cachedWithPolicy(HttpCachePolicy.AUTO), EventsConfig.disabled());

            final String code
                = generate(GeneratorTestHelper.ownedMetadataWithOpsAndDtoContext(FIND_BY_ID_ONLY, context));

            assertThat(code).contains(OK_WITH_CC_FQN)
                .contains(PRIVATE_SCOPE_SUFFIX)
                .doesNotContain(PUBLIC_SCOPE_SUFFIX);
        }

        @Test
        void shouldEmitExplicitPublicCacheControl() {

            final String code = generate(cached(cachedWithPolicy(HttpCachePolicy.PUBLIC), SecurityConfig.bare()));

            assertThat(code).contains(OK_WITH_CC_FQN).contains(PUBLIC_SCOPE_SUFFIX);
        }

        @Test
        void shouldEmitExplicitPrivateCacheControl() {

            final String code = generate(cached(cachedWithPolicy(HttpCachePolicy.PRIVATE), SecurityConfig.disabled()));

            assertThat(code).contains(OK_WITH_CC_FQN).contains(PRIVATE_SCOPE_SUFFIX);
        }

        @Test
        void shouldEmitNoStoreOnReadWhenPolicyIsNoStore() {

            final String code = generate(cached(cachedWithPolicy(HttpCachePolicy.NO_STORE), SecurityConfig.disabled()));

            assertThat(code).contains("CacheControlSupport.okReadNoStore(").doesNotContain(OK_WITH_CC_FQN);
        }

        @Test
        void shouldFallThroughToPlainOkWhenCachedAbsent() {

            final String code = generate(GeneratorTestHelper.metadata(FIND_BY_ID_ONLY));

            assertThat(code).contains(RESPONSE_OK).doesNotContain(OK_WITH_CC_FQN).doesNotContain("okReadNoStore(");
        }

        @Test
        void shouldHonourCustomTtlInMaxAge() {

            final CachedBehaviour behaviour = new CachedBehaviour(true, true, HttpCachePolicy.PUBLIC);
            final CachedConfig config
                = new CachedConfig(true, "30m", "", true, true, CacheOperationsConfig.all(), behaviour);

            final String code = generate(cached(config, SecurityConfig.disabled()));

            assertThat(code).contains(OK_WITH_CC_FQN).contains("1800L");
        }
    }

    @Nested
    class ExistsByIdAdapterTests {

        @Test
        void shouldGenerateExistsByIdOutputAdapter() {

            // Arrange
            final EntityMetadata meta = GeneratorTestHelper.metadata(CrudOperationSet.of("EXISTS_BY_ID"));

            // Act
            final String code = generate(meta);

            // Assert
            assertThat(code).contains("Boolean.TRUE.equals(exists)");
            assertThat(code).contains("ResponseEntity.ok().build()");
            assertThat(code).contains("ResponseEntity.notFound().build()");
        }
    }

    @Nested
    class DeleteByIdAdapterTests {

        @Test
        void shouldGenerateNoContentResponseForDelete() {

            // Arrange
            final EntityMetadata meta = GeneratorTestHelper.metadata(CrudOperationSet.of("DELETE_BY_ID"));

            // Act
            final String code = generate(meta);

            // Assert
            assertThat(code).contains("ResponseEntityAdapter.noContentNoStore()");
        }
    }

    @Nested
    class UpdateAdapterTests {

        @Test
        void shouldGenerateBiAdaptableIdentityForUpdate() {

            // Arrange
            final EntityMetadata meta = GeneratorTestHelper.metadata(CrudOperationSet.of(OP_UPDATE_BY_ID),
                List.of(GeneratorTestHelper.NAME_PROPERTY), SourceKind.RECORD);

            // Act
            final String code = generate(meta);

            // Assert — both functions are identity
            assertThat(code).contains(BI_ADAPTABLE_IDENTITY);
            assertThat(code).contains("Function.identity()");
        }

        @Test
        void shouldGenerateMultiStrategyPatchAccessors() {

            final EntityMetadata meta = GeneratorTestHelper.metadata(CrudOperationSet.of("PATCH_BY_ID"),
                List.of(GeneratorTestHelper.NAME_PROPERTY), SourceKind.RECORD);

            final String code = generate(meta);

            assertThat(code).contains(GET_INPUT_PORT_APPLY_PATCH);
            assertThat(code).contains(GET_PATCH_APPLIER);
            assertThat(code).contains("patchByIdInputAdapters(");
            assertThat(code).contains("patchByIdOutputAdapters(");
            assertThat(code).contains("okWithNoStore");
        }
    }

    @Nested
    class RelationshipAdapterTests {

        /** Relationship field name. */
        private static final String DEPT = "department";

        @Test
        void shouldNotGenerateRelationshipAdaptersWhenManyToOneFindEnabled() {

            // Arrange
            final EntityMetadata meta = GeneratorTestHelper.metadata(CrudOperationSet.all(),
                List.of(GeneratorTestHelper.manyToOneProperty(DEPT, true)), SourceKind.RECORD);

            // Act
            final String code = generate(meta);

            // Assert — M2O finder adapter methods are not emitted;
            // relationship filtering surfaces directly on the
            // typed {@code {Entity}FilterRequest} record via
            // flattened properties such as {@code companyIdEq}.
            assertThat(code).doesNotContain("findByDepartmentId");
            assertThat(code).doesNotContain("findWithRelationsByDepartmentId");
            assertThat(code).doesNotContain("countByDepartmentId");
            assertThat(code).doesNotContain("existsByDepartmentId");
        }
    }

    @Nested
    class SelectiveOperationsTests {

        @Test
        void shouldOnlyIncludeSaveWhenSaveSelected() {

            // Arrange
            final EntityMetadata meta = GeneratorTestHelper.metadata(CrudOperationSet.of(OP_SAVE));

            // Act
            final String code = generate(meta);

            // Assert
            assertThat(code).contains(ADAPTER_SAVE);
            assertThat(code).doesNotContain("InputAdapterFindById");
            assertThat(code).doesNotContain("InputAdapterDeleteById");
        }
    }

    @Nested
    class CustomDependencyTests {

        /** Custom base interface name. */
        private static final String BASE_INTERFACE = "CompanyInputAdapter";

        /** Custom dependency type for a search service. */
        private static final CustomDependency SEARCH_DEP = new CustomDependency(
            ClassName.get(GeneratorTestHelper.PACKAGE_NAME, "SearchService"), "searchService", "getSearchService");

        @Test
        void shouldGenerateFieldForCustomDependency() {

            // Arrange
            final EntityMetadata meta = GeneratorTestHelper.metadataWithCustomDependencies(CrudOperationSet.all(),
                BASE_INTERFACE, List.of(SEARCH_DEP));

            // Act
            final String code = generate(meta);

            // Assert
            assertThat(code).contains("private final SearchService searchService");
        }

        @Test
        void shouldGenerateConstructorParamForCustomDependency() {

            // Arrange
            final EntityMetadata meta = GeneratorTestHelper.metadataWithCustomDependencies(CrudOperationSet.all(),
                BASE_INTERFACE, List.of(SEARCH_DEP));

            // Act
            final String code = generate(meta);

            // Assert
            assertThat(code).contains("final SearchService searchService");
            assertThat(code).contains("this.searchService = searchService");
        }

        @Test
        void shouldGenerateGetterOverrideForCustomDependency() {

            // Arrange
            final EntityMetadata meta = GeneratorTestHelper.metadataWithCustomDependencies(CrudOperationSet.all(),
                BASE_INTERFACE, List.of(SEARCH_DEP));

            // Act
            final String code = generate(meta);

            // Assert
            assertThat(code).contains("@Override");
            assertThat(code).contains("public SearchService getSearchService()");
            assertThat(code).contains("return searchService");
        }

        @Test
        void shouldReuseExistingFieldWhenNameMatches() {

            // Arrange — "companyService" matches the input adapter's existing field; PATCH_BY_ID also brings
            // in a per-entity PatchApplier field, so the adapter declares two `private final` slots: the
            // service and the applier. The custom-dependency wiring must not introduce a duplicate
            // companyService field.
            final CustomDependency dep
                = new CustomDependency(ClassName.get(GeneratorTestHelper.PACKAGE_NAME, "CompanyService"),
                    "companyService", "getCompanyService");
            final EntityMetadata meta = GeneratorTestHelper.metadataWithCustomDependencies(CrudOperationSet.all(),
                BASE_INTERFACE, List.of(dep));

            // Act
            final String code = generate(meta);

            // Assert
            assertThat(code).contains("public CompanyService getCompanyService()");
            final long companyServiceFieldCount
                = code.lines().filter(l -> l.contains("private final CompanyService companyService")).count();
            assertThat(companyServiceFieldCount).isEqualTo(1);
        }
    }

    @Nested
    class ResponseShapeTests {

        /** Single-row map expression emitted in SINGLE mode. */
        private static final String TO_DTO_CALL = "dtoMapper.toDto(entity)";

        /** Single-row map expression emitted in SPLIT mode. */
        private static final String TO_RESPONSE_CALL = "dtoMapper.toResponse(entity)";

        /** Paged map expression emitted in SPLIT mode. */
        private static final String PAGE_TO_RESPONSE = "page.map(dtoMapper::toResponse)";

        /** Injected mapper field declaration emitted in SINGLE / SPLIT mode. */
        private static final String DTO_MAPPER_FIELD = "private final CompanyDtoMapper dtoMapper";

        /** {@code ResponseEntity.ok(...)} envelope prefix used in the non-SAME assertions. */
        private static final String OK_BODY = "ResponseEntity.ok(";

        @Test
        void shouldEmitIdentityOutputAdaptersInSameMode() {

            final EntityMetadata meta = GeneratorTestHelper.metadata(CrudOperationSet.all());

            final String code = generate(meta);

            assertThat(code).contains(RESPONSE_OK);
            assertThat(code).doesNotContain("dtoMapper");
        }

        @Test
        void shouldMapDomainToUnifiedDtoInSingleMode() {

            final EntityMetadata meta = GeneratorTestHelper.singleMetadata(CrudOperationSet.all());

            final String code = generate(meta);

            assertThat(code).contains(DTO_MAPPER_FIELD);
            assertThat(code).contains(OK_BODY + TO_DTO_CALL + ")");
            assertThat(code).contains("ResponseEntity.created(");
            assertThat(code).doesNotContain(RESPONSE_OK);
        }

        @Test
        void shouldMapDomainToResponseRecordInSplitMode() {

            final EntityMetadata meta
                = GeneratorTestHelper.splitMetadata(CrudOperationSet.all(), List.of(), SourceKind.RECORD);

            final String code = generate(meta);

            assertThat(code).contains(DTO_MAPPER_FIELD);
            assertThat(code).contains(OK_BODY + TO_RESPONSE_CALL + ")");
            assertThat(code).doesNotContain(RESPONSE_OK);
        }

        @Test
        void shouldMapEachPageRowToResponseInSplitMode() {

            final EntityMetadata meta
                = GeneratorTestHelper.splitMetadata(CrudOperationSet.all(), List.of(), SourceKind.RECORD);

            final String code = generate(meta);

            assertThat(code).contains(OK_BODY + PAGE_TO_RESPONSE + ")");
        }
    }

    @Nested
    class ConditionalReplyOverrideTests {

        @Test
        void shouldRouteFindAndWriteThroughVersionedCarrierWhenVersionedAndAuditable() {

            // Arrange
            final EntityMetadata meta
                = GeneratorTestHelper.versionedSplitMetadata(CrudOperationSet.all(), List.of(), SourceKind.RECORD);

            // Act
            final String code = generate(meta);

            // Assert
            assertThat(code).contains("VersionedResult<Company> result = getInputPortFindById().findByIdVersioned(id)")
                .contains("domain = dtoMapper.toDomain(object)")
                .contains("getInputPortSave().saveVersioned(domain)")
                .as("the request shape has no id, so the path id is injected as the unconditional update does")
                .contains("updateByIdVersioned(id, domain.toBuilder().id(id).build(), precondition)")
                .contains("throw new DomainInvariantException(ex.getMessage(), ex)")
                .contains("ConditionalRequestSupport.okWith(")
                .contains("ConditionalRequestSupport.okWithNoStore(")
                .contains("ConditionalRequestSupport.createdWith(")
                .contains("result.snapshot().version()")
                .contains("result.snapshot().lastModifiedAt()");
        }

        @Test
        void shouldNotEmitCarrierOverridesWhenNeitherVersionedNorAuditable() {

            // Arrange
            final EntityMetadata meta
                = GeneratorTestHelper.splitMetadata(CrudOperationSet.all(), List.of(), SourceKind.RECORD);

            // Act
            final String code = generate(meta);

            // Assert
            assertThat(code).doesNotContain("findByIdVersioned").doesNotContain("VersionedResult");
        }
    }
}
