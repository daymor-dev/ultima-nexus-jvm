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

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.FieldSpec;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeName;
import com.squareup.javapoet.TypeSpec;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.junit.jupiter.MockitoExtension;

import dev.daymor.ultimanexus.jvm.processor.common.PersistenceConfig;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceFlags;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.SourceKind;
import dev.daymor.ultimanexus.jvm.processor.common.caching.CacheOperationsConfig;
import dev.daymor.ultimanexus.jvm.processor.common.caching.CachedBehaviour;
import dev.daymor.ultimanexus.jvm.processor.common.caching.CachedConfig;
import dev.daymor.ultimanexus.jvm.processor.common.identity.DefaultIdentityMethodBuilder;
import dev.daymor.ultimanexus.jvm.processor.common.resolve.SourceIdFieldReader;
import dev.daymor.ultimanexus.jvm.processor.common.schema.BusinessKeyConfig;
import dev.daymor.ultimanexus.jvm.processor.common.schema.SchemaConfig;
import dev.daymor.ultimanexus.jvm.processor.common.spi.EntityGenerationContext;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceProperty;
import dev.daymor.ultimanexus.jvm.processor.java.jpa.AutoDetections;
import dev.daymor.ultimanexus.jvm.processor.java.jpa.EntityGeneratorConfig;
import dev.daymor.ultimanexus.jvm.processor.java.jpa.IdStrategyConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for the JPA L2 cache hooks on
 * {@link HibernateEntityGenerationExtension} —
 * {@code @org.hibernate.annotations.Cache},
 * {@code @NaturalIdCache}, and per-collection
 * {@code @Cache} emission driven by {@code @Cached}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@ExtendWith(MockitoExtension.class)
class HibernateCacheEmissionTest {

    /** Source package. */
    private static final String PACKAGE_NAME = "com.example";

    /** Source type simple name. */
    private static final String SOURCE_SIMPLE = "Company";

    /** Source type. */
    private static final ClassName SOURCE_TYPE = ClassName.get(PACKAGE_NAME, SOURCE_SIMPLE);

    /** Generated entity simple name. */
    private static final String ENTITY_SIMPLE = "CompanyEntity";

    /** UUID type. */
    private static final TypeName UUID_TYPE = TypeName.get(UUID.class);

    /** Processor name. */
    private static final String PROCESSOR_NAME
        = "dev.daymor.ultimanexus.jvm.processor.java.jpa.JpaGenerateEntityProcessor";

    /** Excluded packages. */
    private static final Set<String> EXCLUDED_PACKAGES = Set.of("lombok");

    /** Default table. */
    private static final String TABLE_NAME = "company";

    /** Inheritance NONE. */
    private static final String INHERITANCE_NONE = "NONE";

    /** Discriminator default. */
    private static final String DEFAULT_DTYPE = "dtype";

    /** Hibernate {@code @Cache} annotation FQN — asserted on emitted classes. */
    private static final String CACHE_ANNOTATION_FQN = "org.hibernate.annotations.Cache";

    /** Hibernate {@code @NaturalIdCache} annotation FQN. */
    private static final String NATURAL_ID_CACHE_FQN = "org.hibernate.annotations.NaturalIdCache";

    /** Concurrency strategy enum FQN. */
    private static final String STRATEGY_ENUM_FQN = "org.hibernate.annotations.CacheConcurrencyStrategy";

    /** Shared prefix for usage-attribute assertions. */
    private static final String USAGE_PREFIX = "usage = " + STRATEGY_ENUM_FQN + '.';

    /** Field name for the collection relationship under test. */
    private static final String DEPARTMENTS_FIELD = "departments";

    /** Field name for the scalar relationship under test. */
    private static final String PARENT_FIELD = "parent";

    /** Single business-key field name shared by the natural-id tests. */
    private static final String BUSINESS_KEY_FIELD = "code";

    /** Extension under test — instantiated fresh per test class. */
    private final HibernateEntityGenerationExtension extension = new HibernateEntityGenerationExtension();

    @Test
    void shouldEmitNothingWhenCachedAbsent() {

        // Arrange
        final EntityGeneratorConfig config = configFor(CachedConfig.disabled(), false, false, BusinessKeyConfig.EMPTY);
        final TypeSpec.Builder typeBuilder = TypeSpec.classBuilder(ENTITY_SIMPLE);

        // Act
        extension.contributeClassAnnotations(typeBuilder, new EntityGenerationContext(config));

        // Assert
        final String code = typeBuilder.build().toString();
        assertThat(code).doesNotContain(CACHE_ANNOTATION_FQN).doesNotContain(NATURAL_ID_CACHE_FQN);
    }

