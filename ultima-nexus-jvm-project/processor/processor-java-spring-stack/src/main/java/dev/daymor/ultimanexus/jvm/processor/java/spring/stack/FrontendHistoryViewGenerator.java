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

import java.io.Serial;
import java.util.List;

import javax.annotation.processing.Generated;
import javax.lang.model.element.Modifier;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.FieldSpec;
import com.squareup.javapoet.JavaFile;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterSpec;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeName;
import com.squareup.javapoet.TypeSpec;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.FrontendDirective;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.FrontendViewModel;

/**
 * Generates the frontend audit-trail timeline for an entity that publishes
 * its history — the neutral history accessor, the Vaadin timeline view, and
 * the htmx timeline handler.
 *
 * <p>
 * The history peer of {@link FrontendViewGenerator}'s CRUD emission, driven
 * by the same {@link FrontendBinding} so the timeline reads the trail the
 * same way the list view reads entities: a {@code SERVICE}-bound accessor
 * calls the in-process disclosing {@code HistoryPort}, and a
 * {@code CLIENT}-bound one calls the generated typed client's
 * {@code history} method over HTTP. The generated {@code {Entity}HistoryView}
 * renders on Vaadin and the {@code {Entity}HistoryHtmxController} on htmx, so
 * the trail is visible on both renderers over both bindings.
 * </p>
 *
 * {@snippet :
 *
 * new FrontendHistoryViewGenerator(metadata, "proc.Name", binding, view).appendTo(sink);
 * }
 *
 * @author Malcolm Rozé
 * @see    FrontendBinding
 * @since  0.9.0
 */
final class FrontendHistoryViewGenerator {

    /** The generated frontend sub-package. */
    private static final String FRONTEND_SUBPACKAGE = ".frontend";

    /** The history-accessor class-name suffix. */
    private static final String ACCESSOR_SUFFIX = "HistoryFrontendAccessor";

    /** The Vaadin history-view class-name suffix. */
    private static final String VIEW_SUFFIX = "HistoryView";

    /** The htmx history-controller class-name suffix. */
    private static final String HTMX_SUFFIX = "HistoryHtmxController";

    /** The accessor field name. */
    private static final String ACCESSOR_FIELD = "accessor";

    /** The history-port field name (service binding). */
    private static final String HISTORY_PORT_FIELD = "historyPort";

    /** The tenant-provider field name (service binding). */
    private static final String TENANT_PROVIDER_FIELD = "tenantContextProvider";

    /** The transport field name (client binding). */
    private static final String TRANSPORT_FIELD = "transport";

    /** The id parameter name. */
    private static final String ID_PARAM = "id";

    /** The default trail page size a timeline reads. */
    private static final int TRAIL_PAGE_SIZE = 200;

    /** The annotation {@code value} member. */
    private static final String VALUE = "value";

    /** JavaPoet statement assigning a constructor parameter to its field. */
    private static final String ASSIGN_FIELD = "this.$N = $N";

    /** The neutral history-accessor read method name. */
    private static final String FIND_REVISIONS = "findRevisions";

    /** The entity metadata. */
    private final EntityMetadata metadata;

    /** The canonical processor name written to {@code @Generated}. */
    private final String processorName;

    /** The service/client binding driving how the trail is read. */
    private final FrontendBinding binding;

    /** The frontend view model supplying routes and titles. */
    private final FrontendViewModel view;

    /**
     * Creates a timeline generator for the entity.
     *
     * @param entityMetadata  the entity metadata.
     * @param processor       the canonical processor name for
     *                        {@code @Generated}.
     * @param frontendBinding the service/client binding.
     * @param frontendView    the frontend view model.
     */
    FrontendHistoryViewGenerator(
        final EntityMetadata entityMetadata, final String processor, final FrontendBinding frontendBinding,
        final FrontendViewModel frontendView) {

        this.metadata = entityMetadata;
        this.processorName = processor;
        this.binding = frontendBinding;
        this.view = frontendView;
    }

    /**
     * Appends the timeline artefacts to the sink — the accessor plus the
     * renderer views the frontend targets.
     *
     * <p>
     * The timeline renders on the server, so nothing is emitted unless the
     * frontend targets Vaadin or htmx; a multiplatform-only frontend reads the
     * trail over the generated REST endpoints and needs no accessor.
     * </p>
     *
     * @param sink      the destination list of Java files.
     * @param directive the frontend directive deciding the target renderers.
     */
    void appendTo(final List<JavaFile> sink, final FrontendDirective directive) {

        if (!rendersServerSide(directive)) {

            return;
        }
        sink.add(historyAccessor());

        if (directive.emitsFor(FrontendViewModel.VAADIN)) {

            sink.add(vaadinHistoryView());
        }

        if (directive.emitsFor(FrontendViewModel.HTMX)) {

            sink.add(htmxHistoryController());
        }
    }

