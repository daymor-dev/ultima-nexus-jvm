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

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.JavaFile;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeSpec;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.FrontendViewModel;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.ListFacet;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.ProcessorClassNames;
import dev.daymor.ultimanexus.jvm.processor.common.i18n.TranslationTemplateWriter;
import dev.daymor.ultimanexus.jvm.processor.common.querying.QueryConfig;
import dev.daymor.ultimanexus.jvm.processor.common.querying.QueryRequestComponent;
import dev.daymor.ultimanexus.jvm.processor.common.querying.QueryRequestComponents;

/**
 * Generates the {@code {Entity}FrontendFilterAccessor} a Vaadin or htmx list reads its filters through.
 *
 * <p>
 * The selection reaches the backend as the filter request's {@code IN} criteria — through the entity's service in
 * process, or as the typed filter record its client sends — so the rows are narrowed where they are stored. A
 * relationship's choices are the related entity's rows, read through that entity's own service or client and
 * labelled by {@code @UiField(optionLabel)}.
 * </p>
 *
 * {@snippet :
 *
 * JavaFile accessor = new FrontendFilterAccessorGenerator(metadata, "proc.Name", binding, view, servable,
 *     "com.example.frontend", "TicketFrontendFilterAccessor").generate();
 * }
 *
 * @author Malcolm Rozé
 * @see    ListFacet
 * @since  0.9.0
 */
final class FrontendFilterAccessorGenerator {

    /** The listing entity's delegate field. */
    private static final String DELEGATE = FrontendBinding.DELEGATE_FIELD;

    /** The selection parameter. */
    private static final String FILTER = "filter";

    /** The criteria accumulator. */
    private static final String CRITERIA = "criteria";

    /** The suffix of a related entity's delegate field. */
    private static final String OPTIONS_SUFFIX = "Options";

    /** The suffix of a generated typed filter record. */
    private static final String FILTER_REQUEST_SUFFIX = "FilterRequest";

    /** The {@code @Generated} member naming the processor, and the lambda parameter a chosen value is coerced from. */
    private static final String VALUE = "value";

    /** Reads the values chosen in one filter. */
    private static final String VALUES = "$N.values($S)";

    /** The entity under generation. */
    private final EntityMetadata metadata;

    /** The originating processor name for the {@code @Generated} stamp. */
    private final String processorName;

    /** How the views reach the entity: its service in process, or its typed client. */
    private final FrontendBinding binding;

    /** The frontend view, carrying the list's filters. */
    private final FrontendViewModel view;

    /** The filter surface the entity's backend serves, whose components the typed filter record takes. */
    private final QueryConfig servable;

    /** The generated accessor's package and simple name. */
    private final ClassName accessorType;

    /**
     * Creates the generator.
     *
     * @param metadata      the entity under generation.
     * @param processorName the processor name for the {@code @Generated} stamp.
     * @param binding       how the views reach the entity.
     * @param view          the frontend view, carrying the list's filters.
     * @param servable      the filter surface the backend serves.
     * @param accessorType  the generated accessor's type.
     */
    FrontendFilterAccessorGenerator(
        final EntityMetadata metadata, final String processorName, final FrontendBinding binding,
        final FrontendViewModel view, final QueryConfig servable, final ClassName accessorType) {

        this.metadata = metadata;
        this.processorName = processorName;
        this.binding = binding;
        this.view = view;
        this.servable = servable;
        this.accessorType = accessorType;
    }

    /**
     * Returns the list-view control installing the filter accessor, when the view's list offers filters.
     *
     * @param  view           the frontend view, carrying the list's filters.
     * @param  accessorSuffix the generated accessor's class-name suffix.
     * @param  param          the list-view constructor parameter the accessor arrives through.
     * @return                the control, or nothing when the list offers no filter.
     */
    static List<FrontendViewGenerator.OptionalControl> controlsFor(
        final FrontendViewModel view, final String accessorSuffix, final String param) {

        if (view.facets().isEmpty()) {

            return List.of();
        }
        return List.of(new FrontendViewGenerator.OptionalControl(accessorSuffix, param, "enableFilters"));
    }

    /**
     * Renders the accessor when the view's list offers filters.
     *
     * @param  metadata      the entity under generation.
     * @param  processorName the processor name for the {@code @Generated} stamp.
     * @param  binding       how the views reach the entity.
     * @param  view          the frontend view, carrying the list's filters.
     * @param  servable      the filter surface the backend serves.
     * @param  accessorType  the generated accessor's type.
     * @return               the accessor, or nothing when the list offers no filter.
     */
    static List<JavaFile> filesFor(
        final EntityMetadata metadata, final String processorName, final FrontendBinding binding,
        final FrontendViewModel view, final QueryConfig servable, final ClassName accessorType) {

        if (view.facets().isEmpty()) {

            return List.of();
        }
        return List
            .of(new FrontendFilterAccessorGenerator(metadata, processorName, binding, view, servable, accessorType)
                .generate());
    }

    /**
     * Renders the accessor.
     *
     * @return the generated file.
     */
    JavaFile generate() {

        final ClassName model = binding.modelType();
        final MethodSpec.Builder constructor
            = binding.bindDelegate(MethodSpec.constructorBuilder().addModifiers(Modifier.PUBLIC));
        final TypeSpec.Builder type = TypeSpec.classBuilder(accessorType)
            .addModifiers(Modifier.PUBLIC, Modifier.FINAL)
            .addAnnotation(
                AnnotationSpec.builder(ProcessorClassNames.GENERATED).addMember(VALUE, "$S", processorName).build())
            .addAnnotation(FrontendClassNames.COMPONENT)
            .addSuperinterface(ParameterizedTypeName.get(FrontendClassNames.FRONTEND_FILTER_ACCESSOR, model))
            .addField(binding.delegateType(), DELEGATE, Modifier.PRIVATE, Modifier.FINAL);

        for (final ListFacet facet: view.facets()) {

            if (facet.related()) {

                addRelated(type, constructor, facet);
            }
        }
        type.addMethod(constructor.build()).addMethod(findAllMatching(model)).addMethod(facets());
        return JavaFile.builder(accessorType.packageName(), type.build())
            .indent("    ")
            .skipJavaLangImports(true)
            .build();
    }