    @Test
    void shouldEmitCacheWithNonstrictReadWriteForBareMutableEntity() {

        // Arrange
        final EntityGeneratorConfig config = configFor(enabledCached(), false, false, BusinessKeyConfig.EMPTY);
        final TypeSpec.Builder typeBuilder = TypeSpec.classBuilder(ENTITY_SIMPLE);

        // Act
        extension.contributeClassAnnotations(typeBuilder, new EntityGenerationContext(config));

        // Assert
        final String code = typeBuilder.build().toString();
        assertThat(code).contains(CACHE_ANNOTATION_FQN)
            .contains(USAGE_PREFIX + "NONSTRICT_READ_WRITE")
            .contains("region = \"company\"");
    }

    @Test
    void shouldEmitReadOnlyWhenImmutable() {

        // Arrange
        final EntityGeneratorConfig config = configFor(enabledCached(), true, false, BusinessKeyConfig.EMPTY);
        final TypeSpec.Builder typeBuilder = TypeSpec.classBuilder(ENTITY_SIMPLE);

        // Act
        extension.contributeClassAnnotations(typeBuilder, new EntityGenerationContext(config));

        // Assert
        final String code = typeBuilder.build().toString();
        assertThat(code).contains(USAGE_PREFIX + "READ_ONLY");
    }

    @Test
    void shouldEmitReadWriteWhenVersioned() {

        // Arrange
        final EntityGeneratorConfig config = configFor(enabledCached(), false, true, BusinessKeyConfig.EMPTY);
        final TypeSpec.Builder typeBuilder = TypeSpec.classBuilder(ENTITY_SIMPLE);

        // Act
        extension.contributeClassAnnotations(typeBuilder, new EntityGenerationContext(config));

        // Assert
        final String code = typeBuilder.build().toString();
        assertThat(code).contains(USAGE_PREFIX + "READ_WRITE");
    }

    @Test
    void shouldHonourCustomRegionPrefix() {

        // Arrange
        final CachedConfig cached = new CachedConfig(true, "", "tenant-companies", true, true,
            CacheOperationsConfig.all(), CachedBehaviour.defaults());
        final EntityGeneratorConfig config = configFor(cached, false, false, BusinessKeyConfig.EMPTY);
        final TypeSpec.Builder typeBuilder = TypeSpec.classBuilder(ENTITY_SIMPLE);

        // Act
        extension.contributeClassAnnotations(typeBuilder, new EntityGenerationContext(config));

        // Assert
        final String code = typeBuilder.build().toString();
        assertThat(code).contains("region = \"tenant-companies\"");
    }

    @Test
    void shouldSnakeCaseMultiWordEntityName() {

        // Arrange — use OrderLine source type, expect order_line region
        final ClassName multiWordSource = ClassName.get(PACKAGE_NAME, "OrderLine");
        final EntityGeneratorConfig config
            = configFor(enabledCached(), false, false, BusinessKeyConfig.EMPTY, multiWordSource);
        final TypeSpec.Builder typeBuilder = TypeSpec.classBuilder("OrderLineEntity");

        // Act
        extension.contributeClassAnnotations(typeBuilder, new EntityGenerationContext(config));

        // Assert
        final String code = typeBuilder.build().toString();
        assertThat(code).contains("region = \"order_line\"");
    }

    @Test
    void shouldSuppressJpaTierWhenJpaOff() {

        // Arrange
        final CachedConfig cached
            = new CachedConfig(true, "", "", false, true, CacheOperationsConfig.all(), CachedBehaviour.defaults());
        final EntityGeneratorConfig config = configFor(cached, false, false, BusinessKeyConfig.EMPTY);
        final TypeSpec.Builder typeBuilder = TypeSpec.classBuilder(ENTITY_SIMPLE);

        // Act
        extension.contributeClassAnnotations(typeBuilder, new EntityGenerationContext(config));

        // Assert
        final String code = typeBuilder.build().toString();
        assertThat(code).doesNotContain(CACHE_ANNOTATION_FQN);
    }

    @Test
    void shouldEmitNaturalIdCacheWithoutRegionWhenJpaTierOff() {

        // Arrange
        final CachedConfig cached
            = new CachedConfig(true, "", "", false, true, CacheOperationsConfig.all(), CachedBehaviour.defaults());
        final BusinessKeyConfig businessKeys = new BusinessKeyConfig(List.of(BUSINESS_KEY_FIELD), true);
        final EntityGeneratorConfig config = configFor(cached, false, false, businessKeys);
        final TypeSpec.Builder typeBuilder = TypeSpec.classBuilder(ENTITY_SIMPLE);

        // Act
        extension.contributeClassAnnotations(typeBuilder, new EntityGenerationContext(config));

        // Assert
        final String code = typeBuilder.build().toString();
        assertThat(code).contains(NATURAL_ID_CACHE_FQN).doesNotContain("region = ");
    }

