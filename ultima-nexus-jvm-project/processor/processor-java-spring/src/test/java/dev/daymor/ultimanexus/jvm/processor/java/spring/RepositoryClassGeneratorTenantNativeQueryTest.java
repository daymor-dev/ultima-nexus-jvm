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

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import com.squareup.javapoet.ClassName;
import org.junit.jupiter.api.Test;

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
 * Unit tests for the tenant condition {@link RepositoryClassGenerator} puts on the native SQL of a repository.
 *
 * <p>
 * Hibernate confines every query it builds to the session's tenant, but not native SQL. A restorable entity's restore,
 * its read of a deleted row and its trash listing are native, because the soft-delete restriction hides deleted rows
 * from every other query, so under row-level tenancy each must bind the current tenant itself. The scan reads every
 * native query the generator emits, so a native query added later without the condition fails here.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class RepositoryClassGeneratorTenantNativeQueryTest {

    /** The condition confining a native statement to the current tenant. */
    private static final String TENANT_CONDITION = " and tenant_id = ?#{requireTenantId()}";

    /** The row-level tenant scope. */
    private static final TenantScope ROW_LEVEL = TenantScope.of(true, TenantStrategyKind.ROW_LEVEL);

    /** How many native queries a restorable repository declares: restore, read of a deleted row, trash. */
    private static final int RESTORABLE_NATIVE_QUERIES = 3;

    /** A native query annotation and its SQL. */
    private static final Pattern NATIVE_QUERY
        = Pattern.compile("@Query\\(\\s*value = \"([^\"]*)\",\\s*nativeQuery = true\\s*\\)");

    @Test
    void shouldConfineTheRestoreToTheCurrentTenantWhenRowLevelScoped() {

        // Act
        final String code = generate(metadata(ROW_LEVEL, false));

        // Assert
        assertThat(nativeQueries(code)).contains("update company set deleted = false where id = ?1" + TENANT_CONDITION,
            "select * from company where id = ?1 and deleted = true" + TENANT_CONDITION,
            "select * from company where deleted = true" + TENANT_CONDITION);
    }

    @Test
    void shouldConfineTheVersionedRestoreToTheCurrentTenantWhenRowLevelScoped() {

        // Act
        final String code = generate(metadata(ROW_LEVEL, true));

        // Assert
        assertThat(nativeQueries(code))
            .contains("update company set deleted = false, version = version + 1 where id = ?1" + TENANT_CONDITION);
    }

    @Test
    void shouldCarryTheTenantConditionOnEveryNativeQueryWhenRowLevelScoped() {

        // Act
        final List<String> queries = new ArrayList<>(nativeQueries(generate(metadata(ROW_LEVEL, false))));
        queries.addAll(nativeQueries(generate(metadata(ROW_LEVEL, true))));

        // Assert
        assertThat(queries).as("Hibernate's tenant filter never reaches native SQL")
            .hasSize(2 * RESTORABLE_NATIVE_QUERIES)
            .allSatisfy(sql -> assertThat(sql).endsWith(TENANT_CONDITION));
    }

    @Test
    void shouldLeaveTheNativeQueriesUnconfinedWhenTenantsHaveTheirOwnSchema() {

        // Act
        final List<String> queries
            = nativeQueries(generate(metadata(TenantScope.of(true, TenantStrategyKind.SCHEMA), false)));

        // Assert
        assertThat(queries).as("each tenant's connection reaches its own schema only")
            .hasSize(RESTORABLE_NATIVE_QUERIES)
            .noneSatisfy(sql -> assertThat(sql).contains("tenant_id"));
    }

    @Test
    void shouldLeaveTheNativeQueriesUnconfinedWhenNotTenantScoped() {

        // Act
        final List<String> queries = nativeQueries(generate(metadata(TenantScope.NONE, false)));

        // Assert
        assertThat(queries).hasSize(RESTORABLE_NATIVE_QUERIES).noneSatisfy(sql -> assertThat(sql).contains("tenant"));
    }

    private static List<String> nativeQueries(final String code) {

        final List<String> queries = new ArrayList<>();
        final Matcher matcher = NATIVE_QUERY.matcher(code);

        while (matcher.find()) {

            queries.add(matcher.group(1));
        }
        assertThat(code.split("nativeQuery = true", -1)).as("every native query is read by the scan")
            .hasSize(queries.size() + 1);
        return queries;
    }

    private static String generate(final EntityMetadata metadata) {

        return new RepositoryClassGenerator(metadata, GeneratorTestHelper.PROCESSOR_NAME).generate().toString();
    }

    private static EntityMetadata metadata(final TenantScope scope, final boolean versioned) {

        return EntityMetadata.builder()
            .naming(GeneratorTestHelper.PACKAGE_NAME, GeneratorTestHelper.ENTITY_NAME,
                ClassName.get(GeneratorTestHelper.PACKAGE_NAME, GeneratorTestHelper.ENTITY_NAME),
                ClassName.get(GeneratorTestHelper.PACKAGE_NAME, GeneratorTestHelper.ENTITY_CLASS_NAME))
            .idTypeInfo(GeneratorTestHelper.UUID_TYPE, GeneratorTestHelper.UUID_TYPE)
            .api(CrudOperationSet.all(), GeneratorTestHelper.REST_PATH)
            .persistence(GeneratorTestHelper.TABLE_NAME, SourceKind.RECORD,
                new PersistenceFlags(versioned, false, true, scope, OwnershipConfig.none()),
                new InheritanceInfo(GeneratorTestHelper.INHERITANCE_NONE, GeneratorTestHelper.DEFAULT_DTYPE, ""),
                new PersistenceConfig(false, false, false, List.of(), List.of(), true))
            .propertyCatalog(List.of(), List.of())
            .build();
    }
}
