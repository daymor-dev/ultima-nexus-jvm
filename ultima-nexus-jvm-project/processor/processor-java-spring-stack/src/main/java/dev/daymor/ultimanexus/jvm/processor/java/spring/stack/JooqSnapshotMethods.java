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

import java.util.List;

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterSpec;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeName;
import com.squareup.javapoet.TypeSpec;

import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.java.spring.SpringClassNames;

/**
 * Emits the reads and the plain writes of a generated jOOQ adapter that report the freshness coordinates of a stored
 * row: the load a conditional write evaluates its precondition against, the lookup behind {@code Last-Modified}, and
 * the plain {@code save} and {@code updateById} that drop the snapshot their reporting variants carry.
 *
 * <p>
 * Nothing is emitted for an entity that is neither versioned nor auditable. The lookup is the adapter's own read of a
 * row by id, so a row the caller cannot read -- out of scope, or soft-deleted -- has no coordinates either.
 * </p>
 *
 * {@snippet :
 *
 * JooqSnapshotMethods.addFindByIdVersioned(builder, metadata, domainType, idType, lookup, true);
 * }
 *
 * @author Malcolm Rozé
 * @see    JooqAuditEmitter
 * @see    EntitySnapshot
 * @since  0.9.0
 */
final class JooqSnapshotMethods {

    /** The id parameter name. */
    private static final String ID_PARAM = "id";

    /** The model parameter name. */
    private static final String MODEL_PARAM = "model";

    /** The lambda parameter naming the stored entity a lookup yields. */
    private static final String ENTITY_LOCAL = "entity";

    /** The generated entity-mapper field bridging the domain model and the entity. */
    private static final String MAPPER_FIELD = "entityMapper";

    private JooqSnapshotMethods() {

        // Not instantiable
    }

    /**
     * Adds the plain {@code save} of an auditable entity, which delegates to the variant that reports the instant it
     * stamped and drops the snapshot; nothing is added for an entity that is not auditable, whose plain write is the
     * only one.
     *
     * @param adapter    the adapter under construction.
     * @param metadata   the entity metadata.
     * @param domainType the domain type the port speaks.
     */
    static
        void addPlainSave(final TypeSpec.Builder adapter, final EntityMetadata metadata, final ClassName domainType) {

        if (EntitySnapshot.captured(metadata)) {

            adapter.addMethod(EntitySnapshot.plainWrite("save", domainType,
                List.of(ParameterSpec.builder(domainType, MODEL_PARAM).addModifiers(Modifier.FINAL).build())));
        }
    }

    /**
     * Adds the plain {@code updateById} of an auditable entity, which delegates to the variant that reports the
     * instant it stamped and drops the snapshot.
     *
     * @param adapter    the adapter under construction.
     * @param metadata   the entity metadata.
     * @param domainType the domain type the port speaks.
     * @param idType     the entity's id type.
     */
    static void addPlainUpdateById(
        final TypeSpec.Builder adapter, final EntityMetadata metadata, final ClassName domainType,
        final TypeName idType) {

        if (EntitySnapshot.captured(metadata)) {

            adapter.addMethod(EntitySnapshot.plainWrite("updateById", domainType, List.of(idParameter(idType),
                ParameterSpec.builder(domainType, MODEL_PARAM).addModifiers(Modifier.FINAL).build())));
        }
    }

    /**
     * The port the adapter fulfils so the generated service can evaluate the precondition of a conditional write.
     *
     * @param  metadata the entity metadata.
     * @param  ops      the entity's operation set.
     * @param  idType   the entity's id type.
     * @return          the snapshot port, empty when the entity is not auditable or has no write.
     */
    static List<TypeName> ports(final EntityMetadata metadata, final CrudOperationSet ops, final TypeName idType) {

        if (!snapshots(metadata, ops)) {

            return List.of();
        }
        return List.of(ParameterizedTypeName.get(SpringClassNames.OUTPUT_PORT_LOAD_VERSION_SNAPSHOT, idType));
    }

    /**
     * Adds the load of the last-modification instant a conditional write evaluates its precondition against.
     *
     * @param adapter  the adapter under construction.
     * @param metadata the entity metadata.
     * @param ops      the entity's operation set.
     * @param idType   the entity's id type.
     * @param lookup   the expression of the optional stored entity.
     */
    static void addLoadVersionSnapshot(
        final TypeSpec.Builder adapter, final EntityMetadata metadata, final CrudOperationSet ops,
        final TypeName idType, final CodeBlock lookup) {

        if (!snapshots(metadata, ops)) {

            return;
        }
        adapter.addMethod(MethodSpec.methodBuilder("loadVersionSnapshot")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(ParameterizedTypeName.get(SpringClassNames.OPTIONAL, SpringClassNames.VERSION_SNAPSHOT))
            .addParameter(idParameter(idType))
            .addStatement("return $L.map(entity -> " + EntitySnapshot.expression(metadata, ENTITY_LOCAL) + ")", lookup,
                SpringClassNames.VERSION_SNAPSHOT)
            .build());
    }

    /**
     * Adds the lookup that pairs the entity with the last-modification instant it was stored with.
     *
     * @param adapter    the adapter under construction.
     * @param metadata   the entity metadata.
     * @param domainType the domain type the port speaks.
     * @param idType     the entity's id type.
     * @param lookup     the expression of the optional stored entity.
     * @param mapped     whether the result crosses the entity mapper.
     */
    static void addFindByIdVersioned(
        final TypeSpec.Builder adapter, final EntityMetadata metadata, final ClassName domainType,
        final TypeName idType, final CodeBlock lookup, final boolean mapped) {

        if (!EntitySnapshot.captured(metadata)) {

            return;
        }
        final String body;

        if (mapped) {

            body = MAPPER_FIELD + ".toDomain(" + ENTITY_LOCAL + ")";
        } else {

            body = ENTITY_LOCAL;
        }
        adapter.addMethod(MethodSpec.methodBuilder("findByIdVersioned")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(ParameterizedTypeName.get(SpringClassNames.OPTIONAL,
                ParameterizedTypeName.get(SpringClassNames.VERSIONED_RESULT, domainType)))
            .addParameter(idParameter(idType))
            .addStatement("return $L.map(entity -> new $T<>("
                + body
                + ", "
                + EntitySnapshot.expression(metadata, ENTITY_LOCAL)
                + "))", lookup, SpringClassNames.VERSIONED_RESULT, SpringClassNames.VERSION_SNAPSHOT)
            .build());
    }

    private static boolean snapshots(final EntityMetadata metadata, final CrudOperationSet ops) {

        return EntitySnapshot.captured(metadata) && (ops.hasUpdateById() || ops.hasDeleteById() || ops.hasPatchById());
    }

    private static ParameterSpec idParameter(final TypeName idType) {

        return ParameterSpec.builder(idType, ID_PARAM).addModifiers(Modifier.FINAL).build();
    }
}
