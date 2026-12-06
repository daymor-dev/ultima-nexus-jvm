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

import dev.daymor.ultimanexus.jvm.processor.java.spring.ReactorClassNames;
import dev.daymor.ultimanexus.jvm.processor.java.spring.file.AttachmentRemovedEvent;
import dev.daymor.ultimanexus.jvm.processor.java.spring.file.AttachmentShape;
import dev.daymor.ultimanexus.jvm.processor.java.spring.file.AttachmentShape.DerivedAttachment;
import dev.daymor.ultimanexus.jvm.processor.java.spring.file.CurrentUploadQueries;
import dev.daymor.ultimanexus.jvm.processor.java.spring.file.FileControllerGeneratorConfig;

/**
 * The methods of the reactive attachment service that remove files: {@code detach} for one file,
 * {@code detachAll} for every file of an owner's row, and the private {@code abandon} both share.
 *
 * <p>
 * {@code abandon} removes the file's row, the rows derived from it and its current marker, and answers the
 * objects no row uses any more without deleting them. {@code detach} deletes them at once; {@code detachAll}
 * hands them back, because an owner's erasure deletes objects only after its transaction has committed, so a
 * rollback keeps every row and every object.
 * </p>
 *
 * <p>
 * Only {@code detach} announces the removal, once the rows and objects are gone: the files {@code detachAll} removes
 * go with their owner, whose deletion is the announcement. Reactive attachments never deduplicate, so the announced
 * file carries no checksum.
 * </p>
 *
 * {@snippet :
 *
 * builder.addMethods(new ReactiveDetachMethods(config, shape).methods());
 * }
 *
 * @author Malcolm Rozé
 * @see    ReactiveFileAttachmentsGenerator
 * @since  0.9.0
 */
final class ReactiveDetachMethods {

    /** The helper removing one file's rows and answering the objects left unused. */
    private static final String ABANDON = "abandon";

    /** The storage-key bucket constant name. */
    private static final String BUCKET_FIELD = ReactiveFileAttachmentsGenerator.BUCKET_FIELD;

    /** The entity template field name. */
    private static final String TEMPLATE_FIELD = ReactiveFileAttachmentsGenerator.TEMPLATE_FIELD;

    /** The owner id parameter name. */
    private static final String ID_PARAM = ReactiveFileAttachmentsGenerator.ID_PARAM;

    /** The owner-id column the metadata tables share. */
    private static final String OWNER_ID_COLUMN = ReactiveFileAttachmentsGenerator.OWNER_ID_COLUMN;

    /** The source-id column the metadata tables share. */
    private static final String SOURCE_ID_COLUMN = ReactiveFileAttachmentsGenerator.SOURCE_ID_COLUMN;

    /** The upload identifier parameter name. */
    private static final String SOURCE_PARAM = ReactiveFileAttachmentsGenerator.SOURCE_PARAM;

    /** The owner binding of the current-upload statements. */
    private static final String OWNER_BINDING = ReactiveFileAttachmentsGenerator.OWNER_BINDING;

    /** A criteria on the owner and upload columns. */
    private static final String UPLOAD_CRITERIA = ReactiveFileAttachmentsGenerator.UPLOAD_CRITERIA;

    /** The helper deleting objects whose rows were removed. */
    private static final String DELETE_OBJECTS = ReactiveFileAttachmentsGenerator.DELETE_OBJECTS;

    /** A criteria on the owner column. */
    private static final String OWNER_CRITERIA = "$T.where($S).is($N)";

    /** The field publishing the removal announcement. */
    private static final String EVENTS_FIELD = ReactiveFileAttachmentsGenerator.EVENTS_FIELD;

    /** The row of the file being removed. */
    private static final String ROW = "row";

    /** The file-id column the metadata tables share. */
    private static final String ID_COLUMN = "id";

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
    ReactiveDetachMethods(final FileControllerGeneratorConfig config, final AttachmentShape shape) {

        this.config = config;
        this.shape = shape;
    }

    /**
     * Generates the three methods.
     *
     * @return {@code detach}, {@code detachAll} and {@code abandon}, in declaration order.
     */
    List<MethodSpec> methods() {

        return List.of(detachMethod(), detachAllMethod(), abandonMethod());
    }

