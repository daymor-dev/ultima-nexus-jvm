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

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Flow;

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.FieldSpec;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterSpec;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeName;
import com.squareup.javapoet.TypeSpec;

import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.java.spring.OwnedRowClassNames;
import dev.daymor.ultimanexus.jvm.processor.java.spring.ReactorClassNames;

/**
 * Emits the soft delete of a generated reactive R2DBC adapter: the delete that
 * hides a row instead of removing it, the restore, the trash listing, and the
 * visibility restriction every read carries.
 *
 * <p>
 * Spring Data R2DBC maps no soft delete, so the entity declares an insert-only
 * {@code deleted} column (see
 * {@link dev.daymor.ultimanexus.jvm.processor.common.codegen.RelationalSoftDeleteField}) and the
 * adapter goes through the runtime {@code R2dbcSoftDelete} helper, which is the only writer of that
 * column. Each of its operations is one statement whose {@code WHERE} clause names the flag's
 * expected value, so its row count is the existence check: a delete or restore that matches no row
 * signals {@code NotFoundException}, the answer an absent id gives, and nothing can change the row
 * between a check and the write.
 * </p>
 *
 * <p>
 * Hiding the trash from reads is not done here row by row: the query executor, the aggregate
 * executor and the conditional writer are each constructed with the visibility criteria as their
 * standing criteria, so no read or write path — page, count, aggregate, cursor, link — can return
 * or change a row the restriction hides. This class supplies that criteria and the by-id lookups
 * the adapter issues itself.
 * </p>
 *
 * {@snippet :
 *
 * R2dbcSoftDeleteEmitter softDelete = new R2dbcSoftDeleteEmitter(metadata);
 *
 * CodeBlock hidden = softDelete.deleteBody(entityType, "id");
 * }
 *
 * @author Malcolm Rozé
 * @see    R2dbcOutputAdapterGenerator
 * @since  0.9.0
 */
final class R2dbcSoftDeleteEmitter {

    /** The field holding the runtime helper. */
    static final String FIELD_NAME = "softDelete";

    /** The {@code id} column the by-id operations compare. */
    private static final String ID_COLUMN = "id";

    /** The by-id criteria of a statement or lookup. */
    private static final String BY_ID_CRITERIA = "$T.where($S).is($N)";

    /** A criteria narrowed by another. */
    private static final String AND = "$L.and($L)";

    /** The id parameter the by-id operations bind. */
    private static final String ID_PARAM = "id";

    /** The entity whose adapter is being generated. */
    private final EntityMetadata metadata;

    /** Emits the row-ownership narrowing the delete, the restore and the trash of an owned entity apply. */
    private final R2dbcOwnershipEmitter ownership;

    /**
     * Creates an emitter for the entity's soft delete.
     *
     * @param entityMetadata   the entity metadata.
     * @param ownershipEmitter the entity's row-ownership emitter, whose owner criteria narrow every soft-delete
     *                         operation of an owned entity.
     */
    R2dbcSoftDeleteEmitter(final EntityMetadata entityMetadata, final R2dbcOwnershipEmitter ownershipEmitter) {

        this.metadata = entityMetadata;
        this.ownership = ownershipEmitter;
    }

    /**
     * Whether the entity soft-deletes at all.
     *
     * @return {@code true} when a delete hides the row instead of removing it.
     */
    boolean applies() {

        return metadata.softDelete();
    }

    /**
     * Whether the adapter also restores rows and lists the trash.
     *
     * @param  ops the entity's operation set.
     * @return     {@code true} when the entity is restorable and can be deleted.
     */
    boolean restorable(final CrudOperationSet ops) {

        return metadata.restorable() && ops.hasDeleteById();
    }

    /**
     * The criteria every ordinary read must satisfy.
     *
     * @return the expression of {@code deleted = false}.
     */
    CodeBlock visible() {

        return CodeBlock.of("$T.visible()", R2dbcClassNames.R2DBC_SOFT_DELETE);
    }

    /**
     * The by-id criteria of a lookup, confined to the visible rows when the entity soft-deletes.
     *
     * @return the criteria expression.
     */
    CodeBlock idCriteria() {

        final CodeBlock byId = CodeBlock.of(BY_ID_CRITERIA, R2dbcClassNames.CRITERIA, ID_COLUMN, ID_PARAM);

        if (!applies()) {

            return byId;
        }
        return CodeBlock.of(AND, byId, visible());
    }

    /**
     * The by-id criteria of an owned entity's lookup: the owner criteria of the caller's scope, confined to the
     * visible rows when the entity soft-deletes.
     *
     * @return the criteria expression, referring to the {@code scope} parameter.
     */
    CodeBlock ownedIdCriteria() {

        if (!applies()) {

            return ownership.idCriteria();
        }
        return CodeBlock.of(AND, ownership.idCriteria(), visible());
    }

    /**
     * The arguments an executor or writer is constructed with after the entity class: the standing
     * criteria that confines it to the visible rows, or nothing.
     *
     * @return the leading comma and criteria expression, or an empty block.
     */
    CodeBlock standing() {

        if (!applies()) {

            return CodeBlock.of("");
        }
        return CodeBlock.of(", $L", visible());
    }

    /**
     * Adds the field holding the runtime helper to the adapter, when the entity soft-deletes.
     *
     * @param adapter the adapter under construction.
     */
    void addField(final TypeSpec.Builder adapter) {

        if (applies()) {

            adapter.addField(FieldSpec
                .builder(ParameterizedTypeName.get(R2dbcClassNames.R2DBC_SOFT_DELETE, metadata.entityTypeName()),
                    FIELD_NAME, Modifier.PRIVATE, Modifier.FINAL)
                .build());
        }
    }

