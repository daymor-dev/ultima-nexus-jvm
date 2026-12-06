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

import dev.daymor.ultimanexus.jvm.processor.common.BusinessKeyField;
import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.SourceKind;
import dev.daymor.ultimanexus.jvm.processor.common.bulk.BulkConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link PersistenceAdapterClassGenerator} verifying
 * the {@code SPLIT}-mode adapter weaves the entity mapper at the
 * filtered-write boundary, and in particular that the
 * filtered-PATCH delegation builds an entity-bound
 * {@code MappingPatchApplier} bridge over the domain applier rather
 * than expecting an entity applier to exist.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class PersistenceAdapterClassGeneratorTest {

    private static String generate(final EntityMetadata meta, final BulkConfig bulkConfig) {

        final List<JavaFile> files = new PersistenceAdapterClassGenerator(meta, GeneratorTestHelper.PROCESSOR_NAME,
            true, false, false, bulkConfig).generate();
        final StringBuilder code = new StringBuilder();

        for (final JavaFile file: files) {

            code.append(file.toString());
        }
        return code.toString();
    }

    // The owner written onto a managed row straight after the mapper's null-skipping patch.
    private static String ownerWrittenAfterPatch(final String row) {

        return "entityMapper\\.patch\\(model, " + row + "\\);\\s+" + row + "\\.setOwner\\(model\\.owner\\(\\)\\);";
    }

    @Nested
    class FilteredPatchTests {

        @Test
        void shouldBridgeDomainApplierWhenPatchFiltered() {

            // Arrange
            final EntityMetadata meta
                = GeneratorTestHelper.splitMetadata(CrudOperationSet.all(), List.of(), SourceKind.RECORD);

            // Act
            final String code = generate(meta, BulkConfig.defaults());

            // Assert
            assertThat(code).contains("PatchApplier<CompanyEntity> bridge = MappingPatchApplier.bridge(");
            assertThat(code).contains("PatchApplierHolder.forEntity(Company.class)");
            assertThat(code).contains("entityMapper::toDomain");
            assertThat(code).contains("entityMapper.toEntity(merged).toBuilder().id(row.getId()).build()");
            assertThat(code).contains("return companyRepository.patchAllFiltered(patch, filter, limits, bridge).map("
                + "entityMapper::toDomain)");
        }
    }

    @Nested
    class BusinessKeyTests {

        /** The single-field lookup's signature. */
        private static final String SINGLE_LOOKUP
            = "public Optional<Company> findByBusinessKey(final String businessKey)";

        /** The narrowed lookup up to the business-key predicate. */
        private static final String SCOPED_LOOKUP
            = "return companyRepository.findOne(ownership.readable().and((root, query, builder) -> ";

        /** The natural-id lookup, which takes no predicate. */
        private static final String NATURAL_ID_LOOKUP = "companyRepository.findByBusinessKey(";

        @Test
        void shouldServeBusinessKeyLookupOverDomainModelWhenSplit() {

            // Arrange
            final EntityMetadata meta = GeneratorTestHelper.businessKeySplitMetadata(CrudOperationSet.all());

            // Act
            final String code = generate(meta, BulkConfig.disabled());

            // Assert
            assertThat(code).contains("OutputPortFindByBusinessKey<String, Company>")
                .contains(SINGLE_LOOKUP)
                .contains("return companyRepository.findByBusinessKey(businessKey).map(entityMapper::toDomain);");
        }

        // The natural-id lookup takes no predicate, so on an owned entity it answered another subject's row to
        // anybody who knew its key: the key is looked up within the caller's read scope, as the id is.
        @Test
        void shouldLookOwnedRowUpByBusinessKeyOnlyWithinTheCallersReadScope() {

            // Arrange
            final EntityMetadata meta = GeneratorTestHelper.ownedBusinessKeySplitMetadata(CrudOperationSet.all(),
                List.of(new BusinessKeyField.Component("code", ClassName.get(String.class))));

            // Act
            final String code = generate(meta, BulkConfig.disabled());

            // Assert
            assertThat(code).contains(SINGLE_LOOKUP)
                .contains(
                    SCOPED_LOOKUP + "builder.equal(root.get(\"code\"), businessKey))).map(entityMapper::toDomain);")
                .doesNotContain(NATURAL_ID_LOOKUP);
        }

        @Test
        void shouldMatchEveryComponentOfCompoundKeyWithinTheCallersReadScope() {

            // Arrange
            final EntityMetadata meta = GeneratorTestHelper.ownedBusinessKeySplitMetadata(CrudOperationSet.all(),
                List.of(new BusinessKeyField.Component("campaign", ClassName.get(String.class)),
                    new BusinessKeyField.Component("serial", ClassName.get(Integer.class))));

            // Act
            final String code = generate(meta, BulkConfig.disabled());

            // Assert
            assertThat(code)
                .contains("public Optional<Company> findByBusinessKey(final Map<String, Object> businessKey)")
                .contains(SCOPED_LOOKUP
                    + "builder.and(builder.equal(root.get(\"campaign\"), businessKey.get(\"campaign\")), "
                    + "builder.equal(root.get(\"serial\"), businessKey.get(\"serial\")))))"
                    + ".map(entityMapper::toDomain);")
                .doesNotContain(NATURAL_ID_LOOKUP);
        }
    }

    @Nested
    class ManagedWriteTests {

        /** The flush statement asserted on both write methods. */
        private static final String FLUSH = "JpaFlush.flush(entityManager)";

        /** The managed-entity-to-domain return statement asserted on both write methods. */
        private static final String RETURN_DOMAIN = "return entityMapper.toDomain(managed)";

        @Test
        void shouldFlushAfterSaveSoLifecycleCallbacksReflectInResponse() {

            // Arrange
            final EntityMetadata meta
                = GeneratorTestHelper.splitMetadata(CrudOperationSet.all(), List.of(), SourceKind.RECORD);

            // Act
            final String code = generate(meta, BulkConfig.disabled());

            // Assert
            assertThat(code).contains("@PersistenceContext")
                .contains("EntityManager entityManager")
                .contains("final CompanyEntity managed = companyRepository.save(entityMapper.toEntity(model))")
                .contains(FLUSH)
                .contains(RETURN_DOMAIN);
        }

        @Test
        void shouldMergeAndFlushOnUpdateByIdSoLifecycleCallbacksReflectInResponse() {

            // Arrange
            final EntityMetadata meta
                = GeneratorTestHelper.splitMetadata(CrudOperationSet.all(), List.of(), SourceKind.RECORD);

            // Act
            final String code = generate(meta, BulkConfig.disabled());

            // Assert
            assertThat(code).contains(
                "final CompanyEntity managed = companyRepository.findById(id).orElseThrow(() -> new NotFoundException(")
                .contains("entityMapper.patch(model, managed)")
                .contains(FLUSH)
                .contains(RETURN_DOMAIN);
        }
    }

    @Nested
    class OwnedRowTests {

        /** The generated adapter of an owned entity. */
        private final String code
            = generate(GeneratorTestHelper.ownedSplitMetadata(CrudOperationSet.all()), BulkConfig.disabled());

        @Test
        void shouldReadRowByIdOnlyWithinTheCallersScope() {

            // An out-of-scope row is absent, so a lookup cannot confirm another subject's row exists.
            assertThat(code).contains("return companyRepository.findOne(ownership.readableRow(id))")
                .contains("return companyRepository.exists(ownership.readableRow(id))");
        }

        @Test
        void shouldChangeOnlyRowsTheCallerMayWrite() {

            // Locked within the scope, not read and then written by id: a row changing owner in between is either
            // locked first or no longer matches.
            assertThat(code)
                .contains("JpaConditionalWriter.lock(entityManager, CompanyEntity.class, ownership.writableRow(id))"
                    + ".orElseThrow(")
                .contains("entityManager.remove(JpaConditionalWriter.lock(entityManager, CompanyEntity.class, "
                    + "ownership.writableRow(id))")
                .doesNotContain("companyRepository.findOne(ownership.writableRow(id)).orElseThrow(")
                .doesNotContain("companyRepository.deleteById(id)");
        }

        // The mapper's patch skips nulls, so without this write a stored owner could never be cleared: a
        // shared-role holder sharing their own row with everybody saw it stay theirs.
        @Test
        void shouldWriteTheDecidedOwnerOntoTheRowEvenWhenItIsAbsent() {

            assertThat(code).containsPattern(ownerWrittenAfterPatch("managed"))
                .containsPattern(ownerWrittenAfterPatch("existing"));
        }

        @Test
        void shouldRefuseCreateNamingRowTheCallerMayNotWrite() {

            // Falling through to save would merge over another subject's row that shares the id.
            assertThat(code).contains("if (entityManager.find(CompanyEntity.class, model.getId()) != null)");
        }
    }

    @Nested
    class OwnedBulkWriteTests {

        /** The generated adapter of an owned entity declaring the default bulk operations. */
        private final String code
            = generate(GeneratorTestHelper.ownedSplitMetadata(CrudOperationSet.all()), BulkConfig.defaults());

        @Test
        void shouldNarrowEveryFilteredWriteToRowsTheCallerMayWrite() {

            // The narrowing joins the whole query, so an OR-combined filter cannot reach another subject's rows.
            assertThat(code)
                .contains("companyRepository.updateAllFiltered(entityMapper.toEntity(claimed(template)), filter, "
                    + "limits, ownership.writable())")
                .contains("companyRepository.patchAllFiltered(patch, filter, limits, bridge, ownership.writable())")
                .contains("companyRepository.deleteAllFiltered(filter, limits, ownership.writable())");
        }

        @Test
        void shouldDecideOwnerOfEveryRowFilteredWriteStores() {

            // A template or patch document may name the owner, so each stored row is claimed as a single write is.
            assertThat(code).contains("OwnerAccessor<Company>")
                .contains("claimFor(ownership.writeScope(), model).orElseThrow(() -> "
                    + "new RowOwnershipViolationException(\"Company\"))")
                .contains("final Company merged = claimed(patched);");
        }

        @Test
        void shouldNotExposeUnnarrowedListDelegations() {

            // The bulk services write each item through the narrowed single-row methods instead.
            assertThat(code).doesNotContain("companyRepository.saveAll(").doesNotContain("OutputPortSaveAll");
        }
    }

    @Nested
    class VersionedCarrierTests {

        @Test
        void shouldCaptureSnapshotOffManagedEntityWhenVersionedAndAuditable() {

            // Arrange
            final EntityMetadata meta
                = GeneratorTestHelper.versionedSplitMetadata(CrudOperationSet.all(), List.of(), SourceKind.RECORD);

            // Act
            final String code = generate(meta, BulkConfig.disabled());

            // Assert — the port surface lives on the composed interface's extends
            // clause; the adapter implements that single interface.
            assertThat(code).contains("OutputPortFindById<UUID, Company>")
                .contains("implements CompanyOutputPort")
                .contains("public VersionedResult<Company> saveVersioned(final Company model)")
                .contains("public Optional<VersionedResult<Company>> findByIdVersioned(final UUID id)")
                .contains("public VersionedResult<Company> updateByIdVersioned(final UUID id, final Company model)")
                .contains("new VersionSnapshot(managed.getVersion(), managed.getLastModifiedAt())")
                .contains("return new VersionedResult<>(entityMapper.toDomain(managed), snapshot)");
        }

        @Test
        void shouldNotEmitVersionedOverridesWhenNeitherVersionedNorAuditable() {

            // Arrange
            final EntityMetadata meta
                = GeneratorTestHelper.splitMetadata(CrudOperationSet.all(), List.of(), SourceKind.RECORD);

            // Act
            final String code = generate(meta, BulkConfig.disabled());

            // Assert
            assertThat(code).doesNotContain("saveVersioned").doesNotContain("VersionedResult");
        }
    }
}
