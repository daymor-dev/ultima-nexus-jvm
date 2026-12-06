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
import java.util.Locale;

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.FieldSpec;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterSpec;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeName;
import com.squareup.javapoet.TypeSpec;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.storefile.AttachmentNames;
import dev.daymor.ultimanexus.jvm.processor.common.storefile.StoreFileConfig;
import dev.daymor.ultimanexus.jvm.processor.common.storefile.StoreFileConfigs;
import dev.daymor.ultimanexus.jvm.processor.java.spring.file.SpringFileClassNames;

/**
 * What the eraser of an owned entity does about the entity's {@code @StoreFile} attachments: it asks every
 * attachment service to remove the owner's files before the rows they hang off are erased, then deletes the
 * stored objects once the transaction has committed.
 *
 * <p>
 * Each attachment service removes the rows of its files, the rows derived from them and their dedupe
 * references, and hands back the objects nothing uses any more. Deleting those objects inside the
 * transaction would lose them for good when it rolls back, so the eraser leaves that to a hook that runs
 * after the commit. Attachments derived from another are not listed: their rows go with their source.
 * </p>
 *
 * {@snippet :
 *
 * OwnerEraserAttachments attachments = OwnerEraserAttachments.of(metadata, storeFileConfigs);
 * }
 *
 * @author Malcolm Rozé
 * @see    OwnerEraserGenerator
 * @since  0.9.0
 */
final class OwnerEraserAttachments {

    /** The blocking after-commit deletion hook. */
    static final ClassName AFTER_COMMIT_REMOVAL
        = ClassName.get("dev.daymor.ultimanexus.jvm.configuration.spring.file", "AfterCommitFileRemoval");

    /** The local holding the objects the removed files leave unused. */
    static final String ABANDONED = "abandoned";

    /** The loop variable naming one owned row. */
    static final String ROW_ID = "id";

    /** The field holding the object store. */
    static final String STORAGE_FIELD = "fileStoragePort";

    /** Returns the erasure. */
    static final String RETURN_VALUE = "return $L";

    /** Returns the number of rows erased. */
    static final String RETURN_ERASED = "return erased";

    /** The suffix of an uploaded attachment's generated write service. */
    private static final String ATTACHMENTS_SUFFIX = "FileAttachments";

    /** The attachments whose services the eraser calls. */
    private final List<ClassName> services;

    /** The object store the eraser deletes through. */
    private final ClassName storage;

    private OwnerEraserAttachments(final List<ClassName> services, final ClassName storage) {

        this.services = List.copyOf(services);
        this.storage = storage;
    }

    /**
     * Reads the attachments an owned entity declares.
     *
     * @param  metadata  the owned entity.
     * @param  storeFile the entity's declared attachments.
     * @param  reactive  whether the eraser, and so the attachment services it calls, are reactive.
     * @return           the attachments to erase; {@link #isEmpty()} when it declares none.
     */
    static OwnerEraserAttachments of(
        final EntityMetadata metadata, final StoreFileConfigs storeFile, final boolean reactive) {

        final List<ClassName> services = new ArrayList<>();

        for (final StoreFileConfig attachment: storeFile.uploadable()) {

            if (attachment.enabled()) {

                services.add(ClassName.get(metadata.packageName(),
                    AttachmentNames.stem(metadata.entitySimpleName(), attachment) + ATTACHMENTS_SUFFIX));
            }
        }

        if (reactive) {

            return new OwnerEraserAttachments(services, ReactiveFileClassNames.REACTIVE_FILE_STORAGE_PORT);
        }
        return new OwnerEraserAttachments(services, SpringFileClassNames.FILE_STORAGE_PORT);
    }

    boolean isEmpty() {

        return services.isEmpty();
    }

    /**
     * The constructor parameters the eraser gains: the object store, then each attachment service.
     *
     * @return the parameters; empty when the entity declares no attachment.
     */
    List<ParameterSpec> parameters() {

        if (isEmpty()) {

            return List.of();
        }
        final List<ParameterSpec> parameters = new ArrayList<>();
        parameters.add(OwnerEraserGenerator.param(storage, STORAGE_FIELD));

        for (final ClassName service: services) {

            parameters.add(OwnerEraserGenerator.param(service, fieldOf(service)));
        }
        return List.copyOf(parameters);
    }

