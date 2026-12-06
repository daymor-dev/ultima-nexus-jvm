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

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.FieldSpec;
import com.squareup.javapoet.TypeSpec;

import dev.daymor.ultimanexus.jvm.processor.common.PersistenceConfig;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.NamingConventions;
import dev.daymor.ultimanexus.jvm.processor.common.schema.BusinessKeyConfig;
import dev.daymor.ultimanexus.jvm.processor.java.jpa.EntityGeneratorConfig;

/**
 * Emits Hibernate second-level-cache annotations ({@code @Cache} /
 * {@code @NaturalIdCache}) on a generated entity and its cached
 * collection fields.
 *
 * <p>
 * The concurrency strategy follows the entity's mutability:
 * {@code READ_ONLY} for {@code @Immutable} entities, {@code READ_WRITE}
 * for versioned mutable entities, and {@code NONSTRICT_READ_WRITE}
 * otherwise. The region prefix is the user-supplied prefix when set,
 * else the snake-cased source-type name.
 * </p>
 *
 * {@snippet :
 *
 * HibernateCacheContributor.contributeClassCache(typeBuilder, config);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class HibernateCacheContributor {

    /** The Hibernate annotations package. */
    private static final String HIBERNATE_ANNOTATIONS = "org.hibernate.annotations";

    /** Hibernate's {@code @Cache} annotation. */
    private static final ClassName CACHE = ClassName.get(HIBERNATE_ANNOTATIONS, "Cache");

    /** Hibernate's {@code CacheConcurrencyStrategy} enum. */
    private static final ClassName CACHE_CONCURRENCY_STRATEGY
        = ClassName.get(HIBERNATE_ANNOTATIONS, "CacheConcurrencyStrategy");

    /** Hibernate's {@code @NaturalIdCache} annotation. */
    private static final ClassName NATURAL_ID_CACHE = ClassName.get(HIBERNATE_ANNOTATIONS, "NaturalIdCache");

    /** JavaPoet type+literal format. */
    private static final String TYPE_LITERAL_FORMAT = "$T.$L";

    /** The {@code usage} member name on {@code @Cache}. */
    private static final String USAGE_MEMBER = "usage";

    /** The {@code region} member name on {@code @Cache} / {@code @NaturalIdCache}. */
    private static final String REGION_MEMBER = "region";

    /** {@code READ_ONLY} concurrency strategy literal (immutable entities). */
    private static final String STRATEGY_READ_ONLY = "READ_ONLY";

    /** {@code READ_WRITE} concurrency strategy literal (versioned mutable entities). */
    private static final String STRATEGY_READ_WRITE = "READ_WRITE";

    /** {@code NONSTRICT_READ_WRITE} concurrency strategy literal (non-versioned mutable entities). */
    private static final String STRATEGY_NONSTRICT_READ_WRITE = "NONSTRICT_READ_WRITE";

    /** Suffix Hibernate appends to a natural-id cache region. */
    private static final String NATURAL_ID_REGION_SUFFIX = "##NaturalId";

    private HibernateCacheContributor() {

        // Not instantiable
    }

    /**
     * Adds the entity-level {@code @Cache} annotation when the
     * {@code @Cached} configuration requests JPA cache annotations.
     *
     * @param typeBuilder the entity type builder
     * @param config      the entity generator config
     */
    static void contributeClassCache(final TypeSpec.Builder typeBuilder, final EntityGeneratorConfig config) {

        if (!config.cachedConfig().emitsJpaAnnotations()) {

            return;
        }
        typeBuilder.addAnnotation(AnnotationSpec.builder(CACHE)
            .addMember(USAGE_MEMBER, TYPE_LITERAL_FORMAT, CACHE_CONCURRENCY_STRATEGY,
                resolveConcurrencyStrategy(config))
            .addMember(REGION_MEMBER, "$S", resolveRegionPrefix(config))
            .build());
    }

    /**
     * Adds the {@code @NaturalIdCache} annotation when the entity has a
     * cached natural id.
     *
     * @param typeBuilder the entity type builder
     * @param config      the entity generator config
     */
    static void contributeNaturalIdCache(final TypeSpec.Builder typeBuilder, final EntityGeneratorConfig config) {

        final BusinessKeyConfig businessKeys = config.businessKeyConfig();

        if (businessKeys == null || !businessKeys.cached() || config.tenantScope().emitsDiscriminatorColumn()) {

            return;
        }
        final AnnotationSpec.Builder builder = AnnotationSpec.builder(NATURAL_ID_CACHE);

        if (config.cachedConfig().emitsJpaAnnotations()) {

            builder.addMember(REGION_MEMBER, "$S", resolveRegionPrefix(config) + NATURAL_ID_REGION_SUFFIX);
        }
        typeBuilder.addAnnotation(builder.build());
    }

    /**
     * Adds the per-collection {@code @Cache} annotation on a cached
     * collection field.
     *
     * @param fieldBuilder the field builder
     * @param fieldName    the collection field name (region suffix)
     * @param config       the entity generator config
     */
    static void contributeCollectionCache(
        final FieldSpec.Builder fieldBuilder, final String fieldName, final EntityGeneratorConfig config) {

        if (!config.cachedConfig().emitsJpaAnnotations()) {

            return;
        }
        fieldBuilder.addAnnotation(AnnotationSpec.builder(CACHE)
            .addMember(USAGE_MEMBER, TYPE_LITERAL_FORMAT, CACHE_CONCURRENCY_STRATEGY,
                resolveConcurrencyStrategy(config))
            .addMember(REGION_MEMBER, "$S", resolveRegionPrefix(config) + '.' + fieldName)
            .build());
    }

    private static String resolveConcurrencyStrategy(final EntityGeneratorConfig config) {

        final PersistenceConfig persistence = config.persistenceConfig();

        if (persistence != null && persistence.immutable()) {

            return STRATEGY_READ_ONLY;
        }

        if (config.versioned()) {

            return STRATEGY_READ_WRITE;
        }
        return STRATEGY_NONSTRICT_READ_WRITE;
    }

    private static String resolveRegionPrefix(final EntityGeneratorConfig config) {

        final String userPrefix = config.cachedConfig().regionPrefix();

        if (!userPrefix.isBlank()) {

            return userPrefix;
        }
        return NamingConventions.toSnakeCase(config.sourceTypeName().simpleName());
    }
}
