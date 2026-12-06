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
import java.util.function.Consumer;

import javax.annotation.processing.Generated;
import javax.lang.model.element.Modifier;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.JavaFile;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeName;
import com.squareup.javapoet.TypeSpec;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.FrontendViewModel;
import dev.daymor.ultimanexus.jvm.processor.common.storefile.AttachmentNames;
import dev.daymor.ultimanexus.jvm.processor.common.storefile.DataSizeLiteral;
import dev.daymor.ultimanexus.jvm.processor.common.storefile.StoreFileConfig;
import dev.daymor.ultimanexus.jvm.processor.common.storefile.StoreFileConfigs;
import dev.daymor.ultimanexus.jvm.processor.java.spring.file.FileOwnershipGate;
import dev.daymor.ultimanexus.jvm.processor.java.spring.file.RowScope;

/**
 * Emits the {@code {Entity}FrontendAttachmentAccessor} a generated screen adds a file to an attachment through.
 *
 * <p>
 * One accessor per entity with an attachment clients may write to. On the service binding it holds the
 * entity's generated {@code {Entity}<Name>FileAttachments} beans, so a file added on a screen goes through the
 * same declared limits, inspectors and derivations as one uploaded to the REST endpoint; on the client binding
 * it sends the file through the typed client's upload method. An attachment the server computes from another
 * one is never offered. On the service binding, a screen adding a file to a row of an entity declaring an owner or
 * a tenant scope first reads the row through the entity's own service, narrowed to the rows only the owner may
 * change and confined to the caller's tenant, exactly as the REST upload does, so a row out of the caller's reach is
 * refused as a missing one.
 * </p>
 *
 * <p>
 * A screen bound to a reactive service is not offered uploads: its attachment service answers with a publisher,
 * and the screens hand the file over from a blocking request thread. The REST upload endpoint and the Compose
 * client still write to those attachments.
 * </p>
 *
 * {@snippet :
 *
 * if (FrontendAttachmentAccessorGenerator.applies(binding, storeFiles)) {
 *
 *     sink.add(new FrontendAttachmentAccessorGenerator(metadata, "proc.Name", binding, storeFiles,
 *         "com.example.frontend", "RecordingFrontendAttachmentAccessor").generate());
 * }
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class FrontendAttachmentAccessorGenerator {

    /** A field assignment from the parameter of the same name. */
    private static final String ASSIGN = "this.$N = $N";

    /** Opens an immutable list literal. */
    private static final String LIST_OF = "$T.of(";

    /** The client-binding transport field. */
    private static final String TRANSPORT_FIELD = "transport";

    /** The suffix of each service-binding attachment bean's field. */
    private static final String ATTACHMENTS_FIELD_SUFFIX = "Attachments";

    /** The suffix of the generated attachment service. */
    private static final String ATTACHMENTS_TYPE_SUFFIX = "FileAttachments";

    /** The id parameter. */
    private static final String ID = "id";

    /** The attachment-name parameter. */
    private static final String ATTACHMENT = "attachment";

    /** The file parameter. */
    private static final String FILE = "file";

    /** The typed-client body local. */
    private static final String BODY = "body";

    /** The entity under generation. */
    private final EntityMetadata metadata;

    /** The originating processor name. */
    private final String processorName;

    /** The data binding the screens use. */
    private final FrontendBinding binding;

    /** The attachments a person may add a file to. */
    private final List<StoreFileConfig> uploadable;

    /** The package the accessor is emitted into. */
    private final String packageName;

    /** The accessor's simple name. */
    private final String simpleName;

    /** The owner check a file added on a screen passes before it is stored. */
    private final FileOwnershipGate gate;

    /**
     * Creates the generator for one entity.
     *
     * @param metadata      the entity metadata.
     * @param processorName the originating processor name.
     * @param binding       the data binding the screens use.
     * @param storeFiles    the entity's attachments.
     * @param packageName   the package the accessor is emitted into.
     * @param simpleName    the accessor's simple name.
     */
    FrontendAttachmentAccessorGenerator(
        final EntityMetadata metadata, final String processorName, final FrontendBinding binding,
        final StoreFileConfigs storeFiles, final String packageName, final String simpleName) {

        this.metadata = metadata;
        this.processorName = processorName;
        this.binding = binding;
        this.uploadable = writableAttachments(storeFiles);
        this.packageName = packageName;
        this.simpleName = simpleName;
        this.gate = new FileOwnershipGate(RowScope.of(metadata));
    }

    /**
     * Whether the entity's screens offer uploads at all.
     *
     * @param  binding    the data binding the screens use.
     * @param  storeFiles the entity's attachments.
     * @return            {@code true} when an attachment clients may write to exists and the binding is blocking.
     */
    static boolean applies(final FrontendBinding binding, final StoreFileConfigs storeFiles) {

        return !binding.reactiveBound() && !writableAttachments(storeFiles).isEmpty();
    }

    /**
     * Generates the accessor.
     *
     * @return the generated file.
     */
    JavaFile generate() {

        final TypeName idType = metadata.boxedIdType();
        final TypeSpec.Builder type = TypeSpec.classBuilder(simpleName)
            .addModifiers(Modifier.PUBLIC, Modifier.FINAL)
            .addAnnotation(AnnotationSpec.builder(Generated.class).addMember("value", "$S", processorName).build())
            .addAnnotation(FrontendClassNames.COMPONENT)
            .addSuperinterface(ParameterizedTypeName.get(FrontendClassNames.FRONTEND_ATTACHMENT_ACCESSOR, idType));
        final MethodSpec.Builder constructor = MethodSpec.constructorBuilder().addModifiers(Modifier.PUBLIC);

        if (binding.clientBound()) {

            type.addField(FrontendClassNames.CLIENT_TRANSPORT, TRANSPORT_FIELD, Modifier.PRIVATE, Modifier.FINAL);
            constructor.addParameter(FrontendClassNames.CLIENT_TRANSPORT, TRANSPORT_FIELD, Modifier.FINAL)
                .addStatement(ASSIGN, TRANSPORT_FIELD, TRANSPORT_FIELD);
        } else {

            for (final StoreFileConfig attachment: uploadable) {

                type.addField(attachmentsType(attachment), fieldOf(attachment), Modifier.PRIVATE, Modifier.FINAL);
                constructor.addParameter(attachmentsType(attachment), fieldOf(attachment), Modifier.FINAL)
                    .addStatement(ASSIGN, fieldOf(attachment), fieldOf(attachment));
            }
            gate.inject(type, constructor);
        }
        type.addMethod(constructor.build()).addMethod(attachments()).addMethod(attach(idType));

        if (binding.clientBound()) {

            type.addMethod(clientFileOf());
        }
        return JavaFile.builder(packageName, type.build()).indent("    ").skipJavaLangImports(true).build();
    }

    private MethodSpec attachments() {

        final CodeBlock.Builder list = CodeBlock.builder().add(LIST_OF, FrontendClassNames.LIST);

        for (int i = 0; i < uploadable.size(); i++) {

            final StoreFileConfig attachment = uploadable.get(i);

            if (i > 0) {

                list.add(",\n");
            }
            list.add("new $T($S, $S, $L, $LL)", FrontendClassNames.UI_ATTACHMENT, attachment.name(),
                FrontendViewModel.labelOf(attachment.name()), contentTypes(attachment),
                DataSizeLiteral.toBytes(attachment.maxSize()));
        }

        return MethodSpec.methodBuilder("attachments")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(ParameterizedTypeName.get(FrontendClassNames.LIST, FrontendClassNames.UI_ATTACHMENT))
            .addStatement("return $L", list.add(")").build())
            .build();
    }

    private static CodeBlock contentTypes(final StoreFileConfig attachment) {

        final CodeBlock.Builder types = CodeBlock.builder().add(LIST_OF, FrontendClassNames.LIST);

        for (int i = 0; i < attachment.contentTypes().size(); i++) {

            if (i > 0) {

                types.add(", ");
            }
            types.add("$S", attachment.contentTypes().get(i));
        }
        return types.add(")").build();
    }

    // The service binding hands the file to the attachment service in-process, past the REST routes and their owner
    // and tenant check, so it asks the entity's service itself whether the caller may change the row. The client
    // binding sends the file to those routes, which check it.
    private MethodSpec attach(final TypeName idType) {

        final CodeBlock.Builder body = CodeBlock.builder();

        if (!binding.clientBound() && gate.applies()) {

            body.add(gate.writableCheck(FileOwnershipGate.SERVICE_FIELD, ID));
        }
        body.beginControlFlow("switch ($N)", ATTACHMENT);

        for (final StoreFileConfig attachment: uploadable) {

            body.addStatement("case $S -> $L", attachment.name(), store(attachment));
        }
        body.addStatement("default -> throw new $T($S + $N)", ClassName.get(IllegalArgumentException.class),
            metadata.entitySimpleName() + " has no attachment a file can be added to named ", ATTACHMENT)
            .endControlFlow();

        return MethodSpec.methodBuilder("attach")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .addParameter(idType, ID, Modifier.FINAL)
            .addParameter(ClassName.get(String.class), ATTACHMENT, Modifier.FINAL)
            .addParameter(FrontendClassNames.UPLOADED_FILE, FILE, Modifier.FINAL)
            .addCode(body.build())
            .build();
    }

    private CodeBlock store(final StoreFileConfig attachment) {

        if (binding.clientBound()) {

            return CodeBlock.of("upload($N, $N -> new $T($N).$L($N, $N))", FILE, BODY, binding.clientType(),
                TRANSPORT_FIELD, AttachmentMethodNames.of(attachment).upload(), ID, BODY);
        }
        return CodeBlock.of("$N.attach($N, $N)", fieldOf(attachment), ID, FILE);
    }

    // The typed client reads the stream as it sends it; the file is closed here whether the upload was taken
    // or refused, and a failure to close is reported rather than lost.
    private MethodSpec clientFileOf() {

        return MethodSpec.methodBuilder("upload")
            .addModifiers(Modifier.PRIVATE, Modifier.STATIC)
            .addParameter(FrontendClassNames.UPLOADED_FILE, FILE, Modifier.FINAL)
            .addParameter(ParameterizedTypeName.get(ClassName.get(Consumer.class), FrontendClassNames.CLIENT_FILE),
                "send", Modifier.FINAL)
            .beginControlFlow("try ($T $N = $T.of($N.filename(), $N.contentType(), $N.openStream(), $N.size()))",
                FrontendClassNames.CLIENT_FILE, BODY, FrontendClassNames.CLIENT_FILE, FILE, FILE, FILE, FILE)
            .addStatement("send.accept($N)", BODY)
            .nextControlFlow("catch (final $T closing)", FrontendClassNames.IO_EXCEPTION)
            .addStatement("throw new $T(closing)", FrontendClassNames.UNCHECKED_IO_EXCEPTION)
            .endControlFlow()
            .build();
    }

    private ClassName attachmentsType(final StoreFileConfig attachment) {

        return ClassName.get(metadata.packageName(),
            AttachmentNames.stem(metadata.entitySimpleName(), attachment) + ATTACHMENTS_TYPE_SUFFIX);
    }

    private static String fieldOf(final StoreFileConfig attachment) {

        return attachment.name() + ATTACHMENTS_FIELD_SUFFIX;
    }

    private static List<StoreFileConfig> writableAttachments(final StoreFileConfigs storeFiles) {

        final List<StoreFileConfig> writable = new ArrayList<>();

        for (final StoreFileConfig attachment: storeFiles.all()) {

            if (attachment.enabled() && attachment.isUploadable()) {

                writable.add(attachment);
            }
        }
        return List.copyOf(writable);
    }
}
