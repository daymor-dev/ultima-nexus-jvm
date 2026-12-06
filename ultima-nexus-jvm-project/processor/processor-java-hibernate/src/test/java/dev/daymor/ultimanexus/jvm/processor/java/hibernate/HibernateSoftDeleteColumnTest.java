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

package dev.daymor.ultimanexus.jvm.processor.java.hibernate;

import java.util.EnumSet;
import java.util.List;

import com.squareup.javapoet.ClassName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.InheritanceInfo;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceConfig;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceFlags;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.SourceKind;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.AdapterPlan;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.InputAdapterKind;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.OutputAdapterKind;
import dev.daymor.ultimanexus.jvm.processor.common.migration.SpecialColumn;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for the {@code deleted} column {@link HibernateEntityGenerationExtension} contributes to the migration.
 *
 * <p>
 * Hibernate's soft delete flags the rows of a JPA entity. A reactive R2DBC entity maps no Hibernate entity and gets its
 * flag column from the R2DBC backend, so the Hibernate extension has to leave it alone: both contributing would create
 * the column twice on a classpath carrying both processors.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class HibernateSoftDeleteColumnTest {

    /** Source package of the showcase entity. */
    private static final String PACKAGE_NAME = "com.example";

    /** Source simple name of the showcase entity. */
    private static final String ENTITY_NAME = "Account";

    /** The UUID id type the showcase entity is keyed by. */
    private static final ClassName UUID_TYPE = ClassName.get("java.util", "UUID");

    /** The extension under test. */
    private static final HibernateEntityGenerationExtension EXTENSION = new HibernateEntityGenerationExtension();

    @Test
    void shouldCreateTheFlagColumnWhenJpaEntitySoftDeletes() {

        final List<SpecialColumn> columns = EXTENSION.specialColumns(metadata(true, OutputAdapterKind.JPA));

        assertThat(columns).extracting(SpecialColumn::name).containsExactly("deleted");
    }

    @Test
    void shouldLeaveTheFlagColumnToTheR2dbcBackendWhenTheEntityIsReactive() {

        assertThat(EXTENSION.specialColumns(metadata(true, OutputAdapterKind.R2DBC)))
            .as("the R2DBC backend contributes it, and a second contribution would duplicate the column")
            .isEmpty();
    }

    @Test
    void shouldLeaveTheFlagColumnToTheJdbcBackendWhenTheEntityIsStoredOverJdbc() {

        assertThat(EXTENSION.specialColumns(metadata(true, OutputAdapterKind.JDBC)))
            .as("the JDBC backend contributes it, and a second contribution would duplicate the column")
            .isEmpty();
    }

    @Test
    void shouldLeaveTheFlagColumnToTheJooqBackendWhenTheEntityIsStoredOverJooq() {

        assertThat(EXTENSION.specialColumns(metadata(true, OutputAdapterKind.JOOQ)))
            .as("the jOOQ backend contributes it, and a second contribution would duplicate the column")
            .isEmpty();
    }

    @Test
    void shouldAddNoColumnWhenTheEntityDoesNotSoftDelete() {

        assertThat(EXTENSION.specialColumns(metadata(false, OutputAdapterKind.JPA))).isEmpty();
    }

    private static EntityMetadata metadata(final boolean softDelete, final OutputAdapterKind store) {

        final AdapterPlan plan = new AdapterPlan(EnumSet.of(InputAdapterKind.REST), EnumSet.of(store));

        return EntityMetadata.builder()
            .naming(PACKAGE_NAME, ENTITY_NAME, ClassName.get(PACKAGE_NAME, ENTITY_NAME),
                ClassName.get(PACKAGE_NAME, ENTITY_NAME + "Entity"))
            .idTypeInfo(UUID_TYPE, UUID_TYPE)
            .propertyCatalog(List.<PropertyDescriptor>of(), List.of())
            .api(CrudOperationSet.all(), "/accounts")
            .persistence("account", SourceKind.RECORD, PersistenceFlags.of(false, false, softDelete),
                new InheritanceInfo("NONE", "dtype", ""), PersistenceConfig.EMPTY)
            .adapterPlan(plan)
            .build();
    }
}