    @Test
    void shouldEmitNaturalIdCacheWithRegionSuffixWhenJpaTierOn() {

        // Arrange
        final BusinessKeyConfig businessKeys = new BusinessKeyConfig(List.of(BUSINESS_KEY_FIELD), true);
        final EntityGeneratorConfig config = configFor(enabledCached(), false, false, businessKeys);
        final TypeSpec.Builder typeBuilder = TypeSpec.classBuilder(ENTITY_SIMPLE);

        // Act
        extension.contributeClassAnnotations(typeBuilder, new EntityGenerationContext(config));

        // Assert
        final String code = typeBuilder.build().toString();
        assertThat(code).contains(NATURAL_ID_CACHE_FQN).contains("region = \"company##NaturalId\"");
    }

    @Test
    void shouldEmitCacheOnCollectionRelationshipWhenJpaTierOn() {

        // Arrange
        final EntityGeneratorConfig config = configFor(enabledCached(), false, false, BusinessKeyConfig.EMPTY);
        final FieldSpec.Builder fieldBuilder
            = FieldSpec.builder(parameterizedSet(SOURCE_TYPE), DEPARTMENTS_FIELD, Modifier.PRIVATE);
        final PropertyDescriptor property = oneToManyProperty();

        // Act
        extension.contributeRelationshipField(fieldBuilder, property, new EntityGenerationContext(config));

        // Assert
        final String code = fieldBuilder.build().toString();
        assertThat(code).contains(CACHE_ANNOTATION_FQN).contains("region = \"company.departments\"");
    }

    @Test
    void shouldNotEmitCacheOnScalarRelationship() {

        // Arrange — many-to-one is NOT a collection
        final EntityGeneratorConfig config = configFor(enabledCached(), false, false, BusinessKeyConfig.EMPTY);
        final FieldSpec.Builder fieldBuilder = FieldSpec.builder(SOURCE_TYPE, PARENT_FIELD, Modifier.PRIVATE);
        final PropertyDescriptor property
            = new PropertyDescriptor(PARENT_FIELD, SOURCE_TYPE, List.of(), false, false, false,
                RelationshipDescriptor.simple(RelationshipDescriptor.Type.MANY_TO_ONE, SOURCE_TYPE, SOURCE_TYPE, ""));

        // Act
        extension.contributeRelationshipField(fieldBuilder, property, new EntityGenerationContext(config));

        // Assert
        final String code = fieldBuilder.build().toString();
        assertThat(code).doesNotContain(CACHE_ANNOTATION_FQN);
    }

    @Test
    void shouldNotEmitCollectionCacheWhenCachedDisabled() {

        // Arrange
        final EntityGeneratorConfig config = configFor(CachedConfig.disabled(), false, false, BusinessKeyConfig.EMPTY);
        final FieldSpec.Builder fieldBuilder
            = FieldSpec.builder(parameterizedSet(SOURCE_TYPE), DEPARTMENTS_FIELD, Modifier.PRIVATE);
        final PropertyDescriptor property = oneToManyProperty();

        // Act
        extension.contributeRelationshipField(fieldBuilder, property, new EntityGenerationContext(config));

        // Assert
        final String code = fieldBuilder.build().toString();
        assertThat(code).doesNotContain(CACHE_ANNOTATION_FQN);
    }

    private static CachedConfig enabledCached() {

        return new CachedConfig(true, "", "", true, true, CacheOperationsConfig.all(), CachedBehaviour.defaults());
    }

    private static PropertyDescriptor oneToManyProperty() {

        return new PropertyDescriptor(DEPARTMENTS_FIELD, parameterizedSet(SOURCE_TYPE), List.of(), false, false, false,
            RelationshipDescriptor.simple(RelationshipDescriptor.Type.ONE_TO_MANY, SOURCE_TYPE, SOURCE_TYPE, ""));
    }

    private static ParameterizedTypeName parameterizedSet(final ClassName element) {

        return ParameterizedTypeName.get(ClassName.get(Set.class), element);
    }

    private EntityGeneratorConfig configFor(
        final CachedConfig cached, final boolean immutable, final boolean versioned,
        final BusinessKeyConfig businessKeys) {

        return configFor(cached, immutable, versioned, businessKeys, SOURCE_TYPE);
    }

    private EntityGeneratorConfig configFor(
        final CachedConfig cached, final boolean immutable, final boolean versioned,
        final BusinessKeyConfig businessKeys, final ClassName sourceType) {

        final PersistenceConfig persistence;

        if (immutable) {

            persistence = new PersistenceConfig(true, false, false, List.of(), List.of(), false);
        } else {

            persistence = PersistenceConfig.EMPTY;
        }
        final PersistenceFlags flags = PersistenceFlags.of(versioned, false, false);
        final AutoDetections detections
            = new AutoDetections(SchemaConfig.EMPTY, businessKeys, Map.of(), Map.of(), persistence, cached);
        return EntityGeneratorConfig.builder()
            .naming(PACKAGE_NAME, sourceType.simpleName() + "Entity", sourceType, SourceKind.RECORD, TABLE_NAME)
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
