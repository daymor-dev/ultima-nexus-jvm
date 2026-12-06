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
import java.util.Optional;

import javax.annotation.processing.Generated;
import javax.lang.model.element.Modifier;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.JavaFile;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterSpec;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeName;
import com.squareup.javapoet.TypeSpec;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.FrontendDirective;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.FrontendViewModel;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.FrontendViewModel.FrontendFieldModel;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.ProcessorClassNames;

/**
 * Generates the {@code {Entity}FrontendPickerAccessor} a Vaadin form or htmx controller chooses its to-one
 * relationships through.
 *
 * <p>
 * For each relationship the form can choose, the accessor lists the related rows the caller may read — through the
 * related entity's own service in process, or its typed client — labelled by {@code @UiField(optionLabel)}, and turns
 * the submitted identifier back into the related row, looked up among those same rows. An identifier the viewer was
 * never offered is refused rather than attached.
 * </p>
 *
 * {@snippet :
 *
 * JavaFile accessor = new FrontendPickerAccessorGenerator(metadata, "proc.Name", binding, pickers).generate();
 * }
 *
 * @author Malcolm Rozé
 * @see    FrontendPickers
 * @since  0.9.0
 */
final class FrontendPickerAccessorGenerator {

    /** The suffix of the field reaching a related entity. */
    private static final String ROWS_SUFFIX = "Rows";

    /** Returns an expression. */
    private static final String RETURN = "return $L";

    /** The parameter carrying a submitted identifier. */
    private static final String ID = "id";

    /** The parameter carrying what a person typed. */
    private static final String TERM = "term";

    /** What was typed, once trimmed. */
    private static final String TYPED = "typed";

    /** The criteria a search sends. */
    private static final String CRITERIA = "criteria";

    /** The lambda parameter a submitted text is parsed from. */
    private static final String VALUE = "value";

    /** The lambda parameter a parsed identifier is read by. */
    private static final String IDENTIFIER = "identifier";

    /** The entity under generation. */
    private final EntityMetadata metadata;

    /** The originating processor name for the {@code @Generated} stamp. */
    private final String processorName;

    /** How the views reach entities: their services in process, or their typed clients. */
    private final FrontendBinding binding;

    /** The relationships the form chooses. */
    private final FrontendPickers pickers;

    /**
     * Creates the generator.
     *
     * @param metadata      the entity under generation.
     * @param processorName the processor name for the {@code @Generated} stamp.
     * @param binding       how the views reach entities.
     * @param pickers       the relationships the form chooses.
     */
    FrontendPickerAccessorGenerator(
        final EntityMetadata metadata, final String processorName, final FrontendBinding binding,
        final FrontendPickers pickers) {

        this.metadata = metadata;
        this.processorName = processorName;
        this.binding = binding;
        this.pickers = pickers;
    }

    /**
     * Renders the accessor when the form chooses any relationship.
     *
     * @param  metadata      the entity under generation.
     * @param  processorName the processor name for the {@code @Generated} stamp.
     * @param  binding       how the views reach entities.
     * @param  pickers       the relationships the form chooses.
     * @param  directive     the frontend directive, naming the renderers.
     * @return               the accessor, or nothing when no web form chooses a relationship.
     */
    static List<JavaFile> filesFor(
        final EntityMetadata metadata, final String processorName, final FrontendBinding binding,
        final FrontendPickers pickers, final FrontendDirective directive) {

        if (!pickers.applies()
            || !directive.emitsFor(FrontendViewModel.VAADIN) && !directive.emitsFor(FrontendViewModel.HTMX)) {

            return List.of();
        }
        return List.of(new FrontendPickerAccessorGenerator(metadata, processorName, binding, pickers).generate());
    }

    /**
     * Renders the accessor.
     *
     * @return the generated file.
     */
    JavaFile generate() {

        final ClassName accessor = pickers.accessorType();
        final MethodSpec.Builder constructor = MethodSpec.constructorBuilder().addModifiers(Modifier.PUBLIC);

        if (binding.clientBound()) {

            constructor.addParameter(FrontendClassNames.CLIENT_TRANSPORT, FrontendBinding.TRANSPORT_PARAM,
                Modifier.FINAL);
        }
        final TypeSpec.Builder type = TypeSpec.classBuilder(accessor)
            .addModifiers(Modifier.PUBLIC, Modifier.FINAL)
            .addAnnotation(AnnotationSpec.builder(Generated.class).addMember(VALUE, "$S", processorName).build())
            .addAnnotation(FrontendClassNames.COMPONENT);
        final List<MethodSpec> methods = new ArrayList<>();

        for (final FrontendFieldModel field: pickers.fields()) {

            final ClassName target = targetOf(metadata, field.name());
            FrontendRelatedRows.declare(type, constructor, binding, rowsField(field), target);
            final Optional<FrontendPickerSearches.Plan> search = pickers.searchPlans().of(field.name());

            if (search.isPresent()) {

                methods.add(matchesMethod(field, target, search.get()));
                methods.add(optionMethod(field, search.get()));
                methods.add(searchedChooseMethod(field, search.get()));
            } else {

                methods.add(optionsMethod(field));
                methods.add(chooseMethod(field, target));
            }
        }
        type.addMethod(constructor.build()).addMethods(methods);
        return JavaFile.builder(accessor.packageName(), type.build()).indent("    ").skipJavaLangImports(true).build();
    }