    private void addRelated(final TypeSpec.Builder type, final MethodSpec.Builder constructor, final ListFacet facet) {

        FrontendRelatedRows.declare(type, constructor, binding, facet.field().name() + OPTIONS_SUFFIX, targetOf(facet));
    }

    private MethodSpec findAllMatching(final ClassName model) {

        final MethodSpec.Builder method = MethodSpec.methodBuilder("findAllMatching")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(ParameterizedTypeName.get(FrontendClassNames.LIST, model))
            .addParameter(FrontendClassNames.FRONTEND_LIST_FILTER, FILTER, Modifier.FINAL);

        if (binding.clientBound()) {

            return method
                .addStatement("return $N.findAll(new $T($L), null, null, null).content()", DELEGATE,
                    ClassName.get(metadata.packageName(), metadata.entitySimpleName() + FILTER_REQUEST_SUFFIX),
                    recordArguments())
                .build();
        }
        method.addStatement("final $T<$T> $N = new $T<>()", FrontendClassNames.LIST,
            FrontendClassNames.FILTER_CRITERION, CRITERIA, FrontendClassNames.ARRAY_LIST);

        for (final ListFacet facet: view.facets()) {

            method.beginControlFlow("if (!" + VALUES + ".isEmpty())", FILTER, facet.field().name())
                .addStatement("$N.add($T.in($S, $T.IN, " + VALUES + ".stream().<Object>map(value -> $L).toList()))",
                    CRITERIA, FrontendClassNames.FILTER_CRITERION, facet.path(), FrontendClassNames.OPERATOR, FILTER,
                    facet.field().name(), coerce(facet))
                .endControlFlow();
        }
        final CodeBlock request = CodeBlock.of("new $T($N, false)", FrontendClassNames.FILTER_REQUEST, CRITERIA);

        if (binding.reactiveBound()) {

            return method
                .addStatement("return $T.collect($N.findAll($L, $T.of($T.ofPage(1), $T.unsorted())))",
                    FrontendClassNames.REACTIVE_FRONTEND_BRIDGE, DELEGATE, request, FrontendClassNames.FIND_ALL_QUERY,
                    FrontendClassNames.PAGE_REQUEST, FrontendClassNames.ORDER)
                .build();
        }
        return method
            .addStatement("return $N.findAll($L, $L).content()", DELEGATE, request, FrontendFirstPage.query(metadata))
            .build();
    }

    // The typed filter record is positional, so every component the backend serves gets an argument: the chosen
    // values for a filter the list offers, absent otherwise.
    private CodeBlock recordArguments() {

        final List<CodeBlock> arguments = new ArrayList<>();

        for (final QueryRequestComponent component: QueryRequestComponents.of(servable)) {

            arguments.add(view.facets()
                .stream()
                .filter(facet -> facet.parameter().equals(component.name()))
                .findFirst()
                .map(facet -> CodeBlock.of(
                    "$N.values($S).isEmpty() ? null : " + VALUES + ".stream().map(value -> $L).toList()", FILTER,
                    facet.field().name(), FILTER, facet.field().name(), coerce(facet)))
                .orElse(CodeBlock.of("null")));
        }
        return CodeBlock.join(arguments, ", ");
    }

    private MethodSpec facets() {

        final List<CodeBlock> facets = new ArrayList<>();

        for (final ListFacet facet: view.facets()) {

            final String name = facet.field().name();
            facets.add(CodeBlock.of("new $T($S, $S, $S, $L, $N.values($S))", FrontendClassNames.FRONTEND_FACET, name,
                TranslationTemplateWriter.fieldKey(metadata.entitySimpleName(), name), facet.field().label(),
                options(facet), FILTER, name));
        }
        return MethodSpec.methodBuilder("facets")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(ParameterizedTypeName.get(FrontendClassNames.LIST, FrontendClassNames.FRONTEND_FACET))
            .addParameter(FrontendClassNames.FRONTEND_LIST_FILTER, FILTER, Modifier.FINAL)
            .addStatement("return $T.of($L)", FrontendClassNames.LIST, CodeBlock.join(facets, ",\n"))
            .build();
    }

    private CodeBlock options(final ListFacet facet) {

        if (!facet.related()) {

            return CodeBlock.of("$T.of($T.class)", FrontendClassNames.FRONTEND_OPTIONS, facet.valueType());
        }
        return CodeBlock.of("$T.of($L, $S)", FrontendClassNames.FRONTEND_OPTIONS, relatedRows(facet),
            facet.field().presentation().optionLabel());
    }

    private CodeBlock relatedRows(final ListFacet facet) {

        return FrontendRelatedRows.read(binding, facet.field().name() + OPTIONS_SUFFIX, targetOf(facet));
    }

    private static CodeBlock coerce(final ListFacet facet) {

        return FrontendCoercion.coerce(CodeBlock.of(VALUE), facet.valueType(), facet.kind() == ListFacet.Kind.ENUM);
    }

    private ClassName targetOf(final ListFacet facet) {

        for (final PropertyDescriptor property: metadata.properties()) {

            if (property.fieldName().equals(facet.field().name()) && property.relationship() != null) {

                return property.relationship().targetSourceType();
            }
        }
        throw new IllegalStateException("The filter on " + facet.field().name() + " names no relationship.");
    }
}
