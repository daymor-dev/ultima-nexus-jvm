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

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterSpec;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeName;

import dev.daymor.ultimanexus.jvm.processor.java.spring.file.AttachmentShape.DerivedAttachment;

/**
 * The methods of the blocking attachment service that remove files: {@code detach} for one file,
 * {@code detachAll} for every file of an owner's row, and the private {@code abandon} both share.
 *
 * <p>
 * {@code abandon} removes the file's row, the rows derived from it and its current marker, gives back the
 * file's dedupe reference, and returns the objects no row uses any more without deleting them. {@code detach}
 * deletes them at once; {@code detachAll} hands them back, because an owner's erasure deletes objects only
 * after its transaction has committed, so a rollback keeps every row and every object.
 * </p>
 *
 * {@snippet :
 *
 * builder.addMethods(new AttachmentDetachMethods(config, shape).methods());
 * }
 *
 * @author Malcolm Rozé
 * @see    FileAttachmentsGenerator
 * @since  0.9.0
 */
final class AttachmentDetachMethods {

    /** The repository field name. */
    private static final String REPO_FIELD = "fileRepository";

    /** The storage port field name. */
    private static final String PORT_FIELD = "fileStoragePort";

    /** The bucket constant name. */
    private static final String BUCKET_FIELD = "BUCKET";

    /** The owner id parameter name. */
    private static final String ID_PARAM = "id";

    /** The ledger field name of a deduplicating attachment. */
    private static final String BLOBS_FIELD = DerivedFileWrites.BLOBS_FIELD;

    /** Returns the list of objects whose rows were removed. */
    private static final String RETURN_ABANDONED = "return abandoned";

    /** Adds the object of the file being detached to the abandoned list. */
    private static final String ABANDON_OWN = "abandoned.add(new $T($N, file.getStorageKey()))";

    /** The private method removing one file's rows and returning the objects left unused. */
    private static final String ABANDON = "abandon";

    /** The list of objects left unused. */
    private static final String ABANDONED = "abandoned";

    /** The file being removed. */
    private static final String FILE_PARAM = "file";

    /** The row of the file {@code detach} removes, which its announcement is read from. */
    private static final String REMOVED = "removed";

    /** The field publishing the removal announcement. */
    private static final String EVENTS_FIELD = "events";

    /** The generator configuration. */
    private final FileControllerGeneratorConfig config;

    /** The attachment's shape. */
    private final AttachmentShape shape;

    /**
     * Creates the generator.
     *
     * @param config the attachment's storage and naming configuration.
     * @param shape  the attachment's shape.
     */
    AttachmentDetachMethods(final FileControllerGeneratorConfig config, final AttachmentShape shape) {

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
            .returns(TypeName.BOOLEAN)
            .addParameter(ParameterSpec.builder(config.ownerIdType(), ID_PARAM).addModifiers(Modifier.FINAL).build())
            .addParameter(ParameterSpec.builder(UUID.class, "fileId").addModifiers(Modifier.FINAL).build())
            .addStatement("final $T<$T> found = $N.findByOwnerIdAndId($N, fileId)", Optional.class,
                config.fileEntityType(), REPO_FIELD, ID_PARAM)
            .beginControlFlow("if (found.isEmpty())")
            .addStatement("return false")
            .endControlFlow()
            .addStatement("final $T $N = found.get()", config.fileEntityType(), REMOVED)
            .addStatement("$N($N, $N).forEach($N::delete)", ABANDON, ID_PARAM, REMOVED, PORT_FIELD)
            .addStatement("$L", removalAnnouncement())
            .addStatement("return true")
            .build();
    }

    // A deduplicating attachment records the checksum, so its removed file is announced with it, as it was stored.
    private CodeBlock removalAnnouncement() {

        final AttachmentRemovedEvent.Names names = new AttachmentRemovedEvent.Names(EVENTS_FIELD, config.ownerName(),
            config.pathSegment(), ID_PARAM, REMOVED, BUCKET_FIELD);

        if (shape.deduplicated()) {

            return AttachmentRemovedEvent.checksummedPublication(names);
        }
        return AttachmentRemovedEvent.publication(names);
    }

    // The owner's rows go and the objects come back: an owner's erasure deletes them only once its transaction
    // has committed, so a rollback keeps every row and every object.
    private MethodSpec detachAllMethod() {

        return MethodSpec.methodBuilder("detachAll")
            .addModifiers(Modifier.PUBLIC)
            .returns(ParameterizedTypeName.get(ClassName.get(List.class), SpringFileClassNames.FILE_REF))
            .addParameter(ParameterSpec.builder(config.ownerIdType(), ID_PARAM).addModifiers(Modifier.FINAL).build())
            .addStatement(DerivedFileWrites.ABANDONED_LIST, List.class, SpringFileClassNames.FILE_REF, ArrayList.class)
            .beginControlFlow("for (final $T file: $N.findByOwnerIdOrderByFilenameAsc($N))", config.fileEntityType(),
                REPO_FIELD, ID_PARAM)
            .addStatement("$N.addAll($N($N, file))", ABANDONED, ABANDON, ID_PARAM)
            .endControlFlow()
            .addStatement(RETURN_ABANDONED)
            .build();
    }

    // Removes the file's row, the rows derived from it and its current marker, and returns the objects no row
    // uses any more; deleting them is the caller's, after every row is gone.
    private MethodSpec abandonMethod() {

        final MethodSpec.Builder method = MethodSpec.methodBuilder(ABANDON)
            .addModifiers(Modifier.PRIVATE)
            .returns(ParameterizedTypeName.get(ClassName.get(List.class), SpringFileClassNames.FILE_REF))
            .addParameter(ParameterSpec.builder(config.ownerIdType(), ID_PARAM).addModifiers(Modifier.FINAL).build())
            .addParameter(
                ParameterSpec.builder(config.fileEntityType(), FILE_PARAM).addModifiers(Modifier.FINAL).build())
            .beginControlFlow("if (!$N.delete($N))", REPO_FIELD, FILE_PARAM)
            .addStatement("return $T.of()", List.class)
            .endControlFlow()
            .addStatement(DerivedFileWrites.ABANDONED_LIST, List.class, SpringFileClassNames.FILE_REF, ArrayList.class);
        addOwnObjectAbandonment(method);

        if (shape.keepsCurrent()) {

            // The files derived from the removed upload go with it, and when it was the current one the owner
            // is left with none rather than pointed at rows that no longer exist.
            method.addStatement("$N.$N($N, $N.getSourceId())", REPO_FIELD, CurrentUploadQueries.RELEASE, ID_PARAM,
                FILE_PARAM);

            for (final DerivedAttachment derived: shape.derivations()) {

                method.addCode(DerivedFileWrites.removalLoop(derived.fileEntityType(), derived.repositoryField(),
                    derived.bucketConstant(), CodeBlock.of("$N.getSourceId()", FILE_PARAM)));
            }
        }

        return method.addStatement(RETURN_ABANDONED).build();
    }

    // A deduplicating attachment gives its reference back first: the object is abandoned only when no other file
    // uses it, and a file stored before the attachment deduplicated has no checksum and owns its object.
    private void addOwnObjectAbandonment(final MethodSpec.Builder method) {

        if (shape.deduplicated()) {

            method.beginControlFlow("if ($N.release(file.getContentHash()))", BLOBS_FIELD)
                .addStatement(ABANDON_OWN, SpringFileClassNames.FILE_REF, BUCKET_FIELD)
                .endControlFlow();
            return;
        }
        method.addStatement(ABANDON_OWN, SpringFileClassNames.FILE_REF, BUCKET_FIELD);
    }
}
