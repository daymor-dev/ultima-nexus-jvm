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
import com.squareup.javapoet.FieldSpec;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeName;
import com.squareup.javapoet.TypeSpec;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.java.spring.OwnedRowClassNames;
import dev.daymor.ultimanexus.jvm.processor.java.spring.SpringClassNames;

/**
 * Emits the soft delete of a generated Spring Data JDBC adapter: the delete that hides a row instead of removing it,
 * the restore, the trash listing, and the visibility restriction every read carries.
 *
 * <p>
 * Spring Data JDBC maps no soft delete, so the entity declares an insert-only {@code deleted} column (see
 * {@link dev.daymor.ultimanexus.jvm.processor.common.codegen.RelationalSoftDeleteField}) and the adapter goes through
 * the runtime {@code JdbcSoftDelete} helper, which is the only writer of that column. Each of its transitions is one
 * statement whose {@code WHERE} clause names the flag's expected value, so a delete or restore that matches no row is
 * a no-op and nothing can change the row between a check and the write.
 * </p>
 *
 * <p>
 * Hiding the trash from reads is not done here row by row: the query executor, the aggregate executor and the
 * conditional writer are each constructed confined to the visible rows, so no read or write path — page, count,
 * aggregate, cursor, link — can return or change a row the restriction hides. This class supplies that confinement
 * and the by-id lookups the adapter issues itself.
 * </p>
 *
 * {@snippet :
 *
 * JdbcSoftDeleteEmitter softDelete = new JdbcSoftDeleteEmitter(metadata);
 *
 * CodeBlock hidden = softDelete.deleteBody();
 * }
 *
 * @author Malcolm Rozé
 * @see    JdbcOutputAdapterGenerator
 * @since  0.9.0
 */
final class JdbcSoftDeleteEmitter {

    /** The field holding the runtime helper. */
    static final String FIELD_NAME = "softDelete";

    /** The id parameter the by-id operations bind. */
    private static final String ID_PARAM = "id";

    /** The entity whose adapter is being generated. */
    private final EntityMetadata metadata;

    /**
     * Creates an emitter for the entity's soft delete.
     *
     * @param entityMetadata the entity metadata.
     */
    JdbcSoftDeleteEmitter(final EntityMetadata entityMetadata) {

        this.metadata = entityMetadata;
    }

    /**
     * Whether the entity soft-deletes at all.
     *
     * @return {@code true} when a delete hides the row instead of removing it.
     */
    boolean applies() {

        // An owned entity is refused before generation (FlagSoftDeletePrecondition), because the scope-taking ports
        // have no restore or trash peer. The diagnostic fails the compilation, so what is emitted for it is moot;
        // emitting no soft delete rather than throwing keeps the author looking at that diagnostic instead of at a
        // processor stack trace.
        return metadata.softDelete() && !metadata.owned();
    }

    /**
     * Whether the adapter also restores rows and lists the trash.
     *
     * @param  ops the entity's operation set.
     * @return     {@code true} when the entity is restorable and can be deleted.
     */
    boolean restorable(final CrudOperationSet ops) {

        return SoftDeletePortSurface.restorable(metadata, ops);
    }

    /**
     * The arguments an executor is constructed with after the entity class: the standing criteria that confines it
     * to the visible rows, or nothing.
     *
     * @return the leading comma and criteria expression, or an empty block.
     */
    CodeBlock standing() {

        if (!applies()) {

            return CodeBlock.of("");
        }
        return CodeBlock.of(", $T.visible()", JdbcStackClassNames.JDBC_SOFT_DELETE);
    }

    /**
     * Adds the field holding the runtime helper to the adapter, when the entity soft-deletes.
     *
     * @param adapter the adapter under construction.
     */
    void addField(final TypeSpec.Builder adapter) {

        if (applies()) {

            adapter.addField(
                FieldSpec
                    .builder(ParameterizedTypeName.get(JdbcStackClassNames.JDBC_SOFT_DELETE, metadata.entityTypeName()),
                        FIELD_NAME, Modifier.PRIVATE, Modifier.FINAL)
                    .build());
        }
    }

    /**
     * Adds the statement creating the helper to the adapter's constructor, when the entity soft-deletes.
     *
     * @param constructor   the constructor under construction.
     * @param templateField the aggregate-template field the helper runs through.
     * @param jdbcField     the named-parameter operations field the transitions run through.
     * @param confinement   the call confining the helper to the current tenant, empty when nothing is.
     */
    void addInitializer(
        final MethodSpec.Builder constructor, final String templateField, final String jdbcField,
        final CodeBlock confinement) {

        if (applies()) {

            constructor.addStatement("this.$N = new $T<>($N, $N, $T.class)$L", FIELD_NAME,
                JdbcStackClassNames.JDBC_SOFT_DELETE, templateField, jdbcField, metadata.entityTypeName(), confinement);
        }
    }

    /**
     * The ports the adapter fulfils on top of the delete, when the entity is restorable.
     *
     * @param  ops        the entity's operation set.
     * @param  domainType the domain type the ports speak.
     * @param  idType     the entity's id type.
     * @return            the restore and trash ports, empty when the entity is not restorable.
     */
    List<TypeName> ports(final CrudOperationSet ops, final ClassName domainType, final TypeName idType) {

        return SoftDeletePortSurface.ports(metadata, ops, domainType, idType);
    }