    /**
     * Returns whether the frontend renders on a server-side renderer, the only
     * ones that read the trail through the accessor.
     *
     * @param  directive the frontend directive.
     * @return           {@code true} when Vaadin or htmx is targeted.
     */
    static boolean rendersServerSide(final FrontendDirective directive) {

        return directive.emitsFor(FrontendViewModel.VAADIN) || directive.emitsFor(FrontendViewModel.HTMX);
    }

    private JavaFile historyAccessor() {

        final TypeSpec.Builder type = TypeSpec.classBuilder(simpleName(ACCESSOR_SUFFIX))
            .addModifiers(Modifier.PUBLIC, Modifier.FINAL)
            .addAnnotation(generated())
            .addAnnotation(FrontendClassNames.COMPONENT)
            .addSuperinterface(
                ParameterizedTypeName.get(FrontendClassNames.FRONTEND_HISTORY_ACCESSOR, ClassName.get(String.class)));

        if (binding.clientBound()) {

            addClientAccessor(type);
        } else {

            addServiceAccessor(type);
        }
        return file(type.build());
    }

    private void addServiceAccessor(final TypeSpec.Builder type) {

        final ParameterizedTypeName tenantProvider
            = ParameterizedTypeName.get(FrontendClassNames.OBJECT_PROVIDER, FrontendClassNames.TENANT_CONTEXT);
        ClassName portType = FrontendClassNames.HISTORY_PORT;

        if (binding.reactiveBound()) {

            portType = FrontendClassNames.REACTIVE_HISTORY_PORT;
        }
        final ClassName port = portType;
        type.addField(port, HISTORY_PORT_FIELD, Modifier.PRIVATE, Modifier.FINAL)
            .addField(tenantProvider, TENANT_PROVIDER_FIELD, Modifier.PRIVATE, Modifier.FINAL)
            .addMethod(MethodSpec.constructorBuilder()
                .addModifiers(Modifier.PUBLIC)
                .addParameter(port, HISTORY_PORT_FIELD, Modifier.FINAL)
                .addParameter(tenantProvider, TENANT_PROVIDER_FIELD, Modifier.FINAL)
                .addStatement(ASSIGN_FIELD, HISTORY_PORT_FIELD, HISTORY_PORT_FIELD)
                .addStatement(ASSIGN_FIELD, TENANT_PROVIDER_FIELD, TENANT_PROVIDER_FIELD)
                .build())
            .addMethod(MethodSpec.methodBuilder(FIND_REVISIONS)
                .addAnnotation(Override.class)
                .addModifiers(Modifier.PUBLIC)
                .returns(ParameterizedTypeName.get(FrontendClassNames.LIST, FrontendClassNames.HISTORY_REVISION_VIEW))
                .addParameter(ClassName.get(String.class), ID_PARAM, Modifier.FINAL)
                .addStatement("final $T context = $N.getIfAvailable()", FrontendClassNames.TENANT_CONTEXT,
                    TENANT_PROVIDER_FIELD)
                .addStatement("final $T tenant = context == null ? null : context.getCurrentTenant().map($T::valueOf)"
                    + ".orElse(null)", ClassName.get(String.class), ClassName.get(String.class))
                .addCode(trailRead())
                .build());
    }

    private CodeBlock trailRead() {

        final CodeBlock query = CodeBlock.of("$T.of($T.of($S, $N, tenant)), $T.ofPage(1, $L, false)",
            FrontendClassNames.HISTORY_QUERY, FrontendClassNames.AUDITED_REF, metadata.entitySimpleName(), ID_PARAM,
            FrontendClassNames.PAGE_REQUEST, TRAIL_PAGE_SIZE);

        if (binding.reactiveBound()) {

            return CodeBlock.builder()
                .addStatement(
                    "return $T.collect($N.findRevisions($L)).stream().flatMap(page -> page.content().stream())"
                        + ".map($T::from).toList()",
                    FrontendClassNames.REACTIVE_FRONTEND_BRIDGE, HISTORY_PORT_FIELD, query,
                    FrontendClassNames.HISTORY_REVISION_VIEW)
                .build();
        }
        return CodeBlock.builder()
            .addStatement("return $N.findRevisions($L).content().stream().map($T::from).toList()", HISTORY_PORT_FIELD,
                query, FrontendClassNames.HISTORY_REVISION_VIEW)
            .build();
    }