    /**
     * Adds a field per constructor parameter to the eraser.
     *
     * @param type the eraser under construction.
     */
    void addFields(final TypeSpec.Builder type) {

        for (final ParameterSpec parameter: parameters()) {

            type.addField(FieldSpec.builder(parameter.type, parameter.name, Modifier.PRIVATE, Modifier.FINAL).build());
        }
    }

    /**
     * Assigns each parameter to its field, in the eraser's constructor.
     *
     * @param constructor the constructor under construction.
     */
    void assignTo(final MethodSpec.Builder constructor) {

        for (final ParameterSpec parameter: parameters()) {

            constructor.addParameter(parameter)
                .addStatement(OwnerEraserGenerator.ASSIGNMENT, parameter.name, parameter.name);
        }
    }

    /**
     * The statements removing the files of every owned row, given the ids of those rows.
     *
     * @param  idType the entity's id type.
     * @param  ids    the expression yielding the ids of the owner's rows.
     * @return        the statements, declaring the objects left unused in {@value #ABANDONED}.
     */
    CodeBlock detach(final TypeName idType, final CodeBlock ids) {

        final CodeBlock.Builder code = CodeBlock.builder()
            .addStatement("final $T $N = new $T<>()",
                ParameterizedTypeName.get(ClassName.get(List.class), SpringFileClassNames.FILE_REF), ABANDONED,
                ArrayList.class)
            .beginControlFlow("for (final $T $N: $L)", idType, ROW_ID, ids);

        for (final ClassName service: services) {

            code.addStatement("$N.addAll($N.detachAll($N))", ABANDONED, fieldOf(service), ROW_ID);
        }
        return code.endControlFlow().build();
    }

    /**
     * The eraser's constructor: each given parameter, then the object store and the attachment services.
     *
     * @param  parameters the constructor parameters the store itself needs.
     * @return            the constructor.
     */
    MethodSpec constructor(final ParameterSpec... parameters) {

        final MethodSpec.Builder constructor = MethodSpec.constructorBuilder().addModifiers(Modifier.PUBLIC);

        for (final ParameterSpec parameter: parameters) {

            constructor.addParameter(parameter)
                .addStatement(OwnerEraserGenerator.ASSIGNMENT, parameter.name, parameter.name);
        }
        assignTo(constructor);

        return constructor.build();
    }

    // The files are removed first, while the owner's rows still name them; the objects they leave unused are
    // deleted only after the transaction commits, so a rolled-back erasure loses nothing.
    CodeBlock erasing(final TypeName idType, final CodeBlock ids, final CodeBlock erasure) {

        if (isEmpty()) {

            return CodeBlock.builder().addStatement(RETURN_VALUE, erasure).build();
        }
        return CodeBlock.builder()
            .add(detach(idType, ids))
            .addStatement("final long erased = $L", erasure)
            .add(deleteAfterCommit())
            .addStatement(RETURN_ERASED)
            .build();
    }

    /**
     * The {@code List.of(...)} of the reactive attachment services' removal methods.
     *
     * @return the list expression.
     */
    CodeBlock detachers() {

        final List<CodeBlock> references = new ArrayList<>();

        for (final ClassName service: services) {

            references.add(CodeBlock.of("$N::detachAll", fieldOf(service)));
        }
        return CodeBlock.of("$T.of($L)", List.class, CodeBlock.join(references, ", "));
    }

    /**
     * The statement deleting the left-unused objects once the transaction has committed.
     *
     * @return the statement.
     */
    CodeBlock deleteAfterCommit() {

        return CodeBlock.builder()
            .addStatement("$T.schedule($N, $N)", AFTER_COMMIT_REMOVAL, STORAGE_FIELD, ABANDONED)
            .build();
    }

    private static String fieldOf(final ClassName service) {

        final String name = service.simpleName();

        return name.substring(0, 1).toLowerCase(Locale.ROOT) + name.substring(1);
    }
}