    /**
     * Adds the statement creating the helper to the adapter's constructor, when the entity soft-deletes.
     *
     * @param constructor   the constructor under construction.
     * @param templateField the template field the helper runs through.
     */
    void addInitializer(final MethodSpec.Builder constructor, final String templateField) {

        if (applies()) {

            constructor.addStatement("this.$N = new $T<>($N, $T.class)", FIELD_NAME, R2dbcClassNames.R2DBC_SOFT_DELETE,
                templateField, metadata.entityTypeName());
        }
    }

    /**
     * The ports the adapter fulfils on top of the delete, when the entity is restorable.
     *
     * @param  ops    the entity's operation set.
     * @param  idType the entity's id type.
     * @return        the restore and trash ports, empty when the entity is not restorable.
     */
    List<TypeName> ports(final CrudOperationSet ops, final TypeName idType) {

        if (!restorable(ops)) {

            return List.of();
        }
        final List<TypeName> ports = new ArrayList<>(2);
        ports.add(ParameterizedTypeName.get(ownership.either(R2dbcClassNames.REACTIVE_OUTPUT_PORT_RESTORE_BY_ID_OWNED,
            R2dbcClassNames.REACTIVE_OUTPUT_PORT_RESTORE_BY_ID), idType));
        ports
            .add(ParameterizedTypeName.get(ownership.either(R2dbcClassNames.REACTIVE_OUTPUT_PORT_FIND_ALL_DELETED_OWNED,
                R2dbcClassNames.REACTIVE_OUTPUT_PORT_FIND_ALL_DELETED), idType, metadata.entityTypeName()));
        return ports;
    }

    /**
     * The body of {@code deleteById}: hides the row, signalling not-found when no visible row has the id.
     *
     * <p>
     * For an owned entity the one statement also carries the owner criteria of the caller's scope, so a row of
     * somebody else is hidden from the caller as an id that does not exist.
     * </p>
     *
     * @param  entityType the entity type, which names the entity in the not-found error.
     * @return            the statement.
     */
    CodeBlock deleteBody(final ClassName entityType) {

        return flowOf(matched("markDeleted", entityType), false);
    }

    /**
     * The {@code restoreById} implementation: shows the row again, signalling not-found when no
     * soft-deleted row has the id.
     *
     * <p>
     * For an owned entity it takes the caller's scope first and the one statement carries its owner criteria, so a
     * caller can restore only a deleted row the scope may write; any other id answers as an id that does not exist.
     * </p>
     *
     * @param  entityType the entity type.
     * @param  idType     the entity's id type.
     * @return            the method specification.
     */
    MethodSpec restoreMethod(final ClassName entityType, final TypeName idType) {

        final MethodSpec.Builder method = MethodSpec.methodBuilder("restoreById")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(ParameterizedTypeName.get(ClassName.get(Flow.Publisher.class), ClassName.get(Void.class)));

        if (ownership.applies()) {

            method.addParameter(ownership.scopeParameter());
        }
        return method.addParameter(ParameterSpec.builder(idType, ID_PARAM).addModifiers(Modifier.FINAL).build())
            .addCode(flowOf(matched("restore", entityType), false))
            .build();
    }

    /**
     * The {@code findAllDeleted} implementation: streams the trash with the references attached the
     * way a page of visible rows has them.
     *
     * <p>
     * For an owned entity it takes the caller's scope and lists only the deleted rows that scope reaches.
     * </p>
     *
     * @param  entityType the entity type.
     * @param  references the operators attaching the to-one references of a page, possibly empty.
     * @return            the method specification.
     */
    MethodSpec findAllDeletedMethod(final ClassName entityType, final CodeBlock references) {

        final MethodSpec.Builder method = MethodSpec.methodBuilder("findAllDeleted")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(ParameterizedTypeName.get(ClassName.get(Flow.Publisher.class), entityType));

        if (!ownership.applies()) {

            return method
                .addStatement("return $T.toFlow($N.findDeleted($T.empty())$L)", ReactorClassNames.REACTOR_FLOW,
                    FIELD_NAME, R2dbcClassNames.CRITERIA, references)
                .build();
        }
        final CodeBlock trash
            = CodeBlock.of("$N.findDeleted($L)$L", FIELD_NAME, ownership.scopedCriteria(), references);

        return method.addParameter(ownership.scopeParameter()).addCode(flowOf(trash, true)).build();
    }

    // The row count of the one statement is the answer: a statement matching no row — absent, or in the
    // wrong state, which includes a row another request has just deleted or restored, or a row outside the
    // caller's scope — is reported as not found, never as a success, so the caller cannot mistake a no-op for
    // the transition it asked for.
    private CodeBlock matched(final String operation, final ClassName entityType) {

        final CodeBlock rows;

        if (ownership.applies()) {

            rows = ownership.idCriteria();
        } else {

            rows = CodeBlock.of(BY_ID_CRITERIA, R2dbcClassNames.CRITERIA, ID_COLUMN, ID_PARAM);
        }
        return CodeBlock.of(
            "$N.$L($L).filter(rows -> rows > 0).switchIfEmpty($T.error(() -> new $T($T.class, $N))).then()", FIELD_NAME,
            operation, rows, ReactorClassNames.MONO, OwnedRowClassNames.NOT_FOUND_EXCEPTION, entityType, ID_PARAM);
    }

    // An owned entity's publisher is composed after the owner criteria are known, which for an entity owned through
    // a parent needs the store to answer first.
    private CodeBlock flowOf(final CodeBlock publisher, final boolean many) {

        final CodeBlock composed;

        if (ownership.applies()) {

            composed = ownership.reach(null, publisher, many);
        } else {

            composed = publisher;
        }
        return CodeBlock.builder()
            .addStatement("return $T.toFlow($L)", ReactorClassNames.REACTOR_FLOW, composed)
            .build();
    }
}
