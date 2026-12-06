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
import com.squareup.javapoet.TypeName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.BusinessKeyField;
import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.InheritanceInfo;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceConfig;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceFlags;
import dev.daymor.ultimanexus.jvm.processor.common.SourceKind;
import dev.daymor.ultimanexus.jvm.processor.common.security.OwnershipConfig;
import dev.daymor.ultimanexus.jvm.processor.common.tenancy.TenantScope;
import dev.daymor.ultimanexus.jvm.processor.common.tenancy.TenantStrategyKind;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for the business-key lookup {@link RepositoryClassGenerator} gives a repository.
 *
 * <p>
 * A business key is looked up by Hibernate's natural id, unless the entity is tenant-scoped at the row level: Hibernate
 * makes a natural id unique across the whole table, so such a key is not mapped as one, and the repository looks it up
 * by a query instead, which Hibernate's tenant filter confines to the current tenant.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class RepositoryClassGeneratorBusinessKeyTest {

    /** The natural-id lookup fragment of a single-field key. */
    private static final String NATURAL_ID_FRAGMENT = "RepositoryFindByBusinessKey<";

    /** The type arguments of a String-keyed lookup. */
    private static final String STRING_KEY_ENTITY = "String, CompanyEntity>";

    /** The natural-id lookup fragment of a compound key. */
    private static final String COMPOUND_NATURAL_ID_FRAGMENT = "RepositoryFindByBusinessKeys<";

    /** The single-field business key. */
    private static final BusinessKeyField CODE_KEY
        = BusinessKeyField.of(List.of(new BusinessKeyField.Component("code", ClassName.get(String.class))));

    /** A compound business key. */
    private static final BusinessKeyField CAMPAIGN_SERIAL_KEY
        = BusinessKeyField.of(List.of(new BusinessKeyField.Component("campaign", ClassName.get(String.class)),
            new BusinessKeyField.Component("serial", TypeName.INT)));

    @Test
    void shouldLookUpBusinessKeyByNaturalIdWhenNotTenantScoped() {

        // Act
        final String code = generate(metadata(CODE_KEY, TenantScope.NONE, CrudOperationSet.all()));

        // Assert
        assertThat(code).contains(NATURAL_ID_FRAGMENT + STRING_KEY_ENTITY).doesNotContain("@Query");
    }

    @Test
    void shouldLookUpBusinessKeyByNaturalIdWhenTenantsHaveTheirOwnSchema() {

        // Act
        final String code
            = generate(metadata(CODE_KEY, TenantScope.of(true, TenantStrategyKind.SCHEMA), CrudOperationSet.all()));

        // Assert
        assertThat(code).contains(NATURAL_ID_FRAGMENT + STRING_KEY_ENTITY);
    }

    @Test
    void shouldLookUpBusinessKeyByTenantFilteredQueryWhenRowLevelScoped() {

        // Act
        final String code
            = generate(metadata(CODE_KEY, TenantScope.of(true, TenantStrategyKind.ROW_LEVEL), CrudOperationSet.all()));

        // Assert
        assertThat(code).doesNotContain(NATURAL_ID_FRAGMENT)
            .contains("OutputPortFindByBusinessKey<" + STRING_KEY_ENTITY)
            .contains("@Query(\"select e from #{#entityName} e where e.code = ?1\")")
            .contains("Optional<CompanyEntity> findByBusinessKeyValues(String code);")
            .contains("default Optional<CompanyEntity> findByBusinessKey(final String businessKey)")
            .contains("return findByBusinessKeyValues(businessKey);");
    }

    @Test
    void shouldLookUpCompoundBusinessKeyByTenantFilteredQueryWhenRowLevelScoped() {

        // Act
        final String code = generate(
            metadata(CAMPAIGN_SERIAL_KEY, TenantScope.of(true, TenantStrategyKind.ROW_LEVEL), CrudOperationSet.all()));

        // Assert
        assertThat(code).doesNotContain(COMPOUND_NATURAL_ID_FRAGMENT)
            .contains("OutputPortFindByBusinessKey<Map<String, Object>, CompanyEntity>")
            .contains("@Query(\"select e from #{#entityName} e where e.campaign = ?1 and e.serial = ?2\")")
            .contains("Optional<CompanyEntity> findByBusinessKeyValues(String campaign, Integer serial);")
            .contains("return findByBusinessKeyValues((String) businessKey.get(\"campaign\"), "
                + "(Integer) businessKey.get(\"serial\"));");
    }

    @Test
    void shouldDeclareNoEntityClassWhenOnlyTheTenantFilteredLookupWouldNeedIt() {

        // Act
        final String code = generate(
            metadata(CODE_KEY, TenantScope.of(true, TenantStrategyKind.ROW_LEVEL), CrudOperationSet.of("FIND_BY_ID")));

        // Assert
        assertThat(code).doesNotContain("entityClass()").contains("findByBusinessKeyValues");
    }

    private static String generate(final EntityMetadata metadata) {

        return new RepositoryClassGenerator(metadata, GeneratorTestHelper.PROCESSOR_NAME).generate().toString();
    }

    private static EntityMetadata metadata(
        final BusinessKeyField key, final TenantScope scope, final CrudOperationSet operations) {

        return EntityMetadata.builder()
            .naming(GeneratorTestHelper.PACKAGE_NAME, GeneratorTestHelper.ENTITY_NAME,
                ClassName.get(GeneratorTestHelper.PACKAGE_NAME, GeneratorTestHelper.ENTITY_NAME),
                ClassName.get(GeneratorTestHelper.PACKAGE_NAME, GeneratorTestHelper.ENTITY_CLASS_NAME))
            .idTypeInfo(GeneratorTestHelper.UUID_TYPE, GeneratorTestHelper.UUID_TYPE)
            .api(operations, GeneratorTestHelper.REST_PATH)
            .persistence(GeneratorTestHelper.TABLE_NAME, SourceKind.RECORD,
                new PersistenceFlags(false, false, false, scope, OwnershipConfig.none()),
                new InheritanceInfo(GeneratorTestHelper.INHERITANCE_NONE, GeneratorTestHelper.DEFAULT_DTYPE, ""),
                PersistenceConfig.EMPTY)
            .propertyCatalog(List.of(), List.of())
            .businessKey(key)
            .build();
    }
}
