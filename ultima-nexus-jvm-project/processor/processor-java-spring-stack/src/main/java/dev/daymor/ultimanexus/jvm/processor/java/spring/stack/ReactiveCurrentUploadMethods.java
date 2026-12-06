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
import java.util.UUID;
import java.util.function.Function;

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeName;
import com.squareup.javapoet.TypeVariableName;

import dev.daymor.ultimanexus.jvm.processor.java.spring.ReactorClassNames;
import dev.daymor.ultimanexus.jvm.processor.java.spring.file.AttachmentShape;
import dev.daymor.ultimanexus.jvm.processor.java.spring.file.AttachmentShape.DerivedAttachment;
import dev.daymor.ultimanexus.jvm.processor.java.spring.file.CurrentUploadQueries;
import dev.daymor.ultimanexus.jvm.processor.java.spring.file.FileControllerGeneratorConfig;

/**
 * Generates the methods through which a non-blocking attachment service holding one current upload moves it:
 * promoting a new upload, claiming an empty attachment for one, taking back an upload that lost that claim,
 * and removing the rows and objects of the upload a promotion replaced.
 *
 * <p>
 * The database decides which upload is current, so every one of these is a statement against the owner's
 * current-upload row rather than a read followed by a write.
 * </p>
 *
 * {@snippet :
 *
 * builder.addMethods(new ReactiveCurrentUploadMethods(config, shape).methods());
 * }
 *
 * @author Malcolm Rozé
 * @see    ReactiveFileAttachmentsGenerator
 * @since  0.9.0
 */
final class ReactiveCurrentUploadMethods {

    /** The helper removing the rows one upload recorded. */
    static final String REMOVE_UPLOAD = "removeUpload";

    /** The helper moving the owner's current upload in the database. */
    static final String PROMOTE = "promote";

    /** The helper removing rows and naming their objects. */
    static final String REMOVE_ROWS = "removeRows";

    /** The claim of an owner's empty slot. */
    static final String CLAIM_IF_EMPTY = "claimIfEmpty";

    /** The removal of what a conditional upload wrote when it lost the slot. */
    static final String TAKE_BACK = "takeBack";

    /** The storage port field name. */
    private static final String PORT_FIELD = ReactiveFileAttachmentsGenerator.PORT_FIELD;

    /** The entity template field name. */
    private static final String TEMPLATE_FIELD = ReactiveFileAttachmentsGenerator.TEMPLATE_FIELD;

    /** The bucket constant name. */
    private static final String BUCKET_FIELD = ReactiveFileAttachmentsGenerator.BUCKET_FIELD;

    /** The owner id parameter name. */
    private static final String ID_PARAM = ReactiveFileAttachmentsGenerator.ID_PARAM;

    /** The write log parameter name. */
    private static final String LOG_PARAM = ReactiveFileAttachmentsGenerator.LOG_PARAM;

    /** The owner id column name. */
    private static final String OWNER_ID_COLUMN = ReactiveFileAttachmentsGenerator.OWNER_ID_COLUMN;

    /** The upload id parameter name. */
    private static final String SOURCE_PARAM = ReactiveFileAttachmentsGenerator.SOURCE_PARAM;

    /** The upload id column name. */
    private static final String SOURCE_ID_COLUMN = ReactiveFileAttachmentsGenerator.SOURCE_ID_COLUMN;

    /** The transactional operator field name. */
    private static final String TRANSACTIONS_FIELD = ReactiveFileAttachmentsGenerator.TRANSACTIONS_FIELD;

    /** The owner id bind marker name. */
    private static final String OWNER_BINDING = ReactiveFileAttachmentsGenerator.OWNER_BINDING;

    /** Selects one upload's rows of one owner. */
    private static final String UPLOAD_CRITERIA = ReactiveFileAttachmentsGenerator.UPLOAD_CRITERIA;

    /** The helper deleting stored objects. */
    private static final String DELETE_OBJECTS = ReactiveFileAttachmentsGenerator.DELETE_OBJECTS;

    /** Removes the rows of one table an upload recorded. */
    private static final String UPLOAD_ROWS = "$N($T.class, $N, recorded, $T::getStorageKey)";

    /** The attachment's storage and naming configuration. */
    private final FileControllerGeneratorConfig config;

    /** The attachment's shape. */
    private final AttachmentShape shape;

