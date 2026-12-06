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

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.FieldSpec;
import com.squareup.javapoet.TypeName;
import com.squareup.javapoet.TypeSpec;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.junit.jupiter.MockitoExtension;

import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.InheritanceInfo;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceConfig;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceFlags;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.SourceKind;
import dev.daymor.ultimanexus.jvm.processor.common.caching.CachedConfig;
import dev.daymor.ultimanexus.jvm.processor.common.identity.DefaultIdentityMethodBuilder;
import dev.daymor.ultimanexus.jvm.processor.common.migration.SpecialColumn;
import dev.daymor.ultimanexus.jvm.processor.common.resolve.SourceIdFieldReader;
import dev.daymor.ultimanexus.jvm.processor.common.schema.BusinessKeyConfig;
import dev.daymor.ultimanexus.jvm.processor.common.schema.SchemaConfig;
import dev.daymor.ultimanexus.jvm.processor.common.security.OwnershipConfig;
import dev.daymor.ultimanexus.jvm.processor.common.spi.EntityGenerationContext;
import dev.daymor.ultimanexus.jvm.processor.common.spi.SpecialFieldsContribution;
import dev.daymor.ultimanexus.jvm.processor.common.tenancy.TenantScope;
import dev.daymor.ultimanexus.jvm.processor.common.tenancy.TenantStrategyKind;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceProperty;
import dev.daymor.ultimanexus.jvm.processor.java.jpa.AutoDetections;
import dev.daymor.ultimanexus.jvm.processor.java.jpa.EntityGeneratorConfig;
import dev.daymor.ultimanexus.jvm.processor.java.jpa.IdStrategyConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for the Hibernate row-level tenant discriminator hook on
 * {@link HibernateEntityGenerationExtension} — emission of the
 * {@code @org.hibernate.annotations.TenantId tenantId} special field
 * driven by {@code @TenantScoped}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@ExtendWith(MockitoExtension.class)
class HibernateTenantIdEmissionTest {

    /** Source package. */
    private static final String PACKAGE_NAME = "com.example";

    /** Source type. */
    private static final ClassName SOURCE_TYPE = ClassName.get(PACKAGE_NAME, "Company");

    /** Generated entity simple name. */
    private static final String ENTITY_SIMPLE = "CompanyEntity";

    /** Default table. */
    private static final String TABLE_NAME = "company";

    /** UUID type. */
    private static final TypeName UUID_TYPE = TypeName.get(UUID.class);

    /** Inheritance NONE. */
    private static final String INHERITANCE_NONE = "NONE";

    /** Discriminator default. */
    private static final String DEFAULT_DTYPE = "dtype";

    /** Processor name. */
    private static final String PROCESSOR_NAME
        = "dev.daymor.ultimanexus.jvm.processor.java.jpa.JpaGenerateEntityProcessor";

    /** Excluded packages. */
    private static final Set<String> EXCLUDED_PACKAGES = Set.of("lombok");

    /** Hibernate {@code @TenantId} annotation FQN. */
    private static final String TENANT_ID_FQN = "org.hibernate.annotations.TenantId";

    /** Hibernate {@code @NaturalId} annotation FQN. */
    private static final String NATURAL_ID_FQN = "org.hibernate.annotations.NaturalId";

    /** Hibernate {@code @NaturalIdCache} annotation FQN. */
    private static final String NATURAL_ID_CACHE_FQN = "org.hibernate.annotations.NaturalIdCache";

    /** The business-key field. */
    private static final String CODE = "code";

    /** The business-key property. */
    private static final PropertyDescriptor CODE_PROPERTY
        = new PropertyDescriptor(CODE, TypeName.get(String.class), List.of(), false, false, false, null);

    /** A single-field business key whose natural-id lookups are asked to be cached. */
    private static final BusinessKeyConfig CACHED_CODE_KEY = new BusinessKeyConfig(List.of(CODE), true);

    /** Extension under test — instantiated fresh per test. */
    private final HibernateEntityGenerationExtension extension = new HibernateEntityGenerationExtension();

    @Test
    void shouldEmitNothingWhenNotTenantScoped() {

        // Arrange
        final EntityGeneratorConfig config = configFor(TenantScope.NONE);

        // Act
        final SpecialFieldsContribution contribution
            = extension.contributeSpecialFields(new EntityGenerationContext(config));

        // Assert
        assertThat(contribution.isEmpty()).isTrue();
    }

    @Test
    void shouldEmitTenantIdFieldWhenRowLevelScoped() {

        // Arrange
        final EntityGeneratorConfig config = configFor(TenantScope.of(true, TenantStrategyKind.ROW_LEVEL));

        // Act
        final SpecialFieldsContribution contribution
            = extension.contributeSpecialFields(new EntityGenerationContext(config));

        // Assert
        assertThat(contribution.fields()).hasSize(1);
        assertThat(contribution.fields().getFirst().toString()).contains(TENANT_ID_FQN).contains("tenantId");
        assertThat(contribution.getters()).hasSize(1);
        assertThat(contribution.getters().getFirst().name).isEqualTo("getTenantId");
        assertThat(contribution.builderProperties()).hasSize(1);
        assertThat(contribution.entityListeners()).isEmpty();
    }