    private void addClientAccessor(final TypeSpec.Builder type) {

        type.addField(binding.clientType(), "client", Modifier.PRIVATE, Modifier.FINAL)
            .addMethod(MethodSpec.constructorBuilder()
                .addModifiers(Modifier.PUBLIC)
                .addParameter(FrontendClassNames.CLIENT_TRANSPORT, TRANSPORT_FIELD, Modifier.FINAL)
                .addStatement("this.client = new $T($N)", binding.clientType(), TRANSPORT_FIELD)
                .build())
            .addMethod(MethodSpec.methodBuilder(FIND_REVISIONS)
                .addAnnotation(Override.class)
                .addModifiers(Modifier.PUBLIC)
                .returns(ParameterizedTypeName.get(FrontendClassNames.LIST, FrontendClassNames.HISTORY_REVISION_VIEW))
                .addParameter(ClassName.get(String.class), ID_PARAM, Modifier.FINAL)
                .addStatement("return client.history($T.fromString($N), 1, $L)", metadata.boxedIdType(), ID_PARAM,
                    TRAIL_PAGE_SIZE)
                .build());
    }

    private JavaFile vaadinHistoryView() {

        final ClassName accessorType = frontendType(ACCESSOR_SUFFIX);
        final TypeSpec type
            = TypeSpec.classBuilder(simpleName(VIEW_SUFFIX))
                .addModifiers(Modifier.PUBLIC, Modifier.FINAL)
                .addAnnotation(generated())
                .addAnnotation(AnnotationSpec.builder(FrontendClassNames.VAADIN_ROUTE)
                    .addMember(VALUE, "$S", view.historyRoute())
                    .build())
                .superclass(FrontendClassNames.ABSTRACT_ENTITY_HISTORY_VIEW)
                .addField(FieldSpec
                    .builder(TypeName.LONG, "serialVersionUID", Modifier.PRIVATE, Modifier.STATIC, Modifier.FINAL)
                    .addAnnotation(Serial.class)
                    .initializer("1L")
                    .build())
                .addMethod(MethodSpec.constructorBuilder()
                    .addModifiers(Modifier.PUBLIC)
                    .addParameter(accessorType, ACCESSOR_FIELD, Modifier.FINAL)
                    .addStatement("super($N)", ACCESSOR_FIELD)
                    .build())
                .build();
        return file(type);
    }

    private JavaFile htmxHistoryController() {

        final ClassName accessorType = frontendType(ACCESSOR_SUFFIX);
        final TypeSpec type = TypeSpec.classBuilder(simpleName(HTMX_SUFFIX))
            .addModifiers(Modifier.PUBLIC, Modifier.FINAL)
            .addAnnotation(generated())
            .addAnnotation(FrontendClassNames.HTMX_VIEW)
            .addField(accessorType, ACCESSOR_FIELD, Modifier.PRIVATE, Modifier.FINAL)
            .addMethod(MethodSpec.constructorBuilder()
                .addModifiers(Modifier.PUBLIC)
                .addParameter(accessorType, ACCESSOR_FIELD, Modifier.FINAL)
                .addStatement(ASSIGN_FIELD, ACCESSOR_FIELD, ACCESSOR_FIELD)
                .build())
            .addMethod(htmxHistoryHandler())
            .build();
        return file(type);
    }

    private MethodSpec htmxHistoryHandler() {

        return MethodSpec.methodBuilder("history")
            .addAnnotation(AnnotationSpec.builder(FrontendClassNames.GET_MAPPING)
                .addMember(VALUE, "$S", view.uiBasePath() + "/{id}/history")
                .build())
            .addModifiers(Modifier.PUBLIC)
            .returns(ClassName.get(String.class))
            .addParameter(ParameterSpec.builder(ClassName.get(String.class), ID_PARAM)
                .addAnnotation(
                    AnnotationSpec.builder(FrontendClassNames.PATH_VARIABLE).addMember(VALUE, "$S", ID_PARAM).build())
                .addModifiers(Modifier.FINAL)
                .build())
            .addParameter(FrontendClassNames.SPRING_MODEL, "model", Modifier.FINAL)
            .addStatement("model.addAllAttributes($T.historyModel($S, $S, $N, $N, \"\"))",
                FrontendClassNames.HTMX_VIEW_SUPPORT, metadata.entitySimpleName(), view.uiBasePath(), ACCESSOR_FIELD,
                ID_PARAM)
            .addStatement("return $T.HISTORY_VIEW", FrontendClassNames.HTMX_VIEW_SUPPORT)
            .build();
    }

    private ClassName frontendType(final String suffix) {

        return ClassName.get(metadata.packageName() + FRONTEND_SUBPACKAGE, simpleName(suffix));
    }

    private String simpleName(final String suffix) {

        return metadata.entitySimpleName() + suffix;
    }

    private AnnotationSpec generated() {

        return AnnotationSpec.builder(Generated.class).addMember(VALUE, "$S", processorName).build();
    }

    private JavaFile file(final TypeSpec type) {

        return JavaFile.builder(metadata.packageName() + FRONTEND_SUBPACKAGE, type)
            .indent("    ")
            .skipJavaLangImports(true)
            .build();
    }
}