    // One bounded page of the rows whose label matches what was typed, read through the related entity's own service
    // or client so its ownership and read scope apply; nothing typed matches every row up to the bound.
    private MethodSpec matchesMethod(
        final FrontendFieldModel field, final ClassName target, final FrontendPickerSearches.Plan search) {

        final MethodSpec.Builder method = MethodSpec.methodBuilder(FrontendPickerSearches.matchesMethod(field))
            .addModifiers(Modifier.PUBLIC)
            .returns(ParameterizedTypeName.get(FrontendClassNames.LIST, FrontendClassNames.FRONTEND_OPTION))
            .addParameter(ParameterSpec.builder(ClassName.get(String.class), TERM, Modifier.FINAL).build())
            .addStatement("final $T $N = $T.termOf($N)", String.class, TYPED, FrontendClassNames.FRONTEND_PICKER, TERM);
        final String rows = rowsField(field);

        if (binding.clientBound()) {

            final List<CodeBlock> arguments = new ArrayList<>();

            for (int index = 0; index < search.components(); index++) {

                if (index == search.component()) {

                    arguments.add(CodeBlock.of("$N", TYPED));
                } else {

                    arguments.add(CodeBlock.of("null"));
                }
            }
            return method
                .addStatement("return $T.of($N.findAll(new $T($L), null, $T.DEFAULT_PAGE_CAP, null).content(), $S)",
                    FrontendClassNames.FRONTEND_OPTIONS, rows, FrontendRelatedRows.filterRequestOf(target),
                    CodeBlock.join(arguments, ", "), FrontendClassNames.LIST_READABLE, search.label())
                .build();
        }
        method.addStatement("final $T<$T> $N = $N == null ? $T.of() : $T.of($T.of($S, $T.$L, $N))",
            FrontendClassNames.LIST, FrontendClassNames.FILTER_CRITERION, CRITERIA, TYPED, FrontendClassNames.LIST,
            FrontendClassNames.LIST, FrontendClassNames.FILTER_CRITERION, search.label(), FrontendClassNames.OPERATOR,
            search.operator(), TYPED);
        final CodeBlock request = CodeBlock.of("new $T($N, false)", FrontendClassNames.FILTER_REQUEST, CRITERIA);
        final CodeBlock page = CodeBlock.of("$T.of($T.ofPage(1, $T.DEFAULT_PAGE_CAP, false), $T.unsorted())",
            FrontendClassNames.FIND_ALL_QUERY, FrontendClassNames.PAGE_REQUEST, FrontendClassNames.LIST_READABLE,
            FrontendClassNames.ORDER);

        if (binding.reactiveBound()) {

            return method
                .addStatement("return $T.of($T.collect($N.findAll($L, $L)), $S)", FrontendClassNames.FRONTEND_OPTIONS,
                    FrontendClassNames.REACTIVE_FRONTEND_BRIDGE, rows, request, page, search.label())
                .build();
        }
        return method
            .addStatement("return $T.of($N.findAll($L, $L).content(), $S)", FrontendClassNames.FRONTEND_OPTIONS, rows,
                request, page, search.label())
            .build();
    }

    // The row a form already holds is read on its own, so it stays chosen whatever the search matches.
    private MethodSpec optionMethod(final FrontendFieldModel field, final FrontendPickerSearches.Plan search) {

        return MethodSpec.methodBuilder(FrontendPickerSearches.optionMethod(field))
            .addModifiers(Modifier.PUBLIC)
            .addAnnotation(ProcessorClassNames.NULLABLE)
            .returns(FrontendClassNames.FRONTEND_OPTION)
            .addParameter(ParameterSpec.builder(ClassName.get(String.class), ID, Modifier.FINAL).build())
            .addStatement("return $T.<$T>optionOf($N, $S, $L, $L)", FrontendClassNames.FRONTEND_PICKER, search.idType(),
                ID, search.label(), parse(search), lookup(field))
            .build();
    }

