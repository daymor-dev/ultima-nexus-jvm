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
import com.squareup.javapoet.TypeSpec;

import dev.daymor.ultimanexus.jvm.processor.java.spring.ReactorClassNames;
import dev.daymor.ultimanexus.jvm.processor.java.spring.file.AttachmentFields;
import dev.daymor.ultimanexus.jvm.processor.java.spring.file.AttachmentShape;
import dev.daymor.ultimanexus.jvm.processor.java.spring.file.AttachmentStoredEvent;
import dev.daymor.ultimanexus.jvm.processor.java.spring.file.FileControllerGeneratorConfig;

/**
 * Emits the deduplication of a reactive attachment declaring {@code dedupe = Dedupe.CHECKSUM}.
 *
 * <p>
 * The upload streams to the store through a hashing publisher, so the checksum is known the moment the store has
 * consumed the bytes and nothing is read twice. The ledger of shared objects then settles which object holds the
 * content: the upload's own, when it created the ledger row, or the one that exists, in which case the object just
 * written is dropped at once. Every file keeps its own row; each reference is given back by a removal, a replacement
 * of a {@code single} attachment, an owner's erasure or the undo of a failed write, and the object goes with the last
 * one. The ledger of a {@code @TenantScoped} entity's attachment is the tenant's own (see {@code R2dbcContentBlobs}).
 * </p>
 *
 * {@snippet :
 *
 * ReactiveDedupe.inject(service, constructor, shape);
 * }
 *
 * @author Malcolm Rozé
 * @see    ReactiveFileAttachmentsGenerator
 * @since  0.9.0
 */
final class ReactiveDedupe {

    /** The field holding the ledger. */
    static final String BLOBS_FIELD = "blobs";

    /** The constant naming the ledger table. */
    private static final String BLOB_TABLE_FIELD = "BLOB_TABLE";

    /** The local holding the hashed bytes of one write. */
    private static final String HASHED = "hashed";

    /** Logs the row the chain recorded. */
    private static final String LOG_ROW = "    .map(row -> $N.row(fileId, row))\n";

    /** The method giving back a file's reference on its shared object. */
    private static final String SHARED_OBJECT = "sharedObject";

    private ReactiveDedupe() {

        // Not instantiable
    }

    /**
     * Declares the ledger and the table it lives in; nothing for an attachment storing every upload as an object of
     * its own.
     *
     * <p>
     * The tenant seam, when a tenant owns the attachment, must already be injected: the ledger is built over it.
     * </p>
     *
     * @param builder     the generated service.
     * @param constructor its constructor.
     * @param shape       the attachment's shape.
     */
    static
        void inject(final TypeSpec.Builder builder, final MethodSpec.Builder constructor, final AttachmentShape shape) {

        if (!shape.deduplicated()) {

            return;
        }
        builder.addField(AttachmentFields.constant(BLOB_TABLE_FIELD, shape.blobTable()))
            .addField(FieldSpec
                .builder(ReactiveFileClassNames.R2DBC_CONTENT_BLOBS, BLOBS_FIELD, Modifier.PRIVATE, Modifier.FINAL)
                .build());
        final String client = ReactiveFileAttachmentsGenerator.TEMPLATE_FIELD + ".getDatabaseClient()";

        switch (shape.tenancy()) {

            case ROW_LEVEL -> constructor.addStatement("this.$N = $T.rowLevel($L, $N, $N)", BLOBS_FIELD,
                ReactiveFileClassNames.R2DBC_CONTENT_BLOBS, client, BLOB_TABLE_FIELD, ReactiveTenantKeys.TENANCY_FIELD);

            case SCHEMA -> constructor.addStatement("this.$N = $T.schemaPerTenant($L, $N, $N)", BLOBS_FIELD,
                ReactiveFileClassNames.R2DBC_CONTENT_BLOBS, client, BLOB_TABLE_FIELD, ReactiveTenantKeys.TENANCY_FIELD);

            default -> constructor.addStatement("this.$N = new $T($L, $N)", BLOBS_FIELD,
                ReactiveFileClassNames.R2DBC_CONTENT_BLOBS, client, BLOB_TABLE_FIELD);
        }
    }