    @Test
    void shouldEmitNothingWhenSchemaScoped() {

        // Arrange
        final EntityGeneratorConfig config = configFor(TenantScope.of(true, TenantStrategyKind.SCHEMA));

        // Act
        final SpecialFieldsContribution contribution
            = extension.contributeSpecialFields(new EntityGenerationContext(config));

        // Assert
        assertThat(contribution.isEmpty()).isTrue();
    }

    @Test
    void shouldReportTenantColumnToMigrationWhenRowLevelScoped() {

        // Arrange
        final EntityMetadata metadata = metadataFor(TenantScope.of(true, TenantStrategyKind.ROW_LEVEL));

        // Act
        final List<SpecialColumn> columns = extension.specialColumns(metadata);

        // Assert
        assertThat(columns).containsExactly(new SpecialColumn("tenant_id", "varchar(255)", false));
    }

    @Test
    void shouldReportNoTenantColumnWhenSchemaScoped() {

        // Arrange
        final EntityMetadata metadata = metadataFor(TenantScope.of(true, TenantStrategyKind.SCHEMA));

        // Act
        final List<SpecialColumn> columns = extension.specialColumns(metadata);

        // Assert
        assertThat(columns).isEmpty();
    }

    @Test
    void shouldNotMapTheBusinessKeyAsNaturalIdWhenRowLevelScoped() {

        // Arrange
        final EntityGeneratorConfig config
            = configFor(TenantScope.of(true, TenantStrategyKind.ROW_LEVEL), CACHED_CODE_KEY);
        final FieldSpec.Builder field = FieldSpec.builder(String.class, CODE);

        // Act
        extension.contributeScalarField(field, CODE_PROPERTY, new EntityGenerationContext(config));

        // Assert
        assertThat(field.build().toString()).doesNotContain(NATURAL_ID_FQN);
    }

    @Test
    void shouldMapTheBusinessKeyAsNaturalIdWhenSchemaScoped() {

        // Arrange
        final EntityGeneratorConfig config
            = configFor(TenantScope.of(true, TenantStrategyKind.SCHEMA), CACHED_CODE_KEY);
        final FieldSpec.Builder field = FieldSpec.builder(String.class, CODE);

        // Act
        extension.contributeScalarField(field, CODE_PROPERTY, new EntityGenerationContext(config));

        // Assert
        assertThat(field.build().toString()).contains(NATURAL_ID_FQN);
    }

    @Test
    void shouldEmitNoNaturalIdCacheWhenRowLevelScoped() {

        // Arrange
        final EntityGeneratorConfig config
            = configFor(TenantScope.of(true, TenantStrategyKind.ROW_LEVEL), CACHED_CODE_KEY);
        final TypeSpec.Builder type = TypeSpec.classBuilder(ENTITY_SIMPLE);

        // Act
        extension.contributeClassAnnotations(type, new EntityGenerationContext(config));

        // Assert
        assertThat(type.build().toString()).doesNotContain(NATURAL_ID_CACHE_FQN);
    }

    private static EntityMetadata metadataFor(final TenantScope tenantScope) {

        return EntityMetadata.builder()
            .naming(PACKAGE_NAME, SOURCE_TYPE.simpleName(), SOURCE_TYPE, ClassName.get(PACKAGE_NAME, ENTITY_SIMPLE))
            .idTypeInfo(UUID_TYPE, UUID_TYPE)
            .propertyCatalog(List.of(), List.of())
            .api(CrudOperationSet.all(), "/companies")
            .persistence(TABLE_NAME, SourceKind.RECORD,
                new PersistenceFlags(false, false, false, tenantScope, OwnershipConfig.none()),
                new InheritanceInfo(INHERITANCE_NONE, DEFAULT_DTYPE, ""), PersistenceConfig.EMPTY)
            .build();
    }

    private EntityGeneratorConfig configFor(final TenantScope tenantScope) {

        return configFor(tenantScope, BusinessKeyConfig.EMPTY);
    }

    private EntityGeneratorConfig configFor(final TenantScope tenantScope, final BusinessKeyConfig businessKey) {

        final PersistenceFlags flags = new PersistenceFlags(false, false, false, tenantScope, OwnershipConfig.none());
        final AutoDetections detections = new AutoDetections(SchemaConfig.EMPTY, businessKey, Map.of(), Map.of(),
            PersistenceConfig.EMPTY, CachedConfig.disabled());
        return EntityGeneratorConfig.builder()
            .naming(PACKAGE_NAME, ENTITY_SIMPLE, SOURCE_TYPE, SourceKind.RECORD, TABLE_NAME)
            .flags(flags)
            .inheritance(INHERITANCE_NONE, DEFAULT_DTYPE, "", null)
            .idModel(new SourceIdFieldReader.IdField(UUID_TYPE, FakeSourceProperty.of("id", "java.util.UUID")),
                IdStrategyConfig.DEFAULT, null)
            .properties(List.of())
            .detections(detections)
            .processing(new DefaultIdentityMethodBuilder(), PROCESSOR_NAME, EXCLUDED_PACKAGES)
            .build();
    }
}
