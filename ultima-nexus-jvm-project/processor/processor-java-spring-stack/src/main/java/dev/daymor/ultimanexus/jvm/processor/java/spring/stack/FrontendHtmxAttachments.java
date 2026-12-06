/*
 * Copyright (C) 2026 daymor.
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

import java.util.Objects;

import javax.annotation.processing.Generated;
import javax.lang.model.element.Modifier;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.JavaFile;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterSpec;
import com.squareup.javapoet.TypeSpec;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;

/**
 * Emits the {@code {Entity}HtmxAttachmentController}: the uploads an entity's htmx edit page offers.
 *
 * <p>
 * The edit page loads the uploads as a partial ({@code hx-get="<ui base>/{id}/attachments"},
 * {@code hx-trigger="load"}): one multipart form per attachment a person may add a file to, each posting to
 * {@code <ui base>/{id}/attachments/<name>}. That handler hands the file to the entity's
 * {@code FrontendAttachmentAccessor} — the generated attachment service in-process, or the typed client — and
 * returns to the edit page naming the file it added. A refused file (a type or size the attachment does not
 * accept, bytes an inspector rejects) is reported by the application's error page like any other failure.
 * </p>
 *
 * {@snippet :
 *
 * sink.add(new FrontendHtmxAttachments(metadata, "proc.Name", accessorType, "/ui/recordings").generate());
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class FrontendHtmxAttachments {

    /** The path segment the uploads sit under, below a record's id. */
    static final String SEGMENT = "/attachments";

    /** The accessor field and constructor parameter, also the section handler's name. */
    private static final String FIELD = "attachments";

    /** A field assignment from the parameter of the same name. */
    private static final String ASSIGN = "this.$N = $N";

    /** The path variable carrying a record's id. */
    private static final String ID_PATH = "/{id}";

    /** The text resolver field and constructor parameter. */
    private static final String TEXT_RESOLVER = "textResolver";

    /** The form path the edit page is served at, followed by the record's id. */
    private static final String EDIT_PATH = "/form/";

    /** The upload's file part. */
    private static final String FILE_PART = "file";

    /** The attachment path variable. */
    private static final String ATTACHMENT = "attachment";

    /** The id path variable. */
    private static final String ID = "id";

    /** The Spring model parameter. */
    private static final String MODEL = "model";

    /** The annotation member naming a mapping's path. */
    private static final String VALUE = "value";

    /** The entity under generation. */
    private final EntityMetadata metadata;

    /** The originating processor name. */
    private final String processorName;

    /** The generated attachment accessor. */
    private final ClassName accessorType;

    /** The entity's UI base path. */
    private final String uiBasePath;

    /**
     * Creates the emission for one entity.
     *
     * @param metadata      the entity metadata.
     * @param processorName the originating processor name.
     * @param accessorType  the generated attachment accessor.
     * @param uiBasePath    the entity's UI base path.
     */
    FrontendHtmxAttachments(
        final EntityMetadata metadata, final String processorName, final ClassName accessorType,
        final String uiBasePath) {

        this.metadata = metadata;
        this.processorName = processorName;
        this.accessorType = accessorType;
        this.uiBasePath = uiBasePath;
    }

    /**
     * Generates the controller.
     *
     * @return the generated file.
     */
    JavaFile generate() {

        final TypeSpec controller = TypeSpec.classBuilder(metadata.entitySimpleName() + "HtmxAttachmentController")
            .addModifiers(Modifier.PUBLIC, Modifier.FINAL)
            .addAnnotation(AnnotationSpec.builder(Generated.class).addMember(VALUE, "$S", processorName).build())
            .addAnnotation(FrontendClassNames.HTMX_VIEW)
            .addAnnotation(
                AnnotationSpec.builder(FrontendClassNames.REQUEST_MAPPING).addMember(VALUE, "$S", uiBasePath).build())
            .addField(accessorType, FIELD, Modifier.PRIVATE, Modifier.FINAL)
            .addField(FrontendClassNames.UI_TEXT_RESOLVER, TEXT_RESOLVER, Modifier.PRIVATE, Modifier.FINAL)
            .addMethod(MethodSpec.constructorBuilder()
                .addModifiers(Modifier.PUBLIC)
                .addParameter(accessorType, FIELD, Modifier.FINAL)
                .addParameter(FrontendClassNames.UI_TEXT_RESOLVER, TEXT_RESOLVER, Modifier.FINAL)
                .addStatement(ASSIGN, FIELD, FIELD)
                .addStatement(ASSIGN, TEXT_RESOLVER, TEXT_RESOLVER)
                .build())
            .addMethod(section())
            .addMethod(upload())
            .build();

        return JavaFile.builder(accessorType.packageName(), controller)
            .indent("    ")
            .skipJavaLangImports(true)
            .build();
    }

    private MethodSpec section() {

        return MethodSpec.methodBuilder(FIELD)
            .addModifiers(Modifier.PUBLIC)
            .addAnnotation(AnnotationSpec.builder(FrontendClassNames.GET_MAPPING)
                .addMember(VALUE, "$S", ID_PATH + SEGMENT)
                .build())
            .returns(String.class)
            .addParameter(idParameter())
            .addParameter(FrontendClassNames.SPRING_MODEL, MODEL, Modifier.FINAL)
            .addStatement("$N.addAttribute($S, $T.attachments($N, $S, $N.attachments()))", MODEL, "unAttachments",
                FrontendClassNames.HTMX_ENTITY_TEXT, TEXT_RESOLVER, metadata.entitySimpleName(), FIELD)
            .addStatement("$N.addAttribute($S, $S + $N + $S)", MODEL, "unUploadPath", uiBasePath + "/", ID, SEGMENT)
            .addStatement("return $T.ATTACHMENTS_VIEW", FrontendClassNames.HTMX_VIEW_SUPPORT)
            .build();
    }

    private MethodSpec upload() {

        return MethodSpec.methodBuilder("upload")
            .addModifiers(Modifier.PUBLIC)
            .addAnnotation(AnnotationSpec.builder(FrontendClassNames.POST_MAPPING)
                .addMember(VALUE, "$S", ID_PATH + SEGMENT + "/{attachment}")
                .addMember("consumes", "$S", "multipart/form-data")
                .build())
            .returns(String.class)
            .addParameter(idParameter())
            .addParameter(ParameterSpec.builder(String.class, ATTACHMENT, Modifier.FINAL)
                .addAnnotation(FrontendClassNames.PATH_VARIABLE)
                .build())
            .addParameter(ParameterSpec.builder(FrontendClassNames.MULTIPART_FILE, FILE_PART, Modifier.FINAL)
                .addAnnotation(
                    AnnotationSpec.builder(FrontendClassNames.REQUEST_PARAM).addMember(VALUE, "$S", FILE_PART).build())
                .build())
            .addParameter(FrontendClassNames.REDIRECT_ATTRIBUTES, "redirect", Modifier.FINAL)
            .addStatement("final $T filename = $T.requireNonNullElse($N.getOriginalFilename(), $S)", String.class,
                ClassName.get(Objects.class), FILE_PART, FILE_PART)
            .addStatement(
                "$N.attach($N, $N, new $T(filename, $T.requireNonNullElse($N.getContentType(), $S), "
                    + "$N.getSize(), $N::getInputStream))",
                FIELD, ID, ATTACHMENT, FrontendClassNames.UPLOADED_FILE, ClassName.get(Objects.class), FILE_PART,
                "application/octet-stream", FILE_PART, FILE_PART)
            .addStatement("redirect.addFlashAttribute($S, filename)", "unFileAdded")
            .addStatement("return $S + $N", "redirect:" + uiBasePath + EDIT_PATH, ID)
            .build();
    }

    private ParameterSpec idParameter() {

        return ParameterSpec.builder(metadata.boxedIdType(), ID, Modifier.FINAL)
            .addAnnotation(FrontendClassNames.PATH_VARIABLE)
            .build();
    }
}