    /**
     * The statement hashing the bytes of a write, declared before its chain.
     *
     * @param  shape the attachment's shape.
     * @return       the declaration of {@code hashed}, nothing for an attachment that does not deduplicate.
     */
    static CodeBlock hashing(final AttachmentShape shape) {

        if (!shape.deduplicated()) {

            return CodeBlock.of("");
        }
        return CodeBlock.builder()
            .addStatement("final $T $N = $T.of(content)", ReactiveFileClassNames.HASHED_CONTENT, HASHED,
                ReactiveFileClassNames.HASHED_CONTENT)
            .build();
    }

    /**
     * The chain storing the hashed bytes, settling the ledger and recording the row.
     *
     * @param  fileEntity the generated metadata entity, whose last constructor argument is the checksum.
     * @return            the chain, ending with the row logged, without a trailing newline.
     */
    private static CodeBlock writeChain(final ClassName fileEntity) {

        return CodeBlock.builder()
            .add("$T.$N($N.store($T.of($N, key, contentType, $N.content())))\n", ReactorClassNames.REACTOR_FLOW,
                ReactorClassNames.TO_FLUX, ReactiveFileAttachmentsGenerator.PORT_FIELD,
                ReactiveFileClassNames.REACTIVE_FILE_STORAGE_REQUEST, ReactiveFileAttachmentsGenerator.BUCKET_FIELD,
                HASHED)
            .add("    .then($T.defer(() -> $N.claim($N.checksum(), key)))\n", ReactorClassNames.MONO, BLOBS_FIELD,
                HASHED)
            .add("    .flatMap(claim -> {\n")
            .add("        final $T candidate = new $T($N, key);\n", ReactiveFileClassNames.FILE_REF,
                ReactiveFileClassNames.FILE_REF, ReactiveFileAttachmentsGenerator.BUCKET_FIELD)
            .add("        $N.hold($N.checksum(), new $T($N, claim.storageKey()), candidate);\n",
                ReactiveFileAttachmentsGenerator.LOG_PARAM, HASHED, ReactiveFileClassNames.FILE_REF,
                ReactiveFileAttachmentsGenerator.BUCKET_FIELD)
            .add("        return (claim.created() ? $T.<$T>empty() : $T.$N($N.delete(candidate)).then())\n",
                ReactorClassNames.MONO, Void.class, ReactorClassNames.REACTOR_FLOW, ReactorClassNames.TO_FLUX,
                ReactiveFileAttachmentsGenerator.PORT_FIELD)
            .add(
                "            .then($T.defer(() -> $N.insert(new $T(fileId, $N, $N, claim.storageKey(), filename, "
                    + "contentType, storedLength.getAsLong(), $N.checksum()))));\n",
                ReactorClassNames.MONO, ReactiveFileAttachmentsGenerator.TEMPLATE_FIELD, fileEntity,
                ReactiveFileAttachmentsGenerator.ID_PARAM, ReactiveFileAttachmentsGenerator.SOURCE_PARAM, HASHED)
            .add("    })\n")
            .add(LOG_ROW, ReactiveFileAttachmentsGenerator.LOG_PARAM)
            .build();
    }

    /**
     * The chain storing the bytes and recording the row: hashed and settled by the ledger when the attachment
     * deduplicates, otherwise one object per upload.
     *
     * @param  shape      the attachment's shape.
     * @param  fileEntity the generated metadata entity.
     * @return            the chain, ending with the row logged.
     */
    static CodeBlock storeAndRecord(final AttachmentShape shape, final ClassName fileEntity) {

        if (shape.deduplicated()) {

            return writeChain(fileEntity);
        }
        return CodeBlock.builder()
            .add("$T.$N($N.store($T.of($N, key, contentType, content)))\n", ReactorClassNames.REACTOR_FLOW,
                ReactorClassNames.TO_FLUX, ReactiveFileAttachmentsGenerator.PORT_FIELD,
                ReactiveFileClassNames.REACTIVE_FILE_STORAGE_REQUEST, ReactiveFileAttachmentsGenerator.BUCKET_FIELD)
            .add(
                "    .then($T.defer(() -> $N.insert(new $T(fileId, $N, $N, key, filename, contentType, "
                    + "storedLength.getAsLong()))))\n",
                ReactorClassNames.MONO, ReactiveFileAttachmentsGenerator.TEMPLATE_FIELD, fileEntity,
                ReactiveFileAttachmentsGenerator.ID_PARAM, ReactiveFileAttachmentsGenerator.SOURCE_PARAM)
            .add(LOG_ROW, ReactiveFileAttachmentsGenerator.LOG_PARAM)
            .build();
    }

