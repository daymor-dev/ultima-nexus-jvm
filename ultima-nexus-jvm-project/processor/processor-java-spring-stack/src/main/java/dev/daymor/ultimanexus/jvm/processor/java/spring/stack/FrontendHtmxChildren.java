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

import javax.annotation.processing.Generated;
import javax.lang.model.element.Modifier;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.JavaFile;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterSpec;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeSpec;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;

/**
 * Emits the {@code {Entity}HtmxChildrenController}: the ordered-children editors an entity's htmx edit page offers.
 *
 * <p>
 * The edit page loads each editor as a partial ({@code hx-get="<ui base>/{id}/children/<collection>"},
 * {@code hx-trigger="load"}). The editor posts back to the same path with the working list and the action pressed; the
 * handler hands both to {@code HtmxChildren}, which applies the action, and stores the list through the entity's
 * generated children accessor only when the action is a save. Either way it answers the editor again, so the page is
 * rendered by the server from what was posted and holds no state.
 * </p>
 *
 * {@snippet :
 *
 * sink.add(new FrontendHtmxChildren(metadata, "proc.Name", editors, "/ui/shelves").generate());
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class FrontendHtmxChildren {

    /** Returns the editor fragment. */
    private static final String RETURN_FRAGMENT = "return $T.FRAGMENT";

    /** A field assignment from the parameter of the same name. */
    private static final String ASSIGN = "this.$N = $N";

    /** The path variable carrying a record's id. */
    private static final String ID_PATH = "/{id}";

    /** The annotation member naming a mapping's path. */
    private static final String VALUE = "value";

    /** The path variable carrying a record's id. */
    private static final String ID = "id";

    /** The model parameter. */
    private static final String MODEL = "model";

    /** The text resolver field and constructor parameter. */
    private static final String TEXT_RESOLVER = "textResolver";

    /** The posted parameters. */
    private static final String PARAMS = "params";

    /** The entity under generation. */
    private final EntityMetadata metadata;

    /** The originating processor name. */
    private final String processorName;

    /** The editors of the entity. */
    private final List<FrontendChildrenEditors.Editor> editors;

    /** The entity's UI base path. */
    private final String uiBasePath;

    /**
     * Creates the emission for one entity.
     *
     * @param metadata      the entity metadata.
     * @param processorName the originating processor name.
     * @param editors       the editors of the entity.
     * @param uiBasePath    the entity's UI base path.
     */
    FrontendHtmxChildren(
        final EntityMetadata metadata, final String processorName, final List<FrontendChildrenEditors.Editor> editors,
        final String uiBasePath) {

        this.metadata = metadata;
        this.processorName = processorName;
        this.editors = editors;
        this.uiBasePath = uiBasePath;
    }

    /**
     * Returns the path an editor is served and posted at, below the record's id.
     *
     * @param  collection the collection's name.
     * @return            the path segment, starting with a slash.
     */
    static String pathOf(final String collection) {

        return "/children/" + collection;
    }

    /**
     * Generates the controller.
     *
     * @return the generated file.
     */
    JavaFile generate() {

        final TypeSpec.Builder controller = TypeSpec
            .classBuilder(metadata.entitySimpleName() + "HtmxChildrenController")
            .addModifiers(Modifier.PUBLIC, Modifier.FINAL)
            .addAnnotation(AnnotationSpec.builder(Generated.class).addMember(VALUE, "$S", processorName).build())
            .addAnnotation(FrontendClassNames.HTMX_VIEW)
            .addAnnotation(
                AnnotationSpec.builder(FrontendClassNames.REQUEST_MAPPING).addMember(VALUE, "$S", uiBasePath).build())
            .addField(FrontendClassNames.UI_TEXT_RESOLVER, TEXT_RESOLVER, Modifier.PRIVATE, Modifier.FINAL);
        final MethodSpec.Builder constructor = MethodSpec.constructorBuilder()
            .addModifiers(Modifier.PUBLIC)
            .addParameter(FrontendClassNames.UI_TEXT_RESOLVER, TEXT_RESOLVER, Modifier.FINAL)
            .addStatement(ASSIGN, TEXT_RESOLVER, TEXT_RESOLVER);

        for (final FrontendChildrenEditors.Editor editor: editors) {

            controller.addField(editor.accessor(), editor.param(), Modifier.PRIVATE, Modifier.FINAL);
            constructor.addParameter(editor.accessor(), editor.param(), Modifier.FINAL)
                .addStatement(ASSIGN, editor.param(), editor.param());
            controller.addMethod(show(editor)).addMethod(edit(editor));
        }
        controller.addMethod(constructor.build());

        return JavaFile.builder(metadata.packageName() + FrontendViewGenerator.FRONTEND_SUBPACKAGE, controller.build())
            .indent("    ")
            .skipJavaLangImports(true)
            .build();
    }

    private MethodSpec show(final FrontendChildrenEditors.Editor editor) {

        return MethodSpec.methodBuilder(editor.collection())
            .addModifiers(Modifier.PUBLIC)
            .addAnnotation(AnnotationSpec.builder(FrontendClassNames.GET_MAPPING)
                .addMember(VALUE, "$S", ID_PATH + pathOf(editor.collection()))
                .build())
            .returns(String.class)
            .addParameter(idParameter())
            .addParameter(FrontendClassNames.SPRING_MODEL, MODEL, Modifier.FINAL)
            .addStatement("$N.addAttribute($T.MODEL_KEY, $T.view($N, $S, $N, $S + $N + $S, $N.rows($N)))", MODEL,
                FrontendClassNames.HTMX_CHILDREN, FrontendClassNames.HTMX_CHILDREN, TEXT_RESOLVER,
                metadata.entitySimpleName(), editor.param(), uiBasePath + "/", ID, pathOf(editor.collection()),
                editor.param(), ID)
            .addStatement(RETURN_FRAGMENT, FrontendClassNames.HTMX_CHILDREN)
            .build();
    }

    private MethodSpec edit(final FrontendChildrenEditors.Editor editor) {

        final ParameterizedTypeName params = ParameterizedTypeName.get(FrontendClassNames.MAP,
            ClassName.get(String.class), ClassName.get(String.class));

        return MethodSpec.methodBuilder(editor.collection() + "Edit")
            .addModifiers(Modifier.PUBLIC)
            .addAnnotation(AnnotationSpec.builder(FrontendClassNames.POST_MAPPING)
                .addMember(VALUE, "$S", ID_PATH + pathOf(editor.collection()))
                .build())
            .returns(String.class)
            .addParameter(idParameter())
            .addParameter(ParameterSpec.builder(params, PARAMS, Modifier.FINAL)
                .addAnnotation(FrontendClassNames.REQUEST_PARAM)
                .build())
            .addParameter(FrontendClassNames.SPRING_MODEL, MODEL, Modifier.FINAL)
            .addStatement("final $T submission = $T.read($N, $N.fields())", FrontendClassNames.HTMX_CHILDREN_SUBMISSION,
                FrontendClassNames.HTMX_CHILDREN, PARAMS, editor.param())
            .beginControlFlow("if (submission.save())")
            .addStatement("$N.replace($N, submission.rows())", editor.param(), ID)
            .addStatement("$N.addAttribute($T.MODEL_KEY, $T.savedView($N, $S, $N, $S + $N + $S, $N.rows($N)))", MODEL,
                FrontendClassNames.HTMX_CHILDREN, FrontendClassNames.HTMX_CHILDREN, TEXT_RESOLVER,
                metadata.entitySimpleName(), editor.param(), uiBasePath + "/", ID, pathOf(editor.collection()),
                editor.param(), ID)
            .nextControlFlow("else")
            .addStatement("$N.addAttribute($T.MODEL_KEY, $T.view($N, $S, $N, $S + $N + $S, submission.rows()))", MODEL,
                FrontendClassNames.HTMX_CHILDREN, FrontendClassNames.HTMX_CHILDREN, TEXT_RESOLVER,
                metadata.entitySimpleName(), editor.param(), uiBasePath + "/", ID, pathOf(editor.collection()))
            .endControlFlow()
            .addStatement(RETURN_FRAGMENT, FrontendClassNames.HTMX_CHILDREN)
            .build();
    }

    private ParameterSpec idParameter() {

        return ParameterSpec.builder(metadata.boxedIdType(), ID, Modifier.FINAL)
            .addAnnotation(FrontendClassNames.PATH_VARIABLE)
            .build();
    }
}