    /**
     * Creates the generator.
     *
     * @param config the attachment's storage and naming configuration.
     * @param shape  the attachment's shape.
     */
    ReactiveCurrentUploadMethods(final FileControllerGeneratorConfig config, final AttachmentShape shape) {

        this.config = config;
        this.shape = shape;
    }

    /**
     * Generates every method moving the current upload.
     *
     * @return the methods, in declaration order.
     */
    List<MethodSpec> methods() {

        return List.of(promoteMethod(), removeUploadMethod(), removeRowsMethod(), claimIfEmptyMethod(),
            takeBackMethod());
    }

    /**
     * The chain removing what one write recorded: its rows newest first, then its objects.
     *
     * @param  deduplicated whether the write took references on shared objects, to give back.
     * @return              the chain, completing once everything is removed.
     */
    static CodeBlock discardWritten(final boolean deduplicated) {

        final CodeBlock discard = CodeBlock.of(
            "$T.fromIterable($N.rowsNewestFirst())\n"
                + "    .concatMap(written -> $N.delete(written))\n"
                + "    .thenMany($T.fromIterable($N.objects()).concatMap(object -> $T.$N($N.delete(object))))",
            ReactorClassNames.FLUX, LOG_PARAM, TEMPLATE_FIELD, ReactorClassNames.FLUX, LOG_PARAM,
            ReactorClassNames.REACTOR_FLOW, ReactorClassNames.TO_FLUX, PORT_FIELD);

        if (deduplicated) {

            return CodeBlock.builder().add(discard).add("\n    ").add(ReactiveDedupe.giveBackReferences()).build();
        }
        return discard;
    }

    // An attachment holding one file removes the upload's own row; the files derived from it go in every case.
    private MethodSpec removeUploadMethod() {

        final CodeBlock.Builder removals = CodeBlock.builder();

        if (shape.single() && shape.deduplicated()) {

            removals.add("removeOwnRows(recorded)");
        } else if (shape.single()) {

            removals.add(UPLOAD_ROWS, REMOVE_ROWS, config.fileEntityType(), BUCKET_FIELD, config.fileEntityType());
        }

        for (final DerivedAttachment derived: shape.derivations()) {

            if (!removals.isEmpty()) {

                removals.add(",\n    ");
            }
            removals.add(UPLOAD_ROWS, REMOVE_ROWS, derived.fileEntityType(), derived.bucketConstant(),
                derived.fileEntityType());
        }

        return MethodSpec.methodBuilder(REMOVE_UPLOAD)
            .addModifiers(Modifier.PRIVATE)
            .returns(ReactiveAttachmentTypes.monoOf(ClassName.get(Void.class)))
            .addParameter(ReactiveAttachmentTypes.parameter(config.ownerIdType(), ID_PARAM))
            .addParameter(ReactiveAttachmentTypes.parameter(TypeName.get(UUID.class), SOURCE_PARAM))
            .addStatement("final $T recorded = " + UPLOAD_CRITERIA, ReactiveFileClassNames.CRITERIA,
                ReactiveFileClassNames.CRITERIA, OWNER_ID_COLUMN, ID_PARAM, SOURCE_ID_COLUMN,
                CodeBlock.of("$N", SOURCE_PARAM))
            .addStatement("return $T.concat($L)\n    .collectList()\n    .flatMap(this::$N)", ReactorClassNames.FLUX,
                removals.build(), DELETE_OBJECTS)
            .build();
    }

    // The same arbiter as a first promotion: the insert either lands or finds the owner's row, so two uploads
    // racing to fill an empty attachment never both win. One statement, so no transaction is needed.
    private MethodSpec claimIfEmptyMethod() {

        final CurrentUploadQueries queries = CurrentUploadQueries.of(config, shape);

        return MethodSpec.methodBuilder(CLAIM_IF_EMPTY)
            .addModifiers(Modifier.PRIVATE)
            .returns(ReactiveAttachmentTypes.monoOf(ClassName.get(Boolean.class)))
            .addParameter(ReactiveAttachmentTypes.parameter(config.ownerIdType(), ID_PARAM))
            .addParameter(ReactiveAttachmentTypes.parameter(TypeName.get(UUID.class), SOURCE_PARAM))
            .addStatement(
                "return $N.getDatabaseClient().sql($S).bind($S, $N).bind($S, $N).fetch().rowsUpdated()\n"
                    + "    .map(claimed -> claimed == 1L)",
                TEMPLATE_FIELD, queries.claimSql(), OWNER_BINDING, ID_PARAM, SOURCE_PARAM, SOURCE_PARAM)
            .build();
    }

