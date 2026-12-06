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

import java.util.EnumSet;
import java.util.List;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.JavaFile;
import com.squareup.javapoet.TypeName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.annotation.BulkDeliverySemantic;
import dev.daymor.ultimanexus.jvm.annotation.CrudOperation;
import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadataBuilder;
import dev.daymor.ultimanexus.jvm.processor.common.InheritanceInfo;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceConfig;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceFlags;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.SourceKind;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.AdapterPlan;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.InputAdapterKind;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.OutputAdapterKind;
import dev.daymor.ultimanexus.jvm.processor.common.bulk.BulkConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link JooqOutputAdapterGenerator}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class JooqOutputAdapterGeneratorTest {

    /** Source package of the showcase entity. */
    private static final String PACKAGE_NAME = "com.example";

    /** Source simple name of the showcase entity. */
    private static final String ENTITY_NAME = "Account";

    /** The generated entity simple name. */
    private static final String ENTITY_SIMPLE = "AccountEntity";

    /** Canonical processor name written to {@code @Generated}. */
    private static final String PROCESSOR_NAME = "test.Processor";

    /** The package the code generator emits {@code Tables} into. */
    private static final String TABLES_PACKAGE = "com.example.jooq";

    /** The request path the entity is exposed at. */
    private static final String PATH = "/accounts";

    /** The UUID id type the showcase entity is keyed by. */
    private static final ClassName UUID_TYPE = ClassName.get("java.util", "UUID");

    /** The String scalar type. */
    private static final ClassName STRING_TYPE = ClassName.get("java.lang", "String");

    /** The inheritance discriminator the builder requires but the entity does not use. */
    private static final String INHERITANCE_NONE = "NONE";

    /** The Spring stereotype the generated adapter carries. */
    private static final String REPOSITORY = "@Repository";

    @Test
    void shouldEmitFullCrudRepositoryOverJooqDslWhenGenerating() {

        final String code = generate();

        assertThat(code).as("class").contains("class AccountPersistenceAdapter");
        assertThat(code).as("stereotype").contains(REPOSITORY);
        assertThat(code).as("DSLContext field").contains("DSLContext dsl");
        assertThat(code).as("query executor field").contains("JooqQueryExecutor<AccountEntity>");
        assertThat(code).as("save port").contains("OutputPortSave<AccountEntity>");
        assertThat(code).as("find-by-id port").contains("OutputPortFindById<UUID, AccountEntity>");
        assertThat(code).as("delete-by-id port").contains("OutputPortDeleteById<UUID>");
    }

    @Test
    void shouldUpsertOnSaveWhenGenerating() {

        final String code = generate();

        assertThat(code).as("id assigned on save").contains("UUID.randomUUID()");
        assertThat(code).as("insert").contains("insertInto(Tables.ACCOUNT)");
        assertThat(code).as("upsert on conflict").contains(".onConflict(").contains(".doUpdate()");
        assertThat(code).as("returns with id").contains("toBuilder().id(newId).build()");
    }

    @Test
    void shouldDelegateFilteredFindAndCountToExecutorWhenGenerating() {

        final String code = generate();

        assertThat(code).as("filtered find delegates").contains("queryExecutor.findAll(filter, query)");
        assertThat(code).as("count delegates").contains("queryExecutor.count(filter)");
        assertThat(code).as("count-filtered port").contains("OutputPortCountFiltered<UUID>");
    }

    private static String generate() {

        final List<JavaFile> files = new JooqOutputAdapterGenerator(metadata(), PROCESSOR_NAME, true, true, false,
            BulkConfig.disabled(), TABLES_PACKAGE).generate();
        final StringBuilder sb = new StringBuilder();

        for (final JavaFile file: files) {

            sb.append(file.toString());
        }
        return sb.toString();
    }

    private static EntityMetadata metadata() {

        final AdapterPlan plan = new AdapterPlan(EnumSet.of(InputAdapterKind.REST), EnumSet.of(OutputAdapterKind.JOOQ),
            EnumSet.noneOf(CrudOperation.class), BulkDeliverySemantic.ATOMIC, null, null);
        final List<PropertyDescriptor> scalars
            = List.of(new PropertyDescriptor("reference", STRING_TYPE, List.of(), false, false, false, null));
        return commonParts(scalars).adapterPlan(plan).build();
    }

    private static EntityMetadataBuilder commonParts(final List<PropertyDescriptor> scalars) {

        final TypeName idType = UUID_TYPE;
        return EntityMetadata.builder()
            .naming(PACKAGE_NAME, ENTITY_NAME, ClassName.get(PACKAGE_NAME, ENTITY_NAME),
                ClassName.get(PACKAGE_NAME, ENTITY_SIMPLE))
            .idTypeInfo(idType, idType)
            .propertyCatalog(scalars, List.of())
            .api(CrudOperationSet.all(), PATH)
            .persistence("account", SourceKind.RECORD, PersistenceFlags.NONE,
                new InheritanceInfo(INHERITANCE_NONE, "dtype", ""), PersistenceConfig.EMPTY);
    }
}