    private MethodSpec detachMethod() {

        return MethodSpec.methodBuilder("detach")
            .addModifiers(Modifier.PUBLIC)
            .returns(ReactiveAttachmentTypes.monoOf(ClassName.get(Boolean.class)))
            .addParameter(ReactiveAttachmentTypes.parameter(config.ownerIdType(), ID_PARAM))
            .addParameter(ReactiveAttachmentTypes.parameter(TypeName.get(UUID.class), "fileId"))
            .addStatement(
                "return $N.selectOne($T.query("
                    + OWNER_CRITERIA
                    + ".and($S).is(fileId)), $T.class)\n"
                    + "    .flatMap(row -> $N($N, row).flatMap(this::$N)\n"
                    + "        .then($T.fromRunnable(() -> $L))\n"
                    + "        .thenReturn(true))\n"
                    + "    .defaultIfEmpty(false)",
                TEMPLATE_FIELD, ReactiveFileClassNames.QUERY, ReactiveFileClassNames.CRITERIA, OWNER_ID_COLUMN,
                ID_PARAM, ID_COLUMN, config.fileEntityType(), ABANDON, ID_PARAM, DELETE_OBJECTS, ReactorClassNames.MONO,
                removedEvent())
            .build();
    }

    private CodeBlock removedEvent() {

        final AttachmentRemovedEvent.Names names = new AttachmentRemovedEvent.Names(EVENTS_FIELD, config.ownerName(),
            config.pathSegment(), ID_PARAM, ROW, BUCKET_FIELD);

        if (shape.deduplicated()) {

            return AttachmentRemovedEvent.checksummedPublication(names);
        }
        return AttachmentRemovedEvent.publication(names);
    }

    // The owner's rows go and the objects come back: an owner's erasure deletes them only once its transaction
    // has committed, so a rollback keeps every row and every object. The rows are read whole before any is
    // deleted, because deleting while the select still streams would hold two statements on one connection.
    private MethodSpec detachAllMethod() {

        return MethodSpec.methodBuilder("detachAll")
            .addModifiers(Modifier.PUBLIC)
            .returns(abandonedType())
            .addParameter(ReactiveAttachmentTypes.parameter(config.ownerIdType(), ID_PARAM))
            .addStatement(
                "return $N.select($T.query("
                    + OWNER_CRITERIA
                    + "), $T.class)\n"
                    + "    .collectList()\n"
                    + "    .flatMapMany($T::fromIterable)\n"
                    + "    .concatMap(row -> $N($N, row))\n"
                    + "    .flatMapIterable($T.identity())\n"
                    + "    .collectList()",
                TEMPLATE_FIELD, ReactiveFileClassNames.QUERY, ReactiveFileClassNames.CRITERIA, OWNER_ID_COLUMN,
                ID_PARAM, config.fileEntityType(), ReactorClassNames.FLUX, ABANDON, ID_PARAM, Function.class)
            .build();
    }

    // Removes the row, the rows derived from it and its current marker, and answers the objects no row uses any
    // more; deleting them is the caller's, once every row is gone.
    private MethodSpec abandonMethod() {

        final CodeBlock.Builder objects = CodeBlock.builder().add(ReactiveDedupe.freedBy(shape, ROW));

        for (final DerivedAttachment derived: shape.derivations()) {

            objects.add(",\n            $N($T.class, $N, " + UPLOAD_CRITERIA + ", $T::getStorageKey)",
                ReactiveCurrentUploadMethods.REMOVE_ROWS, derived.fileEntityType(), derived.bucketConstant(),
                ReactiveFileClassNames.CRITERIA, OWNER_ID_COLUMN, ID_PARAM, SOURCE_ID_COLUMN,
                CodeBlock.of("row.getSourceId()"), derived.fileEntityType());
        }
        final CodeBlock released;

        if (shape.keepsCurrent()) {

            // The files derived from the removed upload go with it, and when it was the current one the owner
            // is left with none rather than pointed at rows that no longer exist.
            released = CodeBlock.of(
                ".then($N.getDatabaseClient().sql($S)\n            .bind($S, $N).bind($S, "
                    + "row.getSourceId())\n            .fetch()\n            .rowsUpdated())",
                TEMPLATE_FIELD, CurrentUploadQueries.of(config, shape).releaseSql(), OWNER_BINDING, ID_PARAM,
                SOURCE_PARAM);
        } else {

            released = CodeBlock.of("");
        }

        return MethodSpec.methodBuilder(ABANDON)
            .addModifiers(Modifier.PRIVATE)
            .returns(abandonedType())
            .addParameter(ReactiveAttachmentTypes.parameter(config.ownerIdType(), ID_PARAM))
            .addParameter(ReactiveAttachmentTypes.parameter(config.fileEntityType(), "row"))
            .addStatement("return $N.delete(row)$L\n    .thenMany($T.concat($L))\n    .collectList()", TEMPLATE_FIELD,
                released, ReactorClassNames.FLUX, objects.build())
            .build();
    }

    private static ParameterizedTypeName abandonedType() {

        return ReactiveAttachmentTypes
            .monoOf(ParameterizedTypeName.get(ClassName.get(List.class), ReactiveFileClassNames.FILE_REF));
    }
}
