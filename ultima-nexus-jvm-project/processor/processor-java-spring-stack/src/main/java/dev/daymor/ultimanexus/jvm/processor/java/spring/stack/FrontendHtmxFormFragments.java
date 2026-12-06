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

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterSpec;
import com.squareup.javapoet.ParameterizedTypeName;

import dev.daymor.ultimanexus.jvm.processor.common.adapter.FrontendViewModel.FrontendFieldModel;

/**
 * The two fragments an htmx form asks the server for, which the generated controller serves beside its own routes.
 *
 * <p>
 * A searching drop-down is refilled with the rows matching what was typed, and the fields shown with a relationship
 * are replaced whenever that relationship changes. Each is emitted only when the entity has something to ask about.
 * </p>
 *
 * {@snippet :
 *
 * List<MethodSpec> methods
 *     = new FrontendHtmxFormFragments(pickers, inputs, fields, "/ui/tickets", method -> {}).methods();
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class FrontendHtmxFormFragments {

    /** The annotation member naming a mapping's path. */
    private static final String VALUE = "value";

    /** The Spring model parameter. */
    private static final String MODEL_PARAM = "model";

    /** The path variable naming a form field. */
    private static final String FIELD_PARAM = "field";

    /** The path under the entity's base the form is served at. */
    private static final String FORM_PATH = "/form";

    /** The to-one relationships the form chooses. */
    private final FrontendPickers pickers;

    /** The fields the form edits. */
    private final List<FrontendFieldModel> inputs;

    /** The expression declaring the form's fields. */
    private final CodeBlock fields;

    /** The entity's UI base path. */
    private final String uiBasePath;

    /** Adds what the entity's restricted fields add to a form model. */
    private final Consumer<MethodSpec.Builder> restrictedAttributes;

    /**
     * Creates the fragments of one controller.
     *
     * @param pickers              the to-one relationships the form chooses.
     * @param inputs               the fields the form edits.
     * @param fields               the expression declaring the form's fields.
     * @param uiBasePath           the entity's UI base path.
     * @param restrictedAttributes adds what the entity's restricted fields add to a form model.
     */
    FrontendHtmxFormFragments(
        final FrontendPickers pickers, final List<FrontendFieldModel> inputs, final CodeBlock fields,
        final String uiBasePath, final Consumer<MethodSpec.Builder> restrictedAttributes) {

        this.pickers = pickers;
        this.inputs = inputs;
        this.fields = fields;
        this.uiBasePath = uiBasePath;
        this.restrictedAttributes = restrictedAttributes;
    }

    /**
     * Returns the handlers the controller needs.
     *
     * @return the handlers; none when nothing on the form is searched or conditional.
     */
    List<MethodSpec> methods() {

        final List<MethodSpec> fragments = new ArrayList<>();

        if (pickers.fields().stream().anyMatch(field -> pickers.searchPlans().of(field.name()).isPresent())) {

            fragments.add(pickerOptions());
        }

        if (inputs.stream().anyMatch(field -> field.editable() && field.presentation().conditional())) {

            fragments.add(shownWith());
        }
        return fragments;
    }

    // A searching drop-down is refilled with the rows matching what was typed, read through the related entity's own
    // service, so the viewer is offered only what they may read. The row the field holds stays among them.
    private MethodSpec pickerOptions() {

        return MethodSpec.methodBuilder("pickerOptions")
            .addModifiers(Modifier.PUBLIC)
            .addAnnotation(getMapping(FORM_PATH + "/picker/{field}"))
            .returns(String.class)
            .addParameter(namedPathVariable(FIELD_PARAM))
            .addParameter(ParameterSpec.builder(String.class, "term", Modifier.FINAL)
                .addAnnotation(AnnotationSpec.builder(FrontendClassNames.REQUEST_PARAM)
                    .addMember(VALUE, "$T.SEARCH_PARAM", FrontendClassNames.HTMX_VIEW_SUPPORT)
                    .addMember("defaultValue", "$S", "")
                    .build())
                .build())
            .addParameter(requestValues())
            .addParameter(FrontendClassNames.SPRING_MODEL, MODEL_PARAM, Modifier.FINAL)
            .addStatement("model.addAllAttributes($T.pickerModel($L, $N, term, values.getOrDefault($N, $S)))",
                FrontendClassNames.HTMX_VIEW_SUPPORT, fields, FIELD_PARAM, FIELD_PARAM, "")
            .addStatement("return $T.PICKER_OPTIONS_VIEW", FrontendClassNames.HTMX_VIEW_SUPPORT)
            .build();
    }

    // A field shown with a relationship is on the form only while the relationship has a value, so choosing or
    // clearing one asks for those fields again, as replacements of themselves.
    private MethodSpec shownWith() {

        final MethodSpec.Builder method = MethodSpec.methodBuilder("shownWith")
            .addModifiers(Modifier.PUBLIC)
            .addAnnotation(getMapping(FORM_PATH + "/shown-with/{relation}"))
            .returns(String.class)
            .addParameter(namedPathVariable("relation"))
            .addParameter(requestValues())
            .addParameter(FrontendClassNames.SPRING_MODEL, MODEL_PARAM, Modifier.FINAL)
            .addStatement("model.addAllAttributes($T.dependentsModel($S, $L, relation, values))",
                FrontendClassNames.HTMX_VIEW_SUPPORT, uiBasePath, fields);
        restrictedAttributes.accept(method);
        return method.addStatement("return $T.DEPENDENTS_VIEW", FrontendClassNames.HTMX_VIEW_SUPPORT).build();
    }

    private static ParameterSpec namedPathVariable(final String name) {

        return ParameterSpec.builder(String.class, name, Modifier.FINAL)
            .addAnnotation(
                AnnotationSpec.builder(FrontendClassNames.PATH_VARIABLE).addMember(VALUE, "$S", name).build())
            .build();
    }

    private static ParameterSpec requestValues() {

        return ParameterSpec
            .builder(ParameterizedTypeName.get(FrontendClassNames.MAP, ClassName.get(String.class),
                ClassName.get(String.class)), "values", Modifier.FINAL)
            .addAnnotation(FrontendClassNames.REQUEST_PARAM)
            .build();
    }

    private static AnnotationSpec getMapping(final String path) {

        return AnnotationSpec.builder(FrontendClassNames.GET_MAPPING).addMember(VALUE, "$S", path).build();
    }
}
