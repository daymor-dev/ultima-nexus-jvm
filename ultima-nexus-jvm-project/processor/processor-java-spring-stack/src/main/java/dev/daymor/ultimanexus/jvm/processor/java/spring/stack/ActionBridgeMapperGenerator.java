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

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import com.squareup.javapoet.JavaFile;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.action.ActionDescriptor;
import dev.daymor.ultimanexus.jvm.processor.java.dto.MapperInterfaceGenerator;
import dev.daymor.ultimanexus.jvm.processor.java.dto.MapperMethodSpec;
import dev.daymor.ultimanexus.jvm.processor.java.spring.DomainTypes;
import dev.daymor.ultimanexus.jvm.processor.java.spring.action.ActionNaming;

/**
 * Generates the per-entity business-action bridge mapper —
 * {@code {Entity}ActionMapper} — shared by every action on the entity.
 *
 * <p>
 * The bridge converts between the user's source record (carrying the pure
 * business methods) and the framework domain type the action loads and
 * persists: {@code toSource(domain)} for instance shapes that hand the
 * loaded state to the user's method, and {@code toModel(source)} for a
 * static factory that produces a fresh domain instance. A self-mutation's
 * result is merged back onto the loaded entity through its builder in the
 * generated use case (the domain types are immutable, so a MapStruct
 * {@code @MappingTarget} merge cannot write them). Framework-managed
 * columns — the optimistic-lock version, soft-delete and audit
 * markers, the row-level tenant discriminator, relationships — are ignored on the {@code toModel} target so
 * optimistic locking, auditing, and soft-delete restriction keep working
 * unchanged.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class ActionBridgeMapperGenerator {

    /** {@code source → domain} method name. */
    private static final String TO_MODEL = "toModel";

    /** {@code domain → source} method name. */
    private static final String TO_SOURCE = "toSource";

    /** Generated soft-delete marker field name. */
    private static final String DELETED_FIELD = "deleted";

    /** The entity metadata. */
    private final EntityMetadata metadata;

    /** The shared action naming helper. */
    private final ActionNaming naming;

    /** The canonical processor name for {@code @Generated}. */
    private final String processorName;

    /**
     * Creates a bridge-mapper generator for the entity.
     *
     * @param metadata      the entity metadata.
     * @param processorName the canonical processor name.
     */
    ActionBridgeMapperGenerator(final EntityMetadata metadata, final String processorName) {

        this.metadata = metadata;
        this.naming = new ActionNaming(metadata);
        this.processorName = processorName;
    }

    /**
     * Generates the bridge-mapper interface as a {@link JavaFile}.
     *
     * @return the generated Java file.
     */
    JavaFile generate() {

        final MapperMethodSpec spec = MapperMethodSpec.withActionBridge(DomainTypes.domainOf(metadata), TO_MODEL,
            TO_SOURCE, fluentSetterShapedActionNames(), managedDomainColumns());
        return new MapperInterfaceGenerator(metadata.packageName(), naming.actionMapperType().simpleName(),
            metadata.sourceTypeName(), List.of(spec), processorName).generate();
    }

    private Set<String> fluentSetterShapedActionNames() {

        final Set<String> names = new LinkedHashSet<>();

        for (final ActionDescriptor action: metadata.actions().actions()) {

            if (isFluentSetterShaped(action)) {

                names.add(action.methodName());
            }
        }
        return names;
    }

    private static boolean isFluentSetterShaped(final ActionDescriptor action) {

        return !action.isStatic() && action.persistsResult() && action.parameters().size() == 1;
    }

    private Set<String> managedDomainColumns() {

        final Set<String> managed = new LinkedHashSet<>();

        if (carriesServerControlledFields()) {

            managed.addAll(ManagedEntityColumns.frameworkManaged(metadata));

            if (metadata.hasMappedDeletedColumn()
                && !ManagedEntityColumns.keepsInsertOnlyColumnsOutOfBuilder(metadata)) {

                managed.add(DELETED_FIELD);
            }
        }

        for (final PropertyDescriptor property: metadata.properties()) {

            if (property.isRelationship()) {

                managed.add(property.fieldName());
            }
        }
        return managed;
    }

    /**
     * Returns whether the loaded domain type carries the
     * server-controlled version / soft-delete / audit / tenant fields. They live
     * on the JPA entity, so they are present on the domain only when the
     * boundary types collapse to the entity (the {@code SAME} typology,
     * NONE mode) where the domain <em>is</em> the entity. In
     * {@code SINGLE} / {@code SPLIT} mode the domain is a standalone model
     * mirroring the source record's scalars, and ignoring fields it never
     * declares would make MapStruct reject an unknown target property.
     *
     * <p>
     * Keyed off the resolved {@link DtoTypology} rather than
     * {@code dtoContext().mode()}: the typology is the signal that
     * actually drives whether {@code M} is the entity, and the Tier 3
     * application processor leaves {@code dtoContext().mode()} at its
     * {@code SPLIT} default while still emitting the entity as the
     * boundary type.
     * </p>
     *
     * @return {@code true} when the domain type is the JPA entity itself.
     */
    private boolean carriesServerControlledFields() {

        return metadata.naming().dtoTypology().isSame();
    }
}