    // The submitted identifier names a row to read, not one to find in a listed page, so a row past the first page
    // can be chosen; the related entity's read still refuses what the viewer may not read.
    private MethodSpec searchedChooseMethod(final FrontendFieldModel field, final FrontendPickerSearches.Plan search) {

        final boolean required = pickers.required(field);
        final MethodSpec.Builder method = MethodSpec.methodBuilder(field.name()).addModifiers(Modifier.PUBLIC);

        if (!required) {

            method.addAnnotation(ProcessorClassNames.NULLABLE);
        }
        method.addParameter(ParameterSpec.builder(ClassName.get(String.class), ID, Modifier.FINAL)
            .addAnnotation(ProcessorClassNames.NULLABLE)
            .build());

        if (binding.clientBound()) {

            final TypeName related = field.type();
            return method.returns(related)
                .addStatement(RETURN,
                    answer(required,
                        CodeBlock.of("$T.<$T, $T>foundReference($T.class, $N, $S, $L, $L)",
                            FrontendClassNames.FRONTEND_PICKER, related, search.idType(), related, ID, field.name(),
                            parse(search), lookup(field)),
                        field))
                .build();
        }
        final TypeName related = propertyOf(metadata, field.name()).relationship().targetModelType();
        return method.returns(related)
            .addStatement(RETURN,
                answer(required,
                    CodeBlock.of("$T.<$T, $T>found($N, $S, $L, $L)", FrontendClassNames.FRONTEND_PICKER, related,
                        search.idType(), ID, field.name(), parse(search), lookup(field)),
                    field))
            .build();
    }

    private static CodeBlock parse(final FrontendPickerSearches.Plan search) {

        return CodeBlock.of("$N -> $L", VALUE, FrontendCoercion.coerce(CodeBlock.of("$N", VALUE), search.idType()));
    }

    private CodeBlock lookup(final FrontendFieldModel field) {

        if (binding.reactiveBound()) {

            return CodeBlock.of("$N -> $T.await($N.findById($N))", IDENTIFIER,
                FrontendClassNames.REACTIVE_FRONTEND_BRIDGE, rowsField(field), IDENTIFIER);
        }
        return CodeBlock.of("$N -> $N.findById($N)", IDENTIFIER, rowsField(field), IDENTIFIER);
    }

    private MethodSpec optionsMethod(final FrontendFieldModel field) {

        final ClassName target = targetOf(metadata, field.name());

        return MethodSpec.methodBuilder(FrontendPickers.optionsMethod(field))
            .addModifiers(Modifier.PUBLIC)
            .returns(ParameterizedTypeName.get(FrontendClassNames.LIST, FrontendClassNames.FRONTEND_OPTION))
            .addStatement("return $T.of($L, $S)", FrontendClassNames.FRONTEND_OPTIONS,
                FrontendRelatedRows.read(binding, rowsField(field), target), field.presentation().optionLabel())
            .build();
    }

    // The service-bound form writes the related domain row; the client-bound request carries the related type
    // with its identifier alone, which is all the server reads of it.
    private MethodSpec chooseMethod(final FrontendFieldModel field, final ClassName target) {

        final boolean required = pickers.required(field);
        final MethodSpec.Builder method = MethodSpec.methodBuilder(field.name()).addModifiers(Modifier.PUBLIC);

        if (!required) {

            method.addAnnotation(ProcessorClassNames.NULLABLE);
        }
        method.addParameter(ParameterSpec.builder(ClassName.get(String.class), ID, Modifier.FINAL)
            .addAnnotation(ProcessorClassNames.NULLABLE)
            .build());
        final CodeBlock rows = FrontendRelatedRows.read(binding, rowsField(field), target);

        if (binding.clientBound()) {

            final TypeName related = field.type();
            return method.returns(related)
                .addStatement(RETURN,
                    answer(required,
                        CodeBlock.of("$T.referenceTo($T.class, $L, $N, $S)", FrontendClassNames.FRONTEND_PICKER,
                            related, rows, ID, field.name()),
                        field))
                .build();
        }
        final TypeName related = propertyOf(metadata, field.name()).relationship().targetModelType();
        return method.returns(related)
            .addStatement(RETURN,
                answer(required,
                    CodeBlock.of("$T.chosen($L, $N, $S)", FrontendClassNames.FRONTEND_PICKER, rows, ID, field.name()),
                    field))
            .build();
    }

    // A relationship the entity cannot be stored without is refused as invalid input when nothing was chosen, so the
    // submission fails the way an identifier nobody offered does, not as a storage error.
    private static CodeBlock answer(final boolean required, final CodeBlock choice, final FrontendFieldModel field) {

        if (required) {

            return CodeBlock.of("$T.required($L, $S)", FrontendClassNames.FRONTEND_PICKER, choice, field.name());
        }
        return choice;
    }

    private static PropertyDescriptor propertyOf(final EntityMetadata metadata, final String field) {

        for (final PropertyDescriptor property: metadata.properties()) {

            if (property.fieldName().equals(field) && property.relationship() != null) {

                return property;
            }
        }
        throw new IllegalStateException("The form field " + field + " names no relationship.");
    }

    private static ClassName targetOf(final EntityMetadata metadata, final String field) {

        return propertyOf(metadata, field).relationship().targetSourceType();
    }

    private static String rowsField(final FrontendFieldModel field) {

        return field.name() + ROWS_SUFFIX;
    }
}
