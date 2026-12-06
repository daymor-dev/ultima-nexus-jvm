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

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeName;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.InheritanceInfo;
import dev.daymor.ultimanexus.jvm.processor.common.ParentLink;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceConfig;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceFlags;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipCodegen;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipKind;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipMapping;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipPersistence;
import dev.daymor.ultimanexus.jvm.processor.common.SourceKind;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.AdapterPlan;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.NamingConventions;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.ProcessorClassNames;
import dev.daymor.ultimanexus.jvm.processor.common.schema.BusinessKeyConfig;
import dev.daymor.ultimanexus.jvm.processor.common.schema.SchemaConfig;

/**
 * Builds the entity shapes the schema-consistency tests generate a mapping
 * and a migration from: the metadata a compilation resolves for an entity and
 * the JPA detections its source yields.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class SchemaShapes {

    /** The package every shape is declared in. */
    static final String PACKAGE_NAME = "com.example";

    /** A UUID identifier. */
    static final ClassName UUID = ClassName.get("java.util", "UUID");

    /** A text attribute. */
    static final ClassName STRING = ClassName.get(String.class);

    /** A 64-bit integer identifier or attribute. */
    static final ClassName LONG = ClassName.get(Long.class);

    /** The enum the enumerated shapes store. */
    static final ClassName STATUS = ClassName.get(PACKAGE_NAME, "Status");

    /** The suffix of a generated entity. */
    private static final String ENTITY_SUFFIX = "Entity";

    /** The strategy of an entity outside any hierarchy. */
    private static final String NO_INHERITANCE = "NONE";

    /** The standalone inheritance of an entity outside any hierarchy. */
    private static final InheritanceInfo STANDALONE = new InheritanceInfo(NO_INHERITANCE, "", "");

    private SchemaShapes() {

        // Not instantiable
    }

    /**
     * An entity outside any hierarchy, persisted by JPA.
     *
     * @param  name       the source simple name.
     * @param  idType     the identifier type.
     * @param  properties the declared properties.
     * @return            the metadata.
     */
    static EntityMetadata entity(final String name, final TypeName idType, final List<PropertyDescriptor> properties) {

        return entity(name, idType, properties, PersistenceConfig.EMPTY, PersistenceFlags.NONE);
    }

    /**
     * An entity outside any hierarchy with persistence options.
     *
     * @param  name       the source simple name.
     * @param  idType     the identifier type.
     * @param  properties the declared properties.
     * @param  config     the persistence options.
     * @param  flags      the persistence flags.
     * @return            the metadata.
     */
    static EntityMetadata entity(
        final String name, final TypeName idType, final List<PropertyDescriptor> properties,
        final PersistenceConfig config, final PersistenceFlags flags) {

        return build(name, idType, properties, config, flags, STANDALONE, null);
    }

    /**
     * The root of an inheritance hierarchy.
     *
     * @param  name          the source simple name.
     * @param  strategy      the inheritance strategy.
     * @param  discriminator the discriminator column.
     * @param  properties    the declared properties.
     * @return               the metadata.
     */
    static EntityMetadata root(
        final String name, final String strategy, final String discriminator,
        final List<PropertyDescriptor> properties) {

        return build(name, UUID, properties, PersistenceConfig.EMPTY, PersistenceFlags.NONE,
            new InheritanceInfo(strategy, discriminator, name.toUpperCase(Locale.ROOT)), null);
    }

    /**
     * A subtype of an inheritance hierarchy.
     *
     * @param  name       the source simple name.
     * @param  parent     the root's metadata.
     * @param  properties the subtype's own properties.
     * @return            the metadata.
     */
    static EntityMetadata child(
        final String name, final EntityMetadata parent, final List<PropertyDescriptor> properties) {

        return build(name, UUID, properties, PersistenceConfig.EMPTY, PersistenceFlags.NONE,
            new InheritanceInfo(NO_INHERITANCE, "", name.toUpperCase(Locale.ROOT)),
            new ParentLink(parent.entityTypeName(), parent.inheritanceStrategy(), parent.properties()));
    }

    /**
     * A non-null property.
     *
     * @param  name        the field name.
     * @param  type        the field type.
     * @param  annotations the declared annotations.
     * @return             the property.
     */
    static PropertyDescriptor scalar(final String name, final TypeName type, final AnnotationSpec... annotations) {

        return new PropertyDescriptor(name, type, List.of(annotations), false, false, false, null);
    }

    /**
     * A non-null property stored by its enum constant's name.
     *
     * @param  name the field name.
     * @return      the property.
     */
    static PropertyDescriptor enumerated(final String name) {

        return new PropertyDescriptor(name, STATUS, List.of(), true, false, false, null);
    }

    /**
     * A property of a declared width.
     *
     * @param  name   the field name.
     * @param  length the {@code @Size(max)} it declares.
     * @return        the property.
     */
    static PropertyDescriptor sized(final String name, final int length) {

        return scalar(name, STRING,
            AnnotationSpec.builder(ClassName.get("jakarta.validation.constraints", "Size"))
                .addMember("max", "$L", length)
                .build());
    }

    /**
     * A property routed to a secondary table.
     *
     * @param  name  the field name.
     * @param  table the secondary table.
     * @return       the property.
     */
    static PropertyDescriptor inSecondaryTable(final String name, final String table) {

        return scalar(name, STRING,
            AnnotationSpec.builder(ProcessorClassNames.FRAMEWORK_IN_SECONDARY_TABLE)
                .addMember("value", "$S", table)
                .build());
    }

    /**
     * A relationship, owning when {@code mappedBy} is empty.
     *
     * @param  type     the cardinality.
     * @param  field    the field name.
     * @param  target   the target's source simple name.
     * @param  mappedBy the owning side's field, or empty on the owning side.
     * @return          the property, nullable as an inverse side is.
     */
    static PropertyDescriptor relationship(
        final RelationshipDescriptor.Type type, final String field, final String target, final String mappedBy) {

        final ClassName targetSource = ClassName.get(PACKAGE_NAME, target);
        final RelationshipDescriptor relationship = new RelationshipDescriptor(
            new RelationshipKind(type, ClassName.get(PACKAGE_NAME, target + ENTITY_SUFFIX), targetSource),
            new RelationshipMapping(!mappedBy.isEmpty(), mappedBy, field, false),
            new RelationshipPersistence(false, List.of(), "", false), RelationshipCodegen.NONE);
        final TypeName fieldType;

        if (relationship.isCollection()) {

            fieldType = ParameterizedTypeName.get(ClassName.get(Set.class), targetSource);
        } else {

            fieldType = targetSource;
        }
        final List<AnnotationSpec> nullable;

        if (mappedBy.isEmpty()) {

            nullable = List.of();
        } else {

            nullable = List.of(AnnotationSpec.builder(ProcessorClassNames.NULLABLE).build());
        }
        return new PropertyDescriptor(field, fieldType, nullable, false, false, false, relationship);
    }

    /**
     * The detections of an entity with no schema annotation.
     *
     * @return the detections.
     */
    static EntityJpaDetections plain() {

        return EntityJpaDetections.empty();
    }

    /**
     * The detections of an entity declaring its identifier strategy.
     *
     * @param  idStrategy the identifier strategy.
     * @return            the detections.
     */
    static EntityJpaDetections identifiedBy(final IdStrategyConfig idStrategy) {

        return new EntityJpaDetections(idStrategy, EntityJpaDetections.CompositeKeyInfo.NONE, SchemaConfig.EMPTY,
            BusinessKeyConfig.EMPTY, Map.of(), Map.of());
    }

    /**
     * The detections of an entity with collections, documents, or a full-text
     * index.
     *
     * @param  collections the element collections, by field.
     * @param  documents   the JSON columns, by field.
     * @param  schema      the schema options.
     * @return             the detections.
     */
    static EntityJpaDetections detected(
        final Map<String, ElementCollectionDescriptor> collections, final Map<String, JsonColumnDescriptor> documents,
        final SchemaConfig schema) {

        return new EntityJpaDetections(IdStrategyConfig.DEFAULT, EntityJpaDetections.CompositeKeyInfo.NONE, schema,
            BusinessKeyConfig.EMPTY, collections, documents);
    }

    /**
     * The detections of an entity keyed by a composite or strongly-typed key.
     *
     * @param  key the key.
     * @return     the detections.
     */
    static EntityJpaDetections keyedBy(final EntityJpaDetections.CompositeKeyInfo key) {

        return new EntityJpaDetections(IdStrategyConfig.DEFAULT, key, SchemaConfig.EMPTY, BusinessKeyConfig.EMPTY,
            Map.of(), Map.of());
    }

    /**
     * The name of an entity's table.
     *
     * @param  name the source simple name.
     * @return      the table.
     */
    static String tableOf(final String name) {

        return NamingConventions.toSnakeCase(name);
    }

    private static EntityMetadata build(
        final String name, final TypeName idType, final List<PropertyDescriptor> properties,
        final PersistenceConfig config, final PersistenceFlags flags, final InheritanceInfo inheritance,
        final @Nullable ParentLink parent) {

        return EntityMetadata.builder()
            .naming(PACKAGE_NAME, name, ClassName.get(PACKAGE_NAME, name),
                ClassName.get(PACKAGE_NAME, name + ENTITY_SUFFIX))
            .idTypeInfo(idType, idType.box())
            .api(CrudOperationSet.all(), '/' + tableOf(name))
            .persistence(tableOf(name), SourceKind.RECORD, flags, inheritance, config)
            .propertyCatalog(properties, List.of())
            .parent(parent)
            .adapterPlan(AdapterPlan.DEFAULT)
            .build();
    }
}
