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

package dev.daymor.ultimanexus.jvm.processor.common.schemadoc;

import java.util.List;
import java.util.Locale;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.TypeName;

import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.EmbeddableTypeInfo;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.InheritanceInfo;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceConfig;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceFlags;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.SourceKind;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.ProcessorClassNames;

/**
 * Shared {@link EntityMetadata} builders for the schema-documentation
 * factory and writer tests, centralising the naming / persistence
 * literals so each test focuses on behaviour.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class EntityMetadataFixtures {

    /** Test package name. */
    static final String PACKAGE_NAME = "com.example";

    /** Company entity simple name. */
    static final String COMPANY = "Company";

    /** Department entity simple name. */
    static final String DEPARTMENT = "Department";

    /** The {@code company} relationship field name. */
    static final String COMPANY_FIELD = "company";

    /** The {@code name} scalar field name. */
    static final String NAME_FIELD = "name";

    /** The discriminator column name the fixtures use. */
    private static final String DISCRIMINATOR = "dtype";

    /** The generated-entity class-name suffix. */
    private static final String ENTITY_SUFFIX = "Entity";

    /** The no-inheritance strategy constant. */
    private static final String NONE = "NONE";

    /** UUID type for entity ids. */
    private static final ClassName UUID_TYPE = ClassName.get("java.util", "UUID");

    /** Annotation list marking a field as nullable. */
    private static final List<AnnotationSpec> NULLABLE
        = List.of(AnnotationSpec.builder(ClassName.get("org.jspecify.annotations", "Nullable")).build());

    private EntityMetadataFixtures() {

        // Not instantiable
    }

    static EntityMetadata metadata(final String name, final List<PropertyDescriptor> props) {

        final String table = name.toLowerCase(Locale.ROOT) + 's';
        return EntityMetadata.builder()
            .naming(PACKAGE_NAME, name, ClassName.get(PACKAGE_NAME, name),
                ClassName.get(PACKAGE_NAME, name + ENTITY_SUFFIX))
            .idTypeInfo(UUID_TYPE, UUID_TYPE)
            .api(CrudOperationSet.all(), '/' + table)
            .persistence(table, SourceKind.RECORD, PersistenceFlags.NONE, new InheritanceInfo(NONE, DISCRIMINATOR, ""),
                PersistenceConfig.EMPTY)
            .propertyCatalog(props, List.of())
            .build();
    }

    /**
     * Metadata whose entity holds one embedded value object.
     *
     * @param  name    The entity's simple name.
     * @param  props   The entity's properties, including the embedded member.
     * @param  grouped The embedded value objects the entity holds.
     * @return         The metadata.
     */
    static EntityMetadata metadataWithEmbeddables(
        final String name, final List<PropertyDescriptor> props, final List<EmbeddableTypeInfo> grouped) {

        final String table = name.toLowerCase(Locale.ROOT) + 's';
        return EntityMetadata.builder()
            .naming(PACKAGE_NAME, name, ClassName.get(PACKAGE_NAME, name),
                ClassName.get(PACKAGE_NAME, name + ENTITY_SUFFIX))
            .idTypeInfo(UUID_TYPE, UUID_TYPE)
            .api(CrudOperationSet.all(), '/' + table)
            .persistence(table, SourceKind.RECORD, PersistenceFlags.NONE, new InheritanceInfo(NONE, DISCRIMINATOR, ""),
                PersistenceConfig.EMPTY)
            .propertyCatalog(props, grouped)
            .build();
    }

    static EntityMetadata metadataWithUniqueConstraints(
        final String name, final List<PropertyDescriptor> props,
        final List<PersistenceConfig.UniqueConstraintDefinition> constraints) {

        return metadataWithUniqueConstraints(name, props, constraints, PersistenceFlags.NONE);
    }

    static EntityMetadata metadataWithUniqueConstraints(
        final String name, final List<PropertyDescriptor> props,
        final List<PersistenceConfig.UniqueConstraintDefinition> constraints, final PersistenceFlags flags) {

        final String table = name.toLowerCase(Locale.ROOT) + 's';
        return EntityMetadata.builder()
            .naming(PACKAGE_NAME, name, ClassName.get(PACKAGE_NAME, name),
                ClassName.get(PACKAGE_NAME, name + ENTITY_SUFFIX))
            .idTypeInfo(UUID_TYPE, UUID_TYPE)
            .api(CrudOperationSet.all(), '/' + table)
            .persistence(table, SourceKind.RECORD, flags, new InheritanceInfo(NONE, DISCRIMINATOR, ""),
                PersistenceConfig.EMPTY.withUniqueConstraints(constraints))
            .propertyCatalog(props, List.of())
            .build();
    }

    /**
     * Metadata whose entity declares the given indexes.
     *
     * @param  name    The entity's simple name.
     * @param  props   The entity's properties.
     * @param  indexes The declared indexes.
     * @param  flags   The entity's persistence flags.
     * @return         The metadata.
     */
    static EntityMetadata metadataWithIndexes(
        final String name, final List<PropertyDescriptor> props, final List<PersistenceConfig.IndexDefinition> indexes,
        final PersistenceFlags flags) {

        final String table = name.toLowerCase(Locale.ROOT) + 's';
        return EntityMetadata.builder()
            .naming(PACKAGE_NAME, name, ClassName.get(PACKAGE_NAME, name),
                ClassName.get(PACKAGE_NAME, name + ENTITY_SUFFIX))
            .idTypeInfo(UUID_TYPE, UUID_TYPE)
            .api(CrudOperationSet.all(), '/' + table)
            .persistence(table, SourceKind.RECORD, flags, new InheritanceInfo(NONE, DISCRIMINATOR, ""),
                PersistenceConfig.EMPTY.withIndexes(indexes))
            .propertyCatalog(props, List.of())
            .build();
    }

    /**
     * Metadata whose entity is identified by a type other than a UUID, such as
     * a strongly-typed identifier's wrapper.
     *
     * @param  name   The entity's simple name.
     * @param  props  The entity's properties.
     * @param  idType The identifier type.
     * @return        The metadata.
     */
    static
        EntityMetadata metadataKeyedBy(final String name, final List<PropertyDescriptor> props, final TypeName idType) {

        final String table = name.toLowerCase(Locale.ROOT) + 's';
        return EntityMetadata.builder()
            .naming(PACKAGE_NAME, name, ClassName.get(PACKAGE_NAME, name),
                ClassName.get(PACKAGE_NAME, name + ENTITY_SUFFIX))
            .idTypeInfo(idType, idType)
            .api(CrudOperationSet.all(), '/' + table)
            .persistence(table, SourceKind.RECORD, PersistenceFlags.NONE, new InheritanceInfo(NONE, DISCRIMINATOR, ""),
                PersistenceConfig.EMPTY)
            .propertyCatalog(props, List.of())
            .build();
    }

    /**
     * Metadata whose entity declares secondary tables.
     *
     * @param  name            The entity's simple name.
     * @param  props           The entity's properties.
     * @param  secondaryTables The declared secondary tables.
     * @return                 The metadata.
     */
    static EntityMetadata metadataWithSecondaryTables(
        final String name, final List<PropertyDescriptor> props,
        final List<PersistenceConfig.SecondaryTableDefinition> secondaryTables) {

        final String table = name.toLowerCase(Locale.ROOT) + 's';
        return EntityMetadata.builder()
            .naming(PACKAGE_NAME, name, ClassName.get(PACKAGE_NAME, name),
                ClassName.get(PACKAGE_NAME, name + ENTITY_SUFFIX))
            .idTypeInfo(UUID_TYPE, UUID_TYPE)
            .api(CrudOperationSet.all(), '/' + table)
            .persistence(table, SourceKind.RECORD, PersistenceFlags.NONE, new InheritanceInfo(NONE, DISCRIMINATOR, ""),
                new PersistenceConfig(false, false, false, List.of(), secondaryTables, false))
            .propertyCatalog(props, List.of())
            .build();
    }

    /**
     * A text property routed to a secondary table.
     *
     * @param  fieldName The field name.
     * @param  table     The secondary table it is stored in.
     * @return           The property.
     */
    static PropertyDescriptor inSecondaryTable(final String fieldName, final String table) {

        final AnnotationSpec routing = AnnotationSpec.builder(ProcessorClassNames.FRAMEWORK_IN_SECONDARY_TABLE)
            .addMember("value", "$S", table)
            .build();
        return new PropertyDescriptor(fieldName, TypeName.get(String.class), List.of(routing), false, false, false,
            null);
    }

    static PropertyDescriptor scalarString(final String fieldName) {

        return new PropertyDescriptor(fieldName, TypeName.get(String.class), List.of(), false, false, false, null);
    }

    static PropertyDescriptor nullableManyToOne(final String fieldName, final String target) {

        final RelationshipDescriptor relationship = RelationshipDescriptor.simple(
            RelationshipDescriptor.Type.MANY_TO_ONE, ClassName.get(PACKAGE_NAME, target + ENTITY_SUFFIX),
            ClassName.get(PACKAGE_NAME, target), target.toLowerCase(Locale.ROOT));
        return new PropertyDescriptor(fieldName, ClassName.get(PACKAGE_NAME, target), NULLABLE, false, false, false,
            relationship);
    }
}
