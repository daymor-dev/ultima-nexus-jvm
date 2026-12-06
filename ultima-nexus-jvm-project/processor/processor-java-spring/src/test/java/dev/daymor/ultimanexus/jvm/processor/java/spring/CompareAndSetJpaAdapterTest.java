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
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.InheritanceInfo;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceConfig;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceFlags;
import dev.daymor.ultimanexus.jvm.processor.common.SourceKind;
import dev.daymor.ultimanexus.jvm.processor.common.bulk.BulkConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for the compare-and-set write the JPA persistence adapters emit:
 * the output port over an entity that is its own model, and the mapping
 * adapter over a separate domain model.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class CompareAndSetJpaAdapterTest {

    /** The operation the write replaces a row through. */
    private static final String UPDATE_BY_ID = "UPDATE_BY_ID";

    /** The opening of the emitted write's signature on an entity that is its own model. */
    private static final String ENTITY_SIGNATURE = "public Optional<CompanyEntity> updateByIdIf(final UUID id";

    /** The opening of the field-selecting write on the row with the addressed id. */
    private static final String FIELDS_WRITE
        = "return JpaConditionalWriter.updateFieldsIf(entityManager, CompanyEntity.class, id, expected, ";

    /** The opening of the mapping adapter's locked write. */
    private static final String MAPPED_WRITE
        = "return JpaConditionalWriter.updateIf(entityManager, " + "CompanyEntity.class, ";

    @Test
    void shouldLockAndMergeReplacementThroughEntityManagerWhenEntityIsItsOwnModel() {

        final String code = outputPort(GeneratorTestHelper.metadata(CrudOperationSet.of(UPDATE_BY_ID)));

        assertThat(code).as("the port the service reaches the write through")
            .contains("OutputPortUpdateByIdIf<UUID, CompanyEntity>");
        assertThat(code).as("the entity manager the locking read runs on").contains("@PersistenceContext");
        assertThat(code).contains(ENTITY_SIGNATURE)
            .contains("final FilterRequest expected")
            .contains("final CompanyEntity replacement = model.toBuilder().id(id).build();")
            .contains("return JpaConditionalWriter.updateIf(entityManager, CompanyEntity.class, id, expected, "
                + "replacement, locked -> entityManager.merge(replacement));");
    }

    @Test
    void shouldMergeLockedVersionOntoReplacementWhenEntityIsVersioned() {

        final String code = outputPort(versionedSameMetadata(CrudOperationSet.of(UPDATE_BY_ID)));

        // A replacement without a version would be merged as a new row; the locked row's version is the one the
        // writer already required the replacement to match.
        assertThat(code)
            .contains("locked -> entityManager.merge(replacement.toBuilder().version(locked.getVersion()).build()));");
    }

    @Test
    void shouldLeaveAdapterWithoutEntityManagerWhenEntityCannotBeUpdated() {

        final String code = outputPort(GeneratorTestHelper.metadata(CrudOperationSet.of("SAVE")));

        assertThat(code).doesNotContain("updateByIdIf").doesNotContain("EntityManager");
    }

    @Test
    void shouldPatchLockedRowAndMapItBackWhenDomainIsMapped() {

        final String code = persistenceAdapter(GeneratorTestHelper.singleMetadata(CrudOperationSet.of(UPDATE_BY_ID)));

        assertThat(code).contains("OutputPortUpdateByIdIf<UUID, Company>")
            .contains(MAPPED_WRITE + "id, expected, entityMapper.toEntity(model), managed -> {")
            .contains("entityMapper.patch(model, managed);")
            .contains("}).map(entityMapper::toDomain);");
    }

    @Test
    void shouldAddressWritableRowAndWriteDecidedOwnerWhenEntityIsOwned() {

        final String code = persistenceAdapter(GeneratorTestHelper.ownedSplitMetadata(CrudOperationSet.all()));

        // The scope joins the locking read, so a row the caller may not change never matches; checking it first
        // and writing by id afterwards would leave a window for the row to change hands.
        assertThat(code)
            .contains(MAPPED_WRITE + "ownership.writableRow(id), expected, entityMapper.toEntity(model), managed -> {")
            .containsPattern("entityMapper\\.patch\\(model, managed\\);\\s+managed\\.setOwner\\(model\\.owner\\(\\)\\);"
                + "\\s+return managed;");
    }

    @Test
    void shouldCopyOnlyNamedFieldsOntoLockedRowWhenEntityIsItsOwnModel() {

        final String code = outputPort(GeneratorTestHelper.metadata(CrudOperationSet.of(UPDATE_BY_ID)));

        assertThat(code).as("the field write rides the same locking read, naming the attributes to copy")
            .contains("public Optional<CompanyEntity> updateFieldsByIdIf(final UUID id")
            .contains("final Set<String> fields")
            .contains(FIELDS_WRITE + "replacement, fields);");
    }

    @Test
    void shouldCopyOnlyNamedFieldsAndMapRowBackWhenDomainIsMapped() {

        final String code = persistenceAdapter(GeneratorTestHelper.singleMetadata(CrudOperationSet.of(UPDATE_BY_ID)));

        assertThat(code).contains("public Optional<Company> updateFieldsByIdIf(final UUID id")
            .contains(FIELDS_WRITE + "entityMapper.toEntity(model), fields).map(entityMapper::toDomain);");
    }

    @Test
    void shouldAddressWritableRowForFieldWriteWhenEntityIsOwned() {

        final String code = persistenceAdapter(GeneratorTestHelper.ownedSplitMetadata(CrudOperationSet.all()));

        assertThat(code).contains("return JpaConditionalWriter.updateFieldsIf(entityManager, CompanyEntity.class, "
            + "ownership.writableRow(id), expected, entityMapper.toEntity(model), fields)");
    }

    private static String outputPort(final EntityMetadata metadata) {

        return join(new OutputPortClassGenerator(metadata, GeneratorTestHelper.PROCESSOR_NAME).generate());
    }

    private static String persistenceAdapter(final EntityMetadata metadata) {

        return join(new PersistenceAdapterClassGenerator(metadata, GeneratorTestHelper.PROCESSOR_NAME, false, false,
            false, BulkConfig.disabled()).generate());
    }

    private static String join(final List<JavaFile> files) {

        final StringBuilder code = new StringBuilder();

        for (final JavaFile file: files) {

            code.append(file);
        }
        return code.toString();
    }

    /**
     * Creates entity metadata with no properties whose entity is its own
     * domain model and carries a version.
     *
     * @param  ops the CRUD operations
     * @return     the versioned metadata
     */
    private static EntityMetadata versionedSameMetadata(final CrudOperationSet ops) {

        return EntityMetadata.builder()
            .naming(GeneratorTestHelper.PACKAGE_NAME, GeneratorTestHelper.ENTITY_NAME,
                ClassName.get(GeneratorTestHelper.PACKAGE_NAME, GeneratorTestHelper.ENTITY_NAME),
                ClassName.get(GeneratorTestHelper.PACKAGE_NAME, GeneratorTestHelper.ENTITY_CLASS_NAME))
            .idTypeInfo(GeneratorTestHelper.UUID_TYPE, GeneratorTestHelper.UUID_TYPE)
            .api(ops, GeneratorTestHelper.REST_PATH)
            .persistence(GeneratorTestHelper.TABLE_NAME, SourceKind.RECORD, PersistenceFlags.of(true, false, false),
                new InheritanceInfo(GeneratorTestHelper.INHERITANCE_NONE, GeneratorTestHelper.DEFAULT_DTYPE, ""),
                PersistenceConfig.EMPTY)
            .propertyCatalog(List.of(), List.of())
            .build();
    }
}
