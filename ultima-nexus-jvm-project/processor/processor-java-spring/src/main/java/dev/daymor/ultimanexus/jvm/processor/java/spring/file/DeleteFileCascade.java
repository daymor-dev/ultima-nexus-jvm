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
import java.util.Set;
import java.util.concurrent.Flow;
import java.util.function.Supplier;

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.JavaFile;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterSpec;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeName;
import com.squareup.javapoet.TypeSpec;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.storefile.AttachmentNames;
import dev.daymor.ultimanexus.jvm.processor.common.storefile.StoreFileConfig;
import dev.daymor.ultimanexus.jvm.processor.common.storefile.StoreFileConfigs;
import dev.daymor.ultimanexus.jvm.processor.java.spring.ReactorClassNames;

/**
 * What a generated service does so that deleting an entity also deletes the files attached to it: it takes the
 * object store and each attachment service as dependencies, and overrides the {@code cascadeDelete} seam of the
 * delete services to remove the attachments' rows in the delete's transaction and their stored objects after
 * its commit.
 *
 * <p>
 * The cascade is applied to the generated service file, so the service generators stay unaware of it. An entity
 * that declares no uploadable attachment, or that is soft-deleted (its row stays and may be restored, so its
 * files must too), gets {@link #none(EntityMetadata)}, which leaves the service untouched; so does a service
 * that implements none of the delete services owning the seam. Attachments derived from another are not
 * listed: their rows go with their source.
 * </p>
 *
 * {@snippet :
 *
 * DeleteFileCascade cascade = DeleteFileCascade.of(metadata, storeFiles);
 *
 * JavaFile service = cascade.applyTo(new ServiceClassGenerator(metadata, "proc.Name").generate());
 * }
 *
 * @author Malcolm Rozé
 * @see    AttachmentDetachMethods
 * @since  0.9.0
 */
public final class DeleteFileCascade {

    /** The suffix of an uploaded attachment's generated write service. */
    private static final String ATTACHMENTS_SUFFIX = "FileAttachments";

    /** The field holding the object store. */
    private static final String STORAGE_FIELD = "fileStoragePort";

    /** The id parameter of the seam. */
    private static final String ID_PARAM = "id";

    /** The delete parameter of the seam. */
    private static final String DELETE_PARAM = "delete";

    /** The seam the delete services call. */
    private static final String SEAM_NAME = "cascadeDelete";

    /** The blocking runtime helper. */
    private static final ClassName CASCADING_FILE_DELETE
        = ClassName.get("dev.daymor.ultimanexus.jvm.configuration.spring.file", "CascadingFileDelete");

    /** The reactive runtime helper. */
    private static final ClassName R2DBC_FILE_ERASURE
        = ClassName.get("dev.daymor.ultimanexus.jvm.infrastructure.r2dbc", "R2dbcFileErasure");

    /** The reactive object store. */
    private static final ClassName REACTIVE_FILE_STORAGE_PORT
        = SpringFileClassNames.FILE_STORAGE_PORT.peerClass("ReactiveFileStoragePort");

    /** The simple names of the delete services whose delete goes through the seam. */
    private static final Set<String> SEAM_OWNERS = Set.of("ServiceDeleteById", "ServiceDeleteAllById",
        "ServiceDeleteAllByIdOwned", "ReactiveServiceDeleteById", "ReactiveServiceWriteByIdOwned");

    /** The attachment services whose files go with the row. */
    private final List<ClassName> services;

    /** Whether the service, and so the attachment services it calls, are blocking or reactive. */
    private final Flavour flavour;

    /** The entity's id type. */
    private final TypeName idType;

    private DeleteFileCascade(final List<ClassName> services, final Flavour flavour, final TypeName idType) {

        this.services = List.copyOf(services);
        this.flavour = flavour;
        this.idType = idType;
    }

    /**
     * Cascades nothing.
     *
     * @param  metadata the entity.
     * @return          a cascade that leaves the service untouched.
     */
    public static DeleteFileCascade none(final EntityMetadata metadata) {

        return new DeleteFileCascade(List.of(), Flavour.BLOCKING, metadata.boxedIdType());
    }