    // What a conditional upload wrote is taken back when it lost the slot: no failure to report, so unlike undo
    // it completes empty and a cleanup that fails is the error the caller sees.
    private MethodSpec takeBackMethod() {

        final TypeVariableName row = TypeVariableName.get("T");

        return MethodSpec.methodBuilder(TAKE_BACK)
            .addModifiers(Modifier.PRIVATE)
            .addTypeVariable(row)
            .returns(ReactiveAttachmentTypes.monoOf(row))
            .addParameter(ReactiveAttachmentTypes.parameter(ReactiveFileClassNames.ATTACHMENT_WRITE_LOG, LOG_PARAM))
            .addStatement("return $L\n    .then($T.empty())", discardWritten(shape.deduplicated()),
                ReactorClassNames.MONO)
            .build();
    }

    // Claiming first means two first uploads of one owner never both insert: the second waits on the first's
    // row and then finds it. Only then is there a row to lock, and the lock serialises two moves, so each
    // learns exactly which upload it replaced.
    private MethodSpec promoteMethod() {

        final CurrentUploadQueries queries = CurrentUploadQueries.of(config, shape);

        return MethodSpec.methodBuilder(PROMOTE)
            .addModifiers(Modifier.PRIVATE)
            .returns(ReactiveAttachmentTypes.monoOf(TypeName.get(UUID.class)))
            .addParameter(ReactiveAttachmentTypes.parameter(config.ownerIdType(), ID_PARAM))
            .addParameter(ReactiveAttachmentTypes.parameter(TypeName.get(UUID.class), SOURCE_PARAM))
            .addStatement("final $T database = $N.getDatabaseClient()", ReactiveFileClassNames.DATABASE_CLIENT,
                TEMPLATE_FIELD)
            .addStatement(
                "return database.sql($S).bind($S, $N).bind($S, $N).fetch().rowsUpdated()\n"
                    + "    .filter(claimed -> claimed == 0L)\n"
                    + "    .flatMap(taken -> database.sql($S).bind($S, $N)\n"
                    + "        .map(row -> row.get($S, $T.class))\n        .one())\n"
                    + "    .flatMap(previous -> database.sql($S).bind($S, $N).bind($S, $N).fetch().rowsUpdated()\n"
                    + "        .thenReturn(previous))\n"
                    + "    .as($N::transactional)",
                queries.claimSql(), OWNER_BINDING, ID_PARAM, SOURCE_PARAM, SOURCE_PARAM, queries.lockSql(),
                OWNER_BINDING, ID_PARAM, SOURCE_ID_COLUMN, UUID.class, queries.moveSql(), OWNER_BINDING, ID_PARAM,
                SOURCE_PARAM, SOURCE_PARAM, TRANSACTIONS_FIELD)
            .build();
    }

    // The rows are read whole before any is deleted: deleting while the select still streams would hold
    // two statements on one connection inside a transaction.
    static MethodSpec removeRowsMethod() {

        final TypeVariableName row = TypeVariableName.get("T");

        return MethodSpec.methodBuilder(REMOVE_ROWS)
            .addModifiers(Modifier.PRIVATE)
            .addTypeVariable(row)
            .returns(ParameterizedTypeName.get(ReactorClassNames.FLUX, ReactiveFileClassNames.FILE_REF))
            .addParameter(
                ReactiveAttachmentTypes.parameter(ParameterizedTypeName.get(ClassName.get(Class.class), row), "type"))
            .addParameter(ReactiveAttachmentTypes.parameter(TypeName.get(String.class), "bucket"))
            .addParameter(ReactiveAttachmentTypes.parameter(ReactiveFileClassNames.CRITERIA, "criteria"))
            .addParameter(ReactiveAttachmentTypes.parameter(
                ParameterizedTypeName.get(ClassName.get(Function.class), row, ClassName.get(String.class)),
                "storageKey"))
            .addStatement("return $N.select($T.query(criteria), type)\n    .collectList()\n"
                + "    .flatMapMany($T::fromIterable)\n"
                + "    .concatMap(removed -> $N.delete(removed).thenReturn(new $T(bucket, storageKey.apply(removed))))",
                TEMPLATE_FIELD, ReactiveFileClassNames.QUERY, ReactorClassNames.FLUX, TEMPLATE_FIELD,
                ReactiveFileClassNames.FILE_REF)
            .build();
    }
}
