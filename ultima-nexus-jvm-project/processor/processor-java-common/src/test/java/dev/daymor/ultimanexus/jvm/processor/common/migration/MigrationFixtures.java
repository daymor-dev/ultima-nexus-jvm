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

package dev.daymor.ultimanexus.jvm.processor.common.migration;

import java.util.List;
import java.util.Locale;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.TypeName;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.InheritanceInfo;
import dev.daymor.ultimanexus.jvm.processor.common.ParentLink;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceConfig;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceFlags;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.SourceKind;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.AdapterPlan;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.ProcessorClassNames;
import dev.daymor.ultimanexus.jvm.processor.common.security.OwnershipConfig;
import dev.daymor.ultimanexus.jvm.processor.common.tenancy.TenantScope;
import dev.daymor.ultimanexus.jvm.processor.common.tenancy.TenantStrategyKind;

/**
 * Builds minimal {@link EntityMetadata} for migration-writer tests.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class MigrationFixtures {

    /** Test package name. */
    private static final String PACKAGE_NAME = "com.example";

    /** The generated-entity class-name suffix. */
    private static final String ENTITY_SUFFIX = "Entity";

    /** The no-inheritance strategy constant. */
    private static final String NONE = "NONE";

    /** The inheritance of an entity outside any hierarchy. */
    private static final InheritanceInfo STANDALONE = new InheritanceInfo(NONE, "dtype", "");

    /** UUID type for entity ids. */
    private static final ClassName UUID_TYPE = ClassName.get("java.util", "UUID");

    private MigrationFixtures() {

        // Not instantiable
    }

    static EntityMetadata entity(final String name, final String scalarField) {

        return entity(name, scalarField, AdapterPlan.DEFAULT);
    }

    static EntityMetadata entity(final String name, final String scalarField, final AdapterPlan adapterPlan) {

        return build(name, UUID_TYPE, List.of(scalar(scalarField)), adapterPlan, STANDALONE, null);
    }

    /**
     * Builds a tenant-scoped entity.
     *
     * @param  name        the entity simple name.
     * @param  scalarField the entity's scalar field.
     * @param  strategy    how its tenants are isolated.
     * @return             the entity.
     */
    static EntityMetadata tenantScoped(final String name, final String scalarField, final TenantStrategyKind strategy) {

        final String table = name.toLowerCase(Locale.ROOT) + 's';
        return EntityMetadata.builder()
            .naming(PACKAGE_NAME, name, ClassName.get(PACKAGE_NAME, name),
                ClassName.get(PACKAGE_NAME, name + ENTITY_SUFFIX))
            .idTypeInfo(UUID_TYPE, UUID_TYPE)
            .api(CrudOperationSet.all(), '/' + table)
            .persistence(table, SourceKind.RECORD,
                new PersistenceFlags(false, false, false, TenantScope.of(true, strategy), OwnershipConfig.none()),
                STANDALONE, PersistenceConfig.EMPTY)
            .propertyCatalog(List.of(scalar(scalarField)), List.of())
            .parent(null)
            .adapterPlan(AdapterPlan.DEFAULT)
            .build();
    }

    static EntityMetadata inTable(final String name, final String table, final String scalarField) {

        return EntityMetadata.builder()
            .naming(PACKAGE_NAME, name, ClassName.get(PACKAGE_NAME, name),
                ClassName.get(PACKAGE_NAME, name + ENTITY_SUFFIX))
            .idTypeInfo(UUID_TYPE, UUID_TYPE)
            .api(CrudOperationSet.all(), '/' + table)
            .persistence(table, SourceKind.RECORD, PersistenceFlags.NONE, STANDALONE, PersistenceConfig.EMPTY)
            .propertyCatalog(List.of(scalar(scalarField)), List.of())
            .parent(null)
            .adapterPlan(AdapterPlan.DEFAULT)
            .build();
    }

    /**
     * Builds the root of an inheritance hierarchy.
     *
     * @param  name                the entity simple name.
     * @param  scalarField         the root's own scalar field.
     * @param  strategy            the hierarchy's inheritance strategy.
     * @param  discriminatorColumn the declared discriminator column, or empty.
     * @return                     the root entity.
     */
    static EntityMetadata root(
        final String name, final String scalarField, final String strategy, final String discriminatorColumn) {

        return build(name, UUID_TYPE, List.of(scalar(scalarField)), AdapterPlan.DEFAULT,
            new InheritanceInfo(strategy, discriminatorColumn, ""), null);
    }

    /**
     * Builds a subtype of an inheritance hierarchy.
     *
     * @param  name        the entity simple name.
     * @param  scalarField the subtype's own scalar field.
     * @param  parent      the parent entity's simple name.
     * @param  strategy    the hierarchy's inheritance strategy.
     * @return             the subtype entity.
     */
    static
        EntityMetadata child(final String name, final String scalarField, final String parent, final String strategy) {

        return build(name, UUID_TYPE, List.of(scalar(scalarField)), AdapterPlan.DEFAULT,
            new InheritanceInfo(NONE, "", ""),
            new ParentLink(ClassName.get(PACKAGE_NAME, parent + ENTITY_SUFFIX), strategy, List.of()));
    }

    /**
     * Builds an entity owning a many-to-many relationship to the target.
     *
     * @param  name   the entity simple name.
     * @param  field  the relationship field.
     * @param  target the linked entity's simple name.
     * @return        the owning entity.
     */
    static EntityMetadata owningManyToMany(final String name, final String field, final String target) {

        final RelationshipDescriptor relationship
            = RelationshipDescriptor.simple(RelationshipDescriptor.Type.MANY_TO_MANY,
                ClassName.get(PACKAGE_NAME, target + ENTITY_SUFFIX), ClassName.get(PACKAGE_NAME, target), "");
        final PropertyDescriptor link
            = new PropertyDescriptor(field, TypeName.get(String.class), List.of(), false, false, false, relationship);
        return build(name, UUID_TYPE, List.of(link), AdapterPlan.DEFAULT, STANDALONE, null);
    }

    /**
     * Builds an entity holding a required reference to the target.
     *
     * @param  name   the entity simple name.
     * @param  field  the reference field.
     * @param  target the referenced entity's simple name.
     * @return        the referencing entity.
     */
    static EntityMetadata referencing(final String name, final String field, final String target) {

        final RelationshipDescriptor relationship
            = RelationshipDescriptor.simple(RelationshipDescriptor.Type.MANY_TO_ONE,
                ClassName.get(PACKAGE_NAME, target + ENTITY_SUFFIX), ClassName.get(PACKAGE_NAME, target), "");
        final PropertyDescriptor reference = new PropertyDescriptor(field, ClassName.get(PACKAGE_NAME, target),
            List.of(), false, false, false, relationship);
        return build(name, UUID_TYPE, List.of(reference), AdapterPlan.DEFAULT, STANDALONE, null);
    }

    /**
     * Builds an entity whose id is a wrapper type rather than a column type.
     *
     * @param  name        the entity simple name.
     * @param  scalarField the entity's scalar field.
     * @param  idType      the wrapper the entity is identified by.
     * @return             the entity.
     */
    static EntityMetadata keyedBy(final String name, final String scalarField, final TypeName idType) {

        return build(name, idType, List.of(scalar(scalarField)), AdapterPlan.DEFAULT, STANDALONE, null);
    }

    /**
     * Builds an entity with a field of its own and a field routed to a
     * secondary table by {@code @InSecondaryTable}.
     *
     * @param  name        the entity simple name.
     * @param  ownField    the field kept in the entity's own table.
     * @param  routedField the field carrying {@code @InSecondaryTable}.
     * @param  routedTo    the table the routed field names.
     * @param  declared    the secondary tables the entity declares.
     * @return             the entity.
     */
    static EntityMetadata withSecondaryTable(
        final String name, final String ownField, final String routedField, final String routedTo,
        final PersistenceConfig.SecondaryTableDefinition... declared) {

        final AnnotationSpec inSecondaryTable = AnnotationSpec.builder(ProcessorClassNames.FRAMEWORK_IN_SECONDARY_TABLE)
            .addMember("value", "$S", routedTo)
            .build();
        final PropertyDescriptor routed = new PropertyDescriptor(routedField, TypeName.get(String.class),
            List.of(inSecondaryTable), false, false, false, null);
        final PersistenceConfig config
            = new PersistenceConfig(false, false, false, List.of(), List.of(declared), false);
        return build(name, UUID_TYPE, List.of(scalar(ownField), routed), AdapterPlan.DEFAULT, STANDALONE, null, config);
    }

    /**
     * Builds an entity holding exactly the given properties.
     *
     * @param  name       the entity simple name.
     * @param  properties the entity's properties, in order.
     * @return            the entity.
     */
    static EntityMetadata withProperties(final String name, final PropertyDescriptor... properties) {

        return build(name, UUID_TYPE, List.of(properties), AdapterPlan.DEFAULT, STANDALONE, null);
    }

    /**
     * Builds an entity holding exactly the given properties, with a unique constraint over one of them.
     *
     * @param  name       the entity simple name.
     * @param  unique     the constraint.
     * @param  properties the entity's properties, in order.
     * @return            the entity.
     */
    static EntityMetadata withUniqueConstraint(
        final String name, final PersistenceConfig.UniqueConstraintDefinition unique,
        final PropertyDescriptor... properties) {

        return build(name, UUID_TYPE, List.of(properties), AdapterPlan.DEFAULT, STANDALONE, null,
            PersistenceConfig.EMPTY.withUniqueConstraints(List.of(unique)));
    }

    /**
     * Builds a required scalar property.
     *
     * @param  field the field's name.
     * @param  type  the field's type.
     * @return       the property.
     */
    static PropertyDescriptor required(final String field, final TypeName type) {

        return new PropertyDescriptor(field, type, List.of(), false, false, false, null);
    }

    /**
     * Builds a scalar property annotated {@code @Nullable}.
     *
     * @param  field the field's name.
     * @param  type  the field's type.
     * @return       the property.
     */
    static PropertyDescriptor optional(final String field, final TypeName type) {

        return new PropertyDescriptor(field, type,
            List.of(AnnotationSpec.builder(ProcessorClassNames.NULLABLE).build()), false, false, false, null);
    }

    /**
     * Builds an optional many-to-one reference to the target.
     *
     * @param  field  the reference field.
     * @param  target the referenced entity's simple name.
     * @return        the property.
     */
    static PropertyDescriptor optionalReference(final String field, final String target) {

        final RelationshipDescriptor relationship
            = RelationshipDescriptor.simple(RelationshipDescriptor.Type.MANY_TO_ONE,
                ClassName.get(PACKAGE_NAME, target + ENTITY_SUFFIX), ClassName.get(PACKAGE_NAME, target), "");
        return new PropertyDescriptor(field, ClassName.get(PACKAGE_NAME, target),
            List.of(AnnotationSpec.builder(ProcessorClassNames.NULLABLE).build()), false, false, false, relationship);
    }

    private static PropertyDescriptor scalar(final String scalarField) {

        return new PropertyDescriptor(scalarField, TypeName.get(String.class), List.of(), false, false, false, null);
    }

    private static EntityMetadata build(
        final String name, final TypeName idType, final List<PropertyDescriptor> properties,
        final AdapterPlan adapterPlan, final InheritanceInfo inheritance, final @Nullable ParentLink parent) {

        return build(name, idType, properties, adapterPlan, inheritance, parent, PersistenceConfig.EMPTY);
    }

    private static EntityMetadata build(
        final String name, final TypeName idType, final List<PropertyDescriptor> properties,
        final AdapterPlan adapterPlan, final InheritanceInfo inheritance, final @Nullable ParentLink parent,
        final PersistenceConfig config) {

        final String table = name.toLowerCase(Locale.ROOT) + 's';
        return EntityMetadata.builder()
            .naming(PACKAGE_NAME, name, ClassName.get(PACKAGE_NAME, name),
                ClassName.get(PACKAGE_NAME, name + ENTITY_SUFFIX))
            .idTypeInfo(idType, idType)
            .api(CrudOperationSet.all(), '/' + table)
            .persistence(table, SourceKind.RECORD, PersistenceFlags.NONE, inheritance, config)
            .propertyCatalog(properties, List.of())
            .parent(parent)
            .adapterPlan(adapterPlan)
            .build();
    }
}