    /**
     * The abstract methods the composed port interface declares beyond the framework ports it extends.
     *
     * @param  ops the entity's operation set.
     * @return     the snapshot loader the restore evaluates its precondition through, empty when the entity is not
     *             restorable.
     */
    List<MethodSpec> interfaceMethods(final CrudOperationSet ops) {

        return SoftDeletePortSurface.interfaceMethods(metadata, ops);
    }

    /**
     * The statement of {@code deleteById}: hides the row, doing nothing when no visible row has the id.
     *
     * @return the statement.
     */
    CodeBlock deleteBody() {

        return CodeBlock.builder().addStatement("$N.markDeleted($N)", FIELD_NAME, ID_PARAM).build();
    }

    /**
     * The statements of {@code save}: replace the row when it is visible, report a hidden row as absent, and insert
     * otherwise.
     *
     * <p>
     * The replacement goes through the writer whose locking read leaves the trash unmatched, so a save that names a
     * hidden row neither rewrites it nor, by inserting, collides with it.
     * </p>
     *
     * @param  entityType  the stored entity type.
     * @param  domainType  the domain type the not-found error names.
     * @param  entityLocal the local holding the entity to write.
     * @param  newIdLocal  the local holding the identifier the row is written under.
     * @param  template    the aggregate-template field name.
     * @return             the statements.
     */
    CodeBlock upsert(
        final ClassName entityType, final ClassName domainType, final String entityLocal, final String newIdLocal,
        final String template) {

        return CodeBlock.builder()
            .addStatement("final $T<$T> replaced = $N.replace($N)", SpringClassNames.OPTIONAL, entityType,
                JdbcConditionalWriteEmitter.FIELD_NAME, entityLocal)
            .addStatement("final $T saved", entityType)
            .beginControlFlow("if (replaced.isPresent())")
            .addStatement("saved = replaced.get()")
            .nextControlFlow("else if ($N.existsById($N, $T.class))", template, newIdLocal, entityType)
            .addStatement("throw new $T($T.class, $N)", OwnedRowClassNames.NOT_FOUND_EXCEPTION, domainType, newIdLocal)
            .nextControlFlow("else")
            .addStatement("saved = $N.insert($N)", template, entityLocal)
            .endControlFlow()
            .build();
    }

    /**
     * The statement of {@code updateById}: replace the visible row, reporting a hidden or absent one as not found.
     *
     * @param  entityType  the stored entity type.
     * @param  domainType  the domain type the not-found error names.
     * @param  entityLocal the local holding the entity to write.
     * @param  idParam     the identifier parameter.
     * @return             the statement, which declares the local {@code saved}.
     */
    CodeBlock replace(
        final ClassName entityType, final ClassName domainType, final String entityLocal, final String idParam) {

        return CodeBlock.builder()
            .addStatement("final $T saved = $N.replace($N).orElseThrow(() -> new $T($T.class, $N))", entityType,
                JdbcConditionalWriteEmitter.FIELD_NAME, entityLocal, OwnedRowClassNames.NOT_FOUND_EXCEPTION, domainType,
                idParam)
            .build();
    }

    /**
     * The {@code restoreById} implementation: shows the row again, doing nothing when no soft-deleted row has the
     * id.
     *
     * @param  idType the entity's id type.
     * @return        the method specification.
     */
    MethodSpec restoreMethod(final TypeName idType) {

        return SoftDeletePortSurface.restoreMethod(idType).addStatement("$N.restore($N)", FIELD_NAME, ID_PARAM).build();
    }

    /**
     * The {@code findAllDeleted} implementation: the trash, crossing the entity mapper when the domain model is not
     * the entity.
     *
     * @param  domainType  the domain type the port speaks.
     * @param  mapperField the entity mapper field name, or {@code null} when the domain model is the entity.
     * @return             the method specification.
     */
    MethodSpec findAllDeletedMethod(final ClassName domainType, final @Nullable String mapperField) {

        final MethodSpec.Builder method = SoftDeletePortSurface.findAllDeletedMethod(domainType);

        if (mapperField == null) {

            return method.addStatement("return $N.findDeleted()", FIELD_NAME).build();
        }
        return method
            .addStatement("return $N.findDeleted().stream().map($N::toDomain).toList()", FIELD_NAME, mapperField)
            .build();
    }

    /**
     * The {@code loadVersionSnapshotIncludingDeleted} implementation: the freshness coordinates of a soft-deleted
     * row, empty for a row that is live or absent, which is what makes restoring one {@code 404}.
     *
     * @param  idType the entity's id type.
     * @return        the method specification.
     */
    MethodSpec snapshotMethod(final TypeName idType) {

        return SoftDeletePortSurface.snapshotMethod(idType)
            .addStatement(
                "return $N.findDeleted($N).map(entity -> " + EntitySnapshot.expression(metadata, "entity") + ")",
                FIELD_NAME, ID_PARAM, SpringClassNames.VERSION_SNAPSHOT)
            .build();
    }
}