    /**
     * The format announcing the stored file, carrying the checksum when the attachment deduplicates.
     *
     * @param  shape the attachment's shape.
     * @return       the format.
     */
    static String publishFormat(final AttachmentShape shape) {

        if (shape.deduplicated()) {

            return AttachmentStoredEvent.REACTIVE_CHECKSUMMED_FORMAT;
        }
        return AttachmentStoredEvent.REACTIVE_PUBLISH_FORMAT;
    }

    /**
     * The step of an undo giving back every reference the write took, deleting each object that was the last one's.
     *
     * @return the chain, to follow the deletion of the rows and the unclaimed objects.
     */
    static CodeBlock giveBackReferences() {

        return CodeBlock.of(
            ".thenMany($T.fromIterable($N.references()).concatMap(held -> $N.release(held.checksum())\n"
                + "    .filter($T::booleanValue)\n"
                + "    .flatMap(last -> $T.$N($N.delete(held.object())).then())))",
            ReactorClassNames.FLUX, ReactiveFileAttachmentsGenerator.LOG_PARAM, BLOBS_FIELD, Boolean.class,
            ReactorClassNames.REACTOR_FLOW, ReactorClassNames.TO_FLUX, ReactiveFileAttachmentsGenerator.PORT_FIELD);
    }

    /**
     * The expression naming the objects a removed file frees: its own when nothing else shares it.
     *
     * @param  shape the attachment's shape.
     * @param  row   the variable holding the removed file's row.
     * @return       a {@code Flux<FileRef>}.
     */
    static CodeBlock freedBy(final AttachmentShape shape, final String row) {

        if (shape.deduplicated()) {

            return CodeBlock.of("$N($N)", SHARED_OBJECT, row);
        }
        return CodeBlock.of("$T.just(new $T($N, $N.getStorageKey()))", ReactorClassNames.FLUX,
            ReactiveFileClassNames.FILE_REF, ReactiveFileAttachmentsGenerator.BUCKET_FIELD, row);
    }

    /**
     * The helpers a deduplicating attachment's removals call.
     *
     * @param  config the attachment's configuration.
     * @param  shape  the attachment's shape.
     * @return        the helpers, none for an attachment that does not deduplicate; the removal of the rows of one
     *                upload only for an attachment keeping one file, the only caller of it.
     */
    static List<MethodSpec> helpers(final FileControllerGeneratorConfig config, final AttachmentShape shape) {

        if (!shape.deduplicated()) {

            return List.of();
        }
        final ParameterizedTypeName refs
            = ParameterizedTypeName.get(ReactorClassNames.FLUX, ReactiveFileClassNames.FILE_REF);
        final MethodSpec shared = MethodSpec.methodBuilder(SHARED_OBJECT)
            .addModifiers(Modifier.PRIVATE)
            .returns(refs)
            .addParameter(ReactiveAttachmentTypes.parameter(config.fileEntityType(), "row"))
            .addStatement("final $T object = new $T($N, row.getStorageKey())", ReactiveFileClassNames.FILE_REF,
                ReactiveFileClassNames.FILE_REF, ReactiveFileAttachmentsGenerator.BUCKET_FIELD)
            .beginControlFlow("if (row.getContentHash() == null)")
            .addStatement("return $T.just(object)", ReactorClassNames.FLUX)
            .endControlFlow()
            .addStatement("return $N.release(row.getContentHash()).filter($T::booleanValue).map(last -> object).flux()",
                BLOBS_FIELD, Boolean.class)
            .build();

        if (!shape.single()) {

            return List.of(shared);
        }
        final MethodSpec own = MethodSpec.methodBuilder("removeOwnRows")
            .addModifiers(Modifier.PRIVATE)
            .returns(refs)
            .addParameter(ReactiveAttachmentTypes.parameter(ReactiveFileClassNames.CRITERIA, "criteria"))
            .addStatement(
                "return $N.select($T.query(criteria), $T.class).collectList()\n"
                    + "    .flatMapMany($T::fromIterable)\n"
                    + "    .concatMap(removed -> $N.delete(removed).thenMany($N(removed)))",
                ReactiveFileAttachmentsGenerator.TEMPLATE_FIELD, ReactiveFileClassNames.QUERY, config.fileEntityType(),
                ReactorClassNames.FLUX, ReactiveFileAttachmentsGenerator.TEMPLATE_FIELD, SHARED_OBJECT)
            .build();
        return List.of(shared, own);
    }
}
