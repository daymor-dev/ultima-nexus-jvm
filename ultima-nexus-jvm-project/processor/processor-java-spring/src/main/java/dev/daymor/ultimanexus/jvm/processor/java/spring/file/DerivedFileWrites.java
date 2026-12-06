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

package dev.daymor.ultimanexus.jvm.processor.java.spring.file;

import java.util.UUID;

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterSpec;
import com.squareup.javapoet.TypeName;

import dev.daymor.ultimanexus.jvm.processor.java.spring.file.AttachmentShape.DerivedAttachment;

/**
 * The blocking writes of derived files, shared by the generated attachment service and the generated
 * background derivation.
 *
 * <p>
 * A file derived inside an upload and one derived by a background job are stored and recorded exactly the
 * same way — the object first, then its row, both logged so a failure takes them back — and removed the same
 * way, rows before objects. Generating both from one place is what keeps the two paths from drifting: a
 * derived file recorded by the job is indistinguishable from one recorded by the upload, which is what lets
 * the upload's replacement and removal logic take either with it.
 * </p>
 *
 * <p>
 * The generated code names the class it lands in by convention: the storage port is the
 * {@code fileStoragePort} field, the owner id the {@code id} variable, the upload identifier
 * {@code sourceId}, and each derived attachment's repository and bucket the members its
 * {@link DerivedAttachment} names.
 * </p>
 *
 * {@snippet :
 *
 * builder.addMethod(DerivedFileWrites.recordMethod(config.ownerIdType(), derived));
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class DerivedFileWrites {

    /** Declares the list of objects whose rows were removed. */
    public static final String ABANDONED_LIST = "final $T<$T> abandoned = new $T<>()";

    /** The statement deleting abandoned objects once their rows are gone. */
    public static final String DELETE_ABANDONED = "abandoned.forEach($N::delete)";

    /** The storage port field name. */
    static final String PORT_FIELD = "fileStoragePort";

    /** The owner id variable name. */
    static final String ID_PARAM = "id";

    /** The upload identifier every row an upload records carries. */
    static final String SOURCE_PARAM = "sourceId";

    /** The write-record variable name. */
    static final String WRITES_PARAM = "writes";

    /** The field holding the ledger of the objects the deduplicated files share. */
    static final String BLOBS_FIELD = "blobs";

    /** Adds a removed row's object to the abandoned list. */
    private static final String ABANDON = "abandoned.add(new $T($N, row.getStorageKey()))";

    private DerivedFileWrites() {

        // Not instantiable
    }

    /**
     * The private method storing and recording one derived file against an owner and an upload.
     *
     * @param  ownerIdType the owning entity's id type.
     * @param  derived     the derived attachment the file belongs to.
     * @return             the method, named {@link DerivedAttachment#recordMethod()}.
     */
    public static MethodSpec recordMethod(final TypeName ownerIdType, final DerivedAttachment derived) {

        return MethodSpec.methodBuilder(derived.recordMethod())
            .addModifiers(Modifier.PRIVATE)
            .returns(derived.fileEntityType())
            .addParameter(ParameterSpec.builder(SpringFileClassNames.FILE_WRITES, WRITES_PARAM)
                .addModifiers(Modifier.FINAL)
                .build())
            .addParameter(ParameterSpec.builder(ownerIdType, ID_PARAM).addModifiers(Modifier.FINAL).build())
            .addParameter(ParameterSpec.builder(UUID.class, SOURCE_PARAM).addModifiers(Modifier.FINAL).build())
            .addParameter(ParameterSpec.builder(SpringFileClassNames.DERIVED_FILE, "derived")
                .addModifiers(Modifier.FINAL)
                .build())
            .addStatement("final $T key = $N.store($N, $N, derived.asUpload())", String.class, WRITES_PARAM, PORT_FIELD,
                derived.bucketConstant())
            .addStatement(
                "return $N.record(() -> $N.save(new $T($N, $N, key, derived.name(), derived.contentType(), "
                    + "derived.size())), $N::delete)",
                WRITES_PARAM, derived.repositoryField(), derived.fileEntityType(), ID_PARAM, SOURCE_PARAM,
                derived.repositoryField())
            .build();
    }

    /**
     * The loop removing the rows one upload recorded in one table, collecting their objects in
     * {@code abandoned} for deletion once every row is gone.
     *
     * @param  entityType the table's metadata entity.
     * @param  repository the field holding the table's repository.
     * @param  bucket     the constant holding the table's bucket.
     * @param  sourceId   the expression yielding the upload identifier.
     * @return            the loop; {@code abandoned} must be declared before it, with {@link #ABANDONED_LIST}.
     */
    public static CodeBlock removalLoop(
        final ClassName entityType, final String repository, final String bucket, final CodeBlock sourceId) {

        return removalLoopOpening(entityType, repository, sourceId)
            .addStatement(ABANDON, SpringFileClassNames.FILE_REF, bucket)
            .endControlFlow()
            .endControlFlow()
            .build();
    }

    /**
     * The loop removing the rows one upload recorded in one table whose files share objects by content,
     * collecting in {@code abandoned} the objects to delete once every row is gone.
     *
     * <p>
     * Each removed row gives back its reference through the {@code blobs} field first, and its object is
     * collected only when no other file uses it; a row stored before the attachment deduplicated has no
     * checksum, and its object is its own.
     * </p>
     *
     * @param  entityType the table's metadata entity.
     * @param  repository the field holding the table's repository.
     * @param  bucket     the constant holding the table's bucket.
     * @param  sourceId   the expression yielding the upload identifier.
     * @return            the loop; {@code abandoned} must be declared before it, with {@link #ABANDONED_LIST}.
     */
    public static CodeBlock releasingRemovalLoop(
        final ClassName entityType, final String repository, final String bucket, final CodeBlock sourceId) {

        return removalLoopOpening(entityType, repository, sourceId)
            .beginControlFlow("if ($N.release(row.getContentHash()))", BLOBS_FIELD)
            .addStatement(ABANDON, SpringFileClassNames.FILE_REF, bucket)
            .endControlFlow()
            .endControlFlow()
            .endControlFlow()
            .build();
    }

    private static CodeBlock.Builder removalLoopOpening(
        final ClassName entityType, final String repository, final CodeBlock sourceId) {

        return CodeBlock.builder()
            .beginControlFlow("for (final $T row: $N.$N($N, $L))", entityType, repository,
                CurrentUploadQueries.FIND_BY_SOURCE, ID_PARAM, sourceId)
            .beginControlFlow("if ($N.delete(row))", repository);
    }

    /**
     * The block running every undo step {@code writes} logged, inside the {@code catch} of an
     * {@code exception}.
     *
     * <p>
     * Every step runs whatever the previous one did: a removal that fails is attached to the failure that
     * interrupted the write rather than replacing it, so the caller still learns why the write failed.
     * </p>
     *
     * @return the block; the caller rethrows {@code exception} after it.
     */
    public static CodeBlock undoAll() {

        return CodeBlock.builder()
            .beginControlFlow("for (final $T step: $N.undoSteps())", Runnable.class, WRITES_PARAM)
            .beginControlFlow("try")
            .addStatement("step.run()")
            .nextControlFlow("catch (final $T ignored)", RuntimeException.class)
            .addStatement("exception.addSuppressed(ignored)")
            .endControlFlow()
            .endControlFlow()
            .build();
    }
}