    /**
     * Reads the attachments an entity declares.
     *
     * <p>
     * The attachment services are reactive exactly when the entity has the reactive REST input, so a reactive
     * service over another transport has no attachment service of its flavour to call and cascades nothing.
     * </p>
     *
     * @param  metadata  the entity.
     * @param  storeFile the entity's declared attachments.
     * @return           the cascade; {@link #isEmpty()} when the entity has no attachment to remove.
     */
    public static DeleteFileCascade of(final EntityMetadata metadata, final StoreFileConfigs storeFile) {

        final boolean reactive = metadata.adapterPlan().isReactive();

        if (metadata.softDelete() || reactive && !metadata.adapterPlan().hasReactiveRestInput()) {

            return none(metadata);
        }
        final List<ClassName> services = new ArrayList<>();

        for (final StoreFileConfig attachment: storeFile.uploadable()) {

            if (attachment.enabled()) {

                services.add(ClassName.get(metadata.packageName(),
                    AttachmentNames.stem(metadata.entitySimpleName(), attachment) + ATTACHMENTS_SUFFIX));
            }
        }

        if (reactive) {

            return new DeleteFileCascade(services, Flavour.REACTIVE, metadata.boxedIdType());
        }
        return new DeleteFileCascade(services, Flavour.BLOCKING, metadata.boxedIdType());
    }

    /**
     * Whether there is no attachment to remove with a deleted row.
     *
     * @return {@code true} when the cascade adds nothing.
     */
    public boolean isEmpty() {

        return services.isEmpty();
    }

    /**
     * Adds the object store, each attachment service and the seam override to the generated service.
     *
     * @param  service the generated service.
     * @return         the service with the cascade; the same file when there is nothing to cascade or the
     *                 service implements no delete service.
     */
    public JavaFile applyTo(final JavaFile service) {

        final TypeSpec type = service.typeSpec;

        if (isEmpty() || type.superinterfaces.stream().noneMatch(DeleteFileCascade::ownsSeam)) {

            return service;
        }
        final TypeSpec.Builder builder = type.toBuilder();
        final int constructorAt = indexOfConstructor(builder);
        final MethodSpec.Builder constructor = builder.methodSpecs.get(constructorAt).toBuilder();

        AttachmentFields.inject(builder, constructor, storage(), STORAGE_FIELD);

        for (final ClassName attachments: services) {

            AttachmentFields.inject(builder, constructor, attachments, AttachmentFields.fieldNameOf(attachments));
        }
        builder.methodSpecs.set(constructorAt, constructor.build());
        builder.addMethod(seam());

        return JavaFile.builder(service.packageName, builder.build()).indent("    ").skipJavaLangImports(true).build();
    }

    private static boolean ownsSeam(final TypeName superinterface) {

        return superinterface instanceof ParameterizedTypeName parameterized
            && SEAM_OWNERS.contains(parameterized.rawType.simpleName());
    }

    private static int indexOfConstructor(final TypeSpec.Builder builder) {

        for (int index = 0; index < builder.methodSpecs.size(); index++) {

            if (builder.methodSpecs.get(index).isConstructor()) {

                return index;
            }
        }
        throw new IllegalStateException("The generated service declares no constructor");
    }

    private MethodSpec seam() {

        final List<CodeBlock> references = new ArrayList<>();

        for (final ClassName attachments: services) {

            references.add(CodeBlock.of("$N::detachAll", AttachmentFields.fieldNameOf(attachments)));
        }
        final CodeBlock detachers = CodeBlock.of("$T.of($L)", List.class, CodeBlock.join(references, ", "));
        final MethodSpec.Builder method = MethodSpec.methodBuilder(SEAM_NAME)
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .addParameter(ParameterSpec.builder(idType, ID_PARAM).addModifiers(Modifier.FINAL).build());

        if (flavour == Flavour.REACTIVE) {

            final TypeName completion
                = ParameterizedTypeName.get(ClassName.get(Flow.Publisher.class), ClassName.get(Void.class));

            return method.returns(completion)
                .addParameter(ParameterSpec
                    .builder(ParameterizedTypeName.get(ClassName.get(Supplier.class), completion), DELETE_PARAM)
                    .addModifiers(Modifier.FINAL)
                    .build())
                .addStatement("return $T.toFlow($T.cascade($N, $N, $L, $T.toMono($N.get())))",
                    ReactorClassNames.REACTOR_FLOW, R2DBC_FILE_ERASURE, STORAGE_FIELD, ID_PARAM, detachers,
                    ReactorClassNames.REACTOR_FLOW, DELETE_PARAM)
                .build();
        }
        return method.returns(TypeName.VOID)
            .addParameter(ParameterSpec.builder(Runnable.class, DELETE_PARAM).addModifiers(Modifier.FINAL).build())
            .addStatement("$T.run($N, $N, $L, $N)", CASCADING_FILE_DELETE, STORAGE_FIELD, ID_PARAM, detachers,
                DELETE_PARAM)
            .build();
    }

    private TypeName storage() {

        if (flavour == Flavour.REACTIVE) {

            return REACTIVE_FILE_STORAGE_PORT;
        }
        return SpringFileClassNames.FILE_STORAGE_PORT;
    }

    /** Whether the service is blocking or reactive. */
    private enum Flavour {

        /** The blocking services. */
        BLOCKING,

        /** The reactive services. */
        REACTIVE
    }
}
