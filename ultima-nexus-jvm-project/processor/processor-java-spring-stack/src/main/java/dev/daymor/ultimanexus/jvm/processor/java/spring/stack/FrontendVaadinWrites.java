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

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterSpec;
import com.squareup.javapoet.ParameterizedTypeName;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.FrontendViewModel.FrontendFieldModel;

/**
 * What a generated Vaadin form declares for its fields and how it assembles the submitted text into the write body.
 *
 * <p>
 * The form reports its inputs as a map of strings. Each editable field is declared once for the form and read back
 * once for the write: a to-one relationship is chosen from the related rows and read back as the chosen row, a
 * restricted field is read back only when the viewer may write it, and every other field is coerced to its declared
 * type.
 * </p>
 *
 * {@snippet :
 *
 * FrontendVaadinWrites writes = new FrontendVaadinWrites(metadata, binding, fields, ownership, restricted, pickers);
 *
 * MethodSpec assemble = writes.assembleMethod();
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class FrontendVaadinWrites {

    /** Reads one submitted form value by field name. */
    private static final String VALUES_GET = "values.get($S)";

    /** {@code return $L} statement template. */
    private static final String RETURN_CODE = "return $L";

    /** The entity under generation. */
    private final EntityMetadata metadata;

    /** The data-binding resolver (service vs client). */
    private final FrontendBinding binding;

    /** The fields the form shows. */
    private final List<FrontendFieldModel> fields;

    /** What the entity's row ownership adds to the form. */
    private final FrontendOwnershipEmission ownership;

    /** What the entity's write-restricted fields add to the form. */
    private final FrontendRestrictedWritesEmission restricted;

    /** The to-one relationships the form lets the viewer choose. */
    private final FrontendPickers pickers;

    /**
     * Creates the form's write description.
     *
     * @param metadata   the entity under generation.
     * @param binding    the data-binding resolver.
     * @param fields     the fields the form shows.
     * @param ownership  what the entity's row ownership adds to the form.
     * @param restricted what the entity's write-restricted fields add to the form.
     * @param pickers    the to-one relationships the form lets the viewer choose.
     */
    FrontendVaadinWrites(
        final EntityMetadata metadata, final FrontendBinding binding, final List<FrontendFieldModel> fields,
        final FrontendOwnershipEmission ownership, final FrontendRestrictedWritesEmission restricted,
        final FrontendPickers pickers) {

        this.metadata = metadata;
        this.binding = binding;
        this.fields = fields;
        this.ownership = ownership;
        this.restricted = restricted;
        this.pickers = pickers;
    }

    /**
     * Returns the list of field declarations the form is built from.
     *
     * @param  model the type the form edits.
     * @return       the {@code List.of(...)} expression.
     */
    CodeBlock formFields(final ClassName model) {

        final List<CodeBlock> declarations = new ArrayList<>();

        for (final FrontendFieldModel field: fields) {

            declarations.add(formField(field, model));
        }
        return CodeBlock.of("$T.of($L)", FrontendClassNames.LIST, CodeBlock.join(declarations, ", "));
    }

    /**
     * Returns the call assembling the write body of a create.
     *
     * @return the call.
     */
    CodeBlock createCall() {

        return CodeBlock.of("assemble(values$L)", assembleArgument());
    }

    /**
     * Returns the call assembling the write body of an update.
     *
     * @return the call.
     */
    CodeBlock updateCall() {

        return CodeBlock.of("assembleForUpdate(id, values$L)", assembleArgument());
    }

    /**
     * Returns the method assembling the write body of a create.
     *
     * @return the method.
     */
    MethodSpec assembleMethod() {

        final EditableFields editable = editableFields();

        return MethodSpec.methodBuilder("assemble")
            .addModifiers(Modifier.PRIVATE, Modifier.STATIC)
            .returns(binding.writeBodyType())
            .addParameters(assembleParameters())
            .addStatement(RETURN_CODE, binding.assembleBody(editable.names(), editable.values()))
            .build();
    }

    /**
     * Returns the method assembling the write body of an update.
     *
     * @return the method.
     */
    MethodSpec assembleForUpdateMethod() {

        final EditableFields editable = editableFields();
        final CodeBlock idFromRoute = FrontendCoercion.coerce(CodeBlock.of("id"), metadata.boxedIdType());

        return MethodSpec.methodBuilder("assembleForUpdate")
            .addModifiers(Modifier.PRIVATE, Modifier.STATIC)
            .returns(binding.writeBodyType())
            .addParameter(ClassName.get(String.class), "id", Modifier.FINAL)
            .addParameters(assembleParameters())
            .addStatement(RETURN_CODE, binding.assembleUpdateBody(idFromRoute, editable.names(), editable.values()))
            .build();
    }

    private CodeBlock formField(final FrontendFieldModel field, final ClassName model) {

        if (FrontendPickers.picks(field)) {

            return pickers.vaadinField(field, model, binding.accessor(field.name(), field.type()));
        }
        return FrontendConditionalFields.gated(field,
            CodeBlock.of("new $T<>($S, $S, $L, $T::$L)", FrontendClassNames.FRONTEND_FORM_FIELD, field.name(),
                field.label(), field.editable(), model, binding.accessor(field.name(), field.type())));
    }

    private EditableFields editableFields() {

        final List<String> names = new ArrayList<>();
        final List<CodeBlock> values = new ArrayList<>();

        for (final FrontendFieldModel field: fields) {

            if (field.editable()) {

                names.add(field.name());
                values.add(pickers.writeValue(field, CodeBlock.of(VALUES_GET, field.name()), restricted,
                    relation -> CodeBlock.of(VALUES_GET, relation)));
            }
        }

        if (ownership.applies()) {

            names.add(ownership.ownerName());
            values.add(ownership.ownerValue(CodeBlock.of(VALUES_GET, ownership.ownerName())));
        }
        return new EditableFields(names, values);
    }

    // The static assembly reads the related rows through the accessor the form was constructed with.
    private CodeBlock assembleArgument() {

        if (pickers.applies()) {

            return CodeBlock.of(", $N", FrontendPickers.PARAM);
        }
        return CodeBlock.of("");
    }

    private List<ParameterSpec> assembleParameters() {

        final ParameterSpec values = ParameterSpec.builder(
            ParameterizedTypeName.get(FrontendClassNames.MAP, ClassName.get(String.class), ClassName.get(String.class)),
            "values", Modifier.FINAL).build();

        if (pickers.applies()) {

            return List.of(values,
                ParameterSpec.builder(pickers.accessorType(), FrontendPickers.PARAM, Modifier.FINAL).build());
        }
        return List.of(values);
    }

    /**
     * The ordered editable-field write assembly shared by the create and update assemble methods: the field names and
     * their coerced value expressions, aligned by index.
     *
     * @param names  the editable field names, in declaration order
     * @param values the coerced value expressions, aligned with names
     */
    private record EditableFields(List<String> names, List<CodeBlock> values) {}
}
