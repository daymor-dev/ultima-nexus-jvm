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
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterSpec;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeName;
import com.squareup.javapoet.TypeSpec;

import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.java.spring.SpringClassNames;

/**
 * Emits the reads of a generated Spring Data JDBC output adapter that report a stored row's freshness coordinates:
 * the version and the last-modified instant a conditional write evaluates its precondition against, and the
 * {@code ETag} and {@code Last-Modified} a read answers.
 *
 * <p>
 * Split from {@link JdbcQueryMethodsEmitter}, whose lookup it reuses so that a row the caller cannot read -- out of
 * scope, or soft-deleted -- has no coordinates either. Nothing is emitted for an entity that is neither versioned nor
 * auditable.
 * </p>
 *
 * {@snippet :
 *
 * JdbcSnapshotMethodsEmitter snapshots = new JdbcSnapshotMethodsEmitter(queries, metadata);
 * snapshots.add(builder, ops, entityType, idType);
 * }
 *
 * @author Malcolm Rozé
 * @see    JdbcQueryMethodsEmitter
 * @since  0.9.0
 */
final class JdbcSnapshotMethodsEmitter {

    /** The id parameter name. */
    private static final String ID_PARAM = "id";

    /** The lambda parameter naming the stored entity a lookup yields. */
    private static final String ENTITY_LOCAL = "entity";

    /** The generated entity-mapper field bridging the domain model and the entity. */
    private static final String MAPPER_FIELD = "entityMapper";

    /** The read methods whose lookup the snapshot reads share. */
    private final JdbcQueryMethodsEmitter queries;

    /** The entity metadata the freshness coordinates are read from. */
    private final EntityMetadata metadata;

    /**
     * Creates the snapshot-read emission for one entity.
     *
     * @param queryMethods the entity's read methods, whose lookup is reused.
     * @param entity       the entity metadata.
     */
    JdbcSnapshotMethodsEmitter(final JdbcQueryMethodsEmitter queryMethods, final EntityMetadata entity) {

        this.queries = queryMethods;
        this.metadata = entity;
    }

    /**
     * The port the adapter fulfils so the generated service can evaluate the precondition of a conditional write.
     *
     * @param  ops    the entity's operation set.
     * @param  idType the entity's id type.
     * @return        the snapshot port, empty when the entity has no version or audit coordinates, or no write.
     */
    List<TypeName> ports(final CrudOperationSet ops, final TypeName idType) {

        if (!snapshots(ops)) {

            return List.of();
        }
        return List.of(ParameterizedTypeName.get(SpringClassNames.OUTPUT_PORT_LOAD_VERSION_SNAPSHOT, idType));
    }

    /**
     * Adds the load of the freshness coordinates the conditional writes of a versioned entity evaluate their
     * precondition against.
     *
     * <p>
     * The row is looked up exactly as {@link JdbcQueryMethodsEmitter#findById} looks it up, so a row the caller cannot
     * read — out of scope,
     * or soft-deleted — has no coordinates to precondition against and reads as absent.
     * </p>
     *
     * @param adapter    the adapter under construction.
     * @param ops        the entity's operation set.
     * @param entityType the stored entity type.
     * @param idType     the entity's id type.
     */
    void add(
        final TypeSpec.Builder adapter, final CrudOperationSet ops, final ClassName entityType, final TypeName idType) {

        if (!snapshots(ops)) {

            return;
        }
        adapter.addMethod(MethodSpec.methodBuilder("loadVersionSnapshot")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(ParameterizedTypeName.get(SpringClassNames.OPTIONAL, SpringClassNames.VERSION_SNAPSHOT))
            .addParameter(idParameter(idType))
            .addStatement("return $L.map(entity -> " + EntitySnapshot.expression(metadata, ENTITY_LOCAL) + ")",
                queries.lookup(entityType), SpringClassNames.VERSION_SNAPSHOT)
            .build());
    }

    /**
     * Emits the lookup that pairs the entity with its freshness coordinates, which is what the {@code ETag} and
     * {@code Last-Modified} of a read are derived from.
     *
     * <p>
     * The body and the snapshot come from the one row the lookup returned, so they are mutually consistent, and the
     * row is looked up exactly as {@link JdbcQueryMethodsEmitter#findById} looks
     * it up: one the caller cannot read has no coordinates.
     * </p>
     *
     * @param adapter    the adapter under construction.
     * @param entityType the stored entity type.
     * @param domainType the domain type the port speaks.
     * @param idType     the entity's id type.
     */
    void addFindByIdVersioned(
        final TypeSpec.Builder adapter, final ClassName entityType, final ClassName domainType, final TypeName idType) {

        if (!EntitySnapshot.captured(metadata)) {

            return;
        }

        final ParameterizedTypeName result = ParameterizedTypeName.get(SpringClassNames.VERSIONED_RESULT, domainType);
        final String body;

        if (entityType.equals(domainType)) {

            body = ENTITY_LOCAL;
        } else {

            body = MAPPER_FIELD + ".toDomain(" + ENTITY_LOCAL + ")";
        }
        adapter.addMethod(MethodSpec.methodBuilder("findByIdVersioned")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(ParameterizedTypeName.get(SpringClassNames.OPTIONAL, result))
            .addParameter(idParameter(idType))
            .addStatement(
                "return $L.map(entity -> new $T<>("
                    + body
                    + ", "
                    + EntitySnapshot.expression(metadata, ENTITY_LOCAL)
                    + "))",
                queries.lookup(entityType), SpringClassNames.VERSIONED_RESULT, SpringClassNames.VERSION_SNAPSHOT)
            .build());
    }

    private boolean snapshots(final CrudOperationSet ops) {

        return EntitySnapshot.captured(metadata) && (ops.hasUpdateById() || ops.hasDeleteById() || ops.hasPatchById());
    }

    private static ParameterSpec idParameter(final TypeName idType) {

        return ParameterSpec.builder(idType, ID_PARAM).addModifiers(Modifier.FINAL).build();
    }
}
