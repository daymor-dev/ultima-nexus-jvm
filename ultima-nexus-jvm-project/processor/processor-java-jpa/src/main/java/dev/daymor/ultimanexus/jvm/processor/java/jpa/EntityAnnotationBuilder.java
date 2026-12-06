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

package dev.daymor.ultimanexus.jvm.processor.java.jpa;

import java.util.ArrayList;
import java.util.List;

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.FieldSpec;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.TypeName;
import com.squareup.javapoet.TypeSpec;

import dev.daymor.ultimanexus.jvm.processor.common.PersistenceConfig;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.ProcessorClassNames;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.SqlIdentifiers;
import dev.daymor.ultimanexus.jvm.processor.common.schema.SchemaConfig;

/**
 * Builds class-level JPA annotations and special fields (version,
 * auditing) for generated entity classes.
 *
 * <p>
 * This builder handles {@code @Entity}, {@code @Table},
 * {@code @Inheritance}, {@code @DiscriminatorColumn},
 * {@code @DiscriminatorValue}, {@code @MappedSuperclass},
 * {@code @EntityListeners}, {@code @SecondaryTable}, and the
 * {@code @Version} / auditing fields and their getters. Vendor
 * extensions (for example, {@code HibernateEntityGenerationExtension})
 * append vendor-specific class-level annotations via the SPI. It
 * follows the same package-private utility pattern as
 * {@link IdFieldBuilder}, {@link ScalarFieldBuilder}, and
 * {@link RelationshipFieldBuilder}.
 * </p>
 *
 * {@snippet :
 *
 * EntityAnnotationBuilder.addClassAnnotations(builder, config, extraListeners);
 * EntityAnnotationBuilder.addSpecialFields(builder, config);
 * EntityAnnotationBuilder.addSpecialGetters(builder, config);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class EntityAnnotationBuilder {

    /** The JPA persistence package name. */
    private static final String JAKARTA_PERSISTENCE = "jakarta.persistence";

    /** The {@code @Entity} annotation. */
    private static final ClassName JPA_ENTITY = ClassName.get(JAKARTA_PERSISTENCE, "Entity");

    /** The {@code @Table} annotation. */
    private static final ClassName JPA_TABLE = ClassName.get(JAKARTA_PERSISTENCE, "Table");

    /** The JPA {@code @Index} annotation (for table metadata). */
    private static final ClassName JPA_INDEX = ClassName.get(JAKARTA_PERSISTENCE, "Index");

    /** The JPA {@code @UniqueConstraint} annotation. */
    private static final ClassName JPA_UNIQUE_CONSTRAINT = ClassName.get(JAKARTA_PERSISTENCE, "UniqueConstraint");

    /** The JPA {@code @CheckConstraint} annotation (JPA 3.2). */
    private static final ClassName JPA_CHECK_CONSTRAINT = ClassName.get(JAKARTA_PERSISTENCE, "CheckConstraint");

    /** The {@code @Version} annotation. */
    private static final ClassName JPA_VERSION = ClassName.get(JAKARTA_PERSISTENCE, "Version");

    /** The {@code @EntityListeners} annotation. */
    private static final ClassName JPA_ENTITY_LISTENERS = ClassName.get(JAKARTA_PERSISTENCE, "EntityListeners");

    /** The {@code @Inheritance} annotation. */
    private static final ClassName JPA_INHERITANCE = ClassName.get(JAKARTA_PERSISTENCE, "Inheritance");

    /** The {@code InheritanceType} enum. */
    private static final ClassName JPA_INHERITANCE_TYPE = ClassName.get(JAKARTA_PERSISTENCE, "InheritanceType");

    /** The {@code @DiscriminatorColumn} annotation. */
    private static final ClassName JPA_DISCRIMINATOR_COLUMN = ClassName.get(JAKARTA_PERSISTENCE, "DiscriminatorColumn");

    /** The {@code @DiscriminatorValue} annotation. */
    private static final ClassName JPA_DISCRIMINATOR_VALUE = ClassName.get(JAKARTA_PERSISTENCE, "DiscriminatorValue");

    /** The {@code @MappedSuperclass} annotation. */
    private static final ClassName JPA_MAPPED_SUPERCLASS = ClassName.get(JAKARTA_PERSISTENCE, "MappedSuperclass");

    /** The {@code @SecondaryTable} annotation. */
    private static final ClassName JPA_SECONDARY_TABLE = ClassName.get(JAKARTA_PERSISTENCE, "SecondaryTable");

    /** The {@code @PrimaryKeyJoinColumn} annotation. */
    private static final ClassName JPA_PK_JOIN_COLUMN = ClassName.get(JAKARTA_PERSISTENCE, "PrimaryKeyJoinColumn");

    /** The inheritance strategy for no inheritance. */
    private static final String INHERITANCE_NONE = "NONE";

    /** The inheritance strategy for mapped superclass. */
    private static final String INHERITANCE_MAPPED_SUPERCLASS = "MAPPED_SUPERCLASS";

    /** The version field name. */
    private static final String VERSION_FIELD_NAME = "version";

    /** The annotation member {@code "value"}. */
    private static final String VALUE_MEMBER = "value";

    /** The annotation member {@code "name"}. */
    private static final String NAME_MEMBER = "name";

    /** The annotation member {@code "indexes"}. */
    private static final String INDEXES_MEMBER = "indexes";

    /** The JavaPoet type+literal format. */
    private static final String TYPE_LITERAL_FORMAT = "$T.$L";

    /** The JavaPoet {@code Class.class} reference format. */
    private static final String TYPE_CLASS_LITERAL_FORMAT = "$T.class";

    /** The JavaPoet return statement pattern. */
    private static final String RETURN_STATEMENT = "return $L";

    private EntityAnnotationBuilder() {}

    /**
     * Adds class-level JPA annotations for a standalone (non-child)
     * entity.
     *
     * <p>
     * Handles {@code @Entity}, {@code @Table}, {@code @Generated},
     * {@code @Inheritance}, {@code @DiscriminatorColumn},
     * {@code @DiscriminatorValue}, {@code @EntityListeners}, and
     * {@code @SecondaryTable} based on the provided configuration.
     * Entity listeners contributed by SPI extensions (for example the
     * Spring Data auditing extension's {@code AuditingEntityListener})
     * are merged into the {@code @EntityListeners} annotation after
     * any user-declared listeners.
     * </p>
     *
     * {@snippet :
     *
     * EntityAnnotationBuilder.addClassAnnotations(builder, config, extraListeners);
     * }
     *
     * @param builder        the type spec builder
     * @param config         the entity generator configuration
     * @param extraListeners SPI-contributed entity-listener class
     *                       names to append to {@code @EntityListeners}
     */
    public static void addClassAnnotations(
        final TypeSpec.Builder builder, final EntityGeneratorConfig config, final List<ClassName> extraListeners) {

        final String strategy = config.inheritanceStrategy();
        final boolean isMappedSuperclass = INHERITANCE_MAPPED_SUPERCLASS.equals(strategy);

        if (isMappedSuperclass) {

            builder.addAnnotation(JPA_MAPPED_SUPERCLASS);
        } else {

            builder.addAnnotation(JPA_ENTITY);
            builder.addAnnotation(buildTableAnnotation(config));
        }

        builder.addAnnotation(AnnotationSpec.builder(ProcessorClassNames.GENERATED)
            .addMember(VALUE_MEMBER, "$S", config.processorCanonicalName())
            .build());

        if (!INHERITANCE_NONE.equals(strategy) && !isMappedSuperclass) {

            builder.addAnnotation(AnnotationSpec.builder(JPA_INHERITANCE)
                .addMember("strategy", TYPE_LITERAL_FORMAT, JPA_INHERITANCE_TYPE, strategy)
                .build());
            builder.addAnnotation(AnnotationSpec.builder(JPA_DISCRIMINATOR_COLUMN)
                .addMember(NAME_MEMBER, "$S", config.discriminatorColumn())
                .build());
        }

        if (!config.discriminatorValue().isEmpty()) {

            builder.addAnnotation(AnnotationSpec.builder(JPA_DISCRIMINATOR_VALUE)
                .addMember(VALUE_MEMBER, "$S", config.discriminatorValue())
                .build());
        }

        addEntityListenersAnnotation(builder, config, extraListeners);
        addSecondaryTableAnnotationsFromConfig(builder, config);
    }

    private static void addEntityListenersAnnotation(
        final TypeSpec.Builder builder, final EntityGeneratorConfig config, final List<ClassName> extraListeners) {

        final PersistenceConfig persistenceConfig = config.persistenceConfig();
        final List<String> userListeners;

        if (persistenceConfig == null) {

            userListeners = List.of();
        } else {

            userListeners = persistenceConfig.listeners();
        }

        if (userListeners.isEmpty() && extraListeners.isEmpty()) {

            return;
        }

        final AnnotationSpec.Builder listenersBuilder = AnnotationSpec.builder(JPA_ENTITY_LISTENERS);

        for (final String listenerFqn: userListeners) {

            listenersBuilder.addMember(VALUE_MEMBER, TYPE_CLASS_LITERAL_FORMAT, ClassName.bestGuess(listenerFqn));
        }

        for (final ClassName listener: extraListeners) {

            listenersBuilder.addMember(VALUE_MEMBER, TYPE_CLASS_LITERAL_FORMAT, listener);
        }
        builder.addAnnotation(listenersBuilder.build());
    }

    private static void addSecondaryTableAnnotationsFromConfig(
        final TypeSpec.Builder builder, final EntityGeneratorConfig config) {

        final PersistenceConfig persistenceConfig = config.persistenceConfig();

        if (persistenceConfig == null || persistenceConfig.isEmpty()) {

            return;
        }
        addSecondaryTableAnnotations(builder, persistenceConfig);
    }

    private static
        void addSecondaryTableAnnotations(final TypeSpec.Builder builder, final PersistenceConfig persistenceConfig) {

        for (final PersistenceConfig.SecondaryTableDefinition definition: persistenceConfig.secondaryTables()) {

            builder.addAnnotation(buildSecondaryTableAnnotation(definition));
        }
    }

    private static
        AnnotationSpec buildSecondaryTableAnnotation(final PersistenceConfig.SecondaryTableDefinition definition) {

        final AnnotationSpec.Builder annotation
            = AnnotationSpec.builder(JPA_SECONDARY_TABLE).addMember(NAME_MEMBER, "$S", definition.name());

        if (!definition.pkJoinColumn().isEmpty()) {

            annotation.addMember("pkJoinColumns", "$L",
                AnnotationSpec.builder(JPA_PK_JOIN_COLUMN)
                    .addMember(NAME_MEMBER, "$S", definition.pkJoinColumn())
                    .build());
        }
        return annotation.build();
    }

    /**
     * Adds class-level JPA annotations for a child entity in an
     * inheritance hierarchy.
     *
     * {@snippet :
     *
     * EntityAnnotationBuilder.addChildClassAnnotations(builder, config);
     * }
     *
     * @param builder the type spec builder
     * @param config  the entity generator configuration
     */
    public static void addChildClassAnnotations(final TypeSpec.Builder builder, final EntityGeneratorConfig config) {

        builder.addAnnotation(JPA_ENTITY);

        final String parentStrategy = config.parentInheritanceStrategy();
        final boolean needsTable = !INHERITANCE_NONE.equals(parentStrategy) && !"SINGLE_TABLE".equals(parentStrategy);

        if (needsTable) {

            builder.addAnnotation(AnnotationSpec.builder(JPA_TABLE)
                .addMember(NAME_MEMBER, "$S", SqlIdentifiers.quoteForJpa(config.tableName()))
                .build());
        }

        builder.addAnnotation(AnnotationSpec.builder(ProcessorClassNames.GENERATED)
            .addMember(VALUE_MEMBER, "$S", config.processorCanonicalName())
            .build());

        if (!config.discriminatorValue().isEmpty()) {

            builder.addAnnotation(AnnotationSpec.builder(JPA_DISCRIMINATOR_VALUE)
                .addMember(VALUE_MEMBER, "$S", config.discriminatorValue())
                .build());
        }
    }

    /**
     * Adds the {@code @Version} field and any full-text-search field
     * to the entity builder. Extension-contributed special fields
     * (for example Spring Data auditing timestamps) flow in through
     * the SPI via
     * {@link dev.daymor.ultimanexus.jvm.processor.common.spi.EntityGenerationExtension#contributeSpecialFields}
     * rather than through this method.
     *
     * {@snippet :
     *
     * EntityAnnotationBuilder.addSpecialFields(builder, config);
     * }
     *
     * @param builder the type spec builder
     * @param config  the entity generator configuration
     */
    public static void addSpecialFields(final TypeSpec.Builder builder, final EntityGeneratorConfig config) {

        if (config.versioned()) {

            builder.addField(FieldSpec.builder(Long.class, VERSION_FIELD_NAME, Modifier.PRIVATE)
                .addAnnotation(JPA_VERSION)
                .addAnnotation(ProcessorClassNames.NULLABLE)
                .build());
        }
        final SchemaConfig schema = config.schemaConfig();

        if (schema != null) {

            FullTextSearchGenerator.addField(builder, schema.fullTextSearch());
        }
    }

    /**
     * Adds the {@code getVersion} method and any full-text-search
     * getter to the entity builder. Extension-contributed getters
     * (for example Spring Data auditing accessors) flow in through
     * the SPI.
     *
     * {@snippet :
     *
     * EntityAnnotationBuilder.addSpecialGetters(builder, config);
     * }
     *
     * @param builder the type spec builder
     * @param config  the entity generator configuration
     */
    public static void addSpecialGetters(final TypeSpec.Builder builder, final EntityGeneratorConfig config) {

        if (config.versioned()) {

            builder.addMethod(MethodSpec.methodBuilder("getVersion")
                .addAnnotation(ProcessorClassNames.NULLABLE)
                .addModifiers(Modifier.PUBLIC)
                .returns(Long.class)
                .addStatement(RETURN_STATEMENT, VERSION_FIELD_NAME)
                .build());
        }
        final SchemaConfig schema = config.schemaConfig();

        if (schema != null && !schema.fullTextSearch().isEmpty()) {

            FullTextSearchGenerator.addGetter(builder);
        }
    }

    /**
     * Builds the list of properties for the entity builder,
     * appending the {@code @Version} property when applicable and
     * any extension-contributed special-field properties
     * (for example Spring Data auditing timestamps) from
     * {@code extraProperties}.
     *
     * {@snippet :
     *
     * List<PropertyDescriptor> builderProps
     *     = EntityAnnotationBuilder.buildBuilderProperties(entityProps, config, extraProperties);
     * }
     *
     * @param  entityProps     the entity properties
     * @param  config          the entity generator configuration
     * @param  extraProperties SPI-contributed extra properties to
     *                         append (never {@code null})
     * @return                 the properties including special fields
     */
    public static List<PropertyDescriptor> buildBuilderProperties(
        final List<PropertyDescriptor> entityProps, final EntityGeneratorConfig config,
        final List<PropertyDescriptor> extraProperties) {

        if (!config.versioned() && extraProperties.isEmpty()) {

            return entityProps;
        }

        final List<PropertyDescriptor> combined = new ArrayList<>(entityProps);

        if (config.versioned()) {

            final AnnotationSpec nullableSpec = AnnotationSpec.builder(ProcessorClassNames.NULLABLE).build();
            combined.add(new PropertyDescriptor(VERSION_FIELD_NAME, TypeName.get(Long.class), List.of(nullableSpec),
                false, false, false, null));
        }
        combined.addAll(extraProperties);
        return List.copyOf(combined);
    }

    private static AnnotationSpec buildTableAnnotation(final EntityGeneratorConfig config) {

        final AnnotationSpec.Builder tableBuilder = AnnotationSpec.builder(JPA_TABLE)
            .addMember(NAME_MEMBER, "$S", SqlIdentifiers.quoteForJpa(config.tableName()));
        final SchemaConfig schema = config.schemaConfig();

        if (schema != null) {

            for (final SchemaConfig.IndexDefinition index: schema.indexes()) {

                tableBuilder.addMember(INDEXES_MEMBER, "$L",
                    buildIndexAnnotation(index, TenantUniqueness.indexColumns(config.tenantScope(), index)));
            }
        }

        for (final SchemaConfig.UniqueConstraintDefinition constraint: TenantUniqueness
            .tableConstraints(config.tenantScope(), schema, config.businessKeyConfig(), config.properties())) {

            tableBuilder.addMember("uniqueConstraints", "$L", buildUniqueConstraintAnnotation(constraint));
        }

        if (schema != null) {

            for (final SchemaConfig.CheckConstraintDefinition check: schema.tableChecks()) {

                tableBuilder.addMember("check", "$L", buildCheckConstraintAnnotation(check));
            }
        }
        return tableBuilder.build();
    }

    /**
     * Builds a {@code @CheckConstraint} annotation spec.
     *
     * <p>
     * Package-private so property field builders can apply
     * column-level checks.
     * </p>
     *
     * @param  check the check constraint definition
     * @return       the {@code @CheckConstraint} annotation spec
     */
    public static AnnotationSpec buildCheckConstraintAnnotation(final SchemaConfig.CheckConstraintDefinition check) {

        final AnnotationSpec.Builder builder = AnnotationSpec.builder(JPA_CHECK_CONSTRAINT);

        if (!check.name().isEmpty()) {

            builder.addMember(NAME_MEMBER, "$S", check.name());
        }
        builder.addMember("constraint", "$S", check.expression());
        return builder.build();
    }

    private static
        AnnotationSpec buildIndexAnnotation(final SchemaConfig.IndexDefinition index, final List<String> columns) {

        final AnnotationSpec.Builder builder = AnnotationSpec.builder(JPA_INDEX);

        if (!index.name().isEmpty()) {

            builder.addMember(NAME_MEMBER, "$S", index.name());
        }
        builder.addMember("columnList", "$S", String.join(", ", columns));

        if (index.unique()) {

            builder.addMember("unique", "$L", true);
        }
        return builder.build();
    }

    private static
        AnnotationSpec buildUniqueConstraintAnnotation(final SchemaConfig.UniqueConstraintDefinition constraint) {

        final AnnotationSpec.Builder builder = AnnotationSpec.builder(JPA_UNIQUE_CONSTRAINT);

        if (!constraint.name().isEmpty()) {

            builder.addMember(NAME_MEMBER, "$S", constraint.name());
        }

        for (final String column: constraint.columns()) {

            builder.addMember("columnNames", "$S", column);
        }
        return builder.build();
    }
}
