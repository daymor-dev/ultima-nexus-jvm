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
import java.util.Optional;
import java.util.function.Function;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.FrontendViewModel.FrontendFieldModel;

/**
 * The to-one relationships a generated Vaadin form or htmx controller lets the viewer choose, and how each is
 * wired.
 *
 * <p>
 * A relationship is not text: the form offers the related rows the viewer may read, submits the chosen row's
 * identifier, and the write assembly turns it back into the related row through the generated
 * {@code {Entity}FrontendPickerAccessor}. Which fields those are, what the form calls on the accessor, and where the
 * accessor lives are decided here once, so the form, the controller and the accessor cannot disagree.
 * </p>
 *
 * {@snippet :
 *
 * FrontendPickers pickers = FrontendPickers.of(metadata, view.fields());
 *
 * CodeBlock team = pickers.value(teamField, CodeBlock.of("values.get($S)", "team"));
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class FrontendPickers {

    /** The constructor parameter and field a generated form holds the accessor in. */
    static final String PARAM = "pickers";

    /** The suffix of the generated accessor. */
    private static final String ACCESSOR_SUFFIX = "FrontendPickerAccessor";

    /** The subpackage the generated frontend glue is emitted into. */
    private static final String FRONTEND_SUBPACKAGE = ".frontend";

    /** The suffix of the accessor method listing a relationship's choices. */
    private static final String OPTIONS_SUFFIX = "Options";

    /** The entity under generation. */
    private final EntityMetadata metadata;

    /** The fields the form chooses, in declaration order. */
    private final List<FrontendFieldModel> chosen;

    /** How the pickers search the related rows. */
    private final FrontendPickerSearches searches;

    private FrontendPickers(
        final EntityMetadata metadata, final List<FrontendFieldModel> fields, final FrontendPickerSearches searches) {

        this.metadata = metadata;
        this.chosen = fields;
        this.searches = searches;
    }

    /**
     * Resolves the pickers among a form's input fields.
     *
     * @param  metadata the entity under generation.
     * @param  inputs   the fields the form shows.
     * @return          the pickers.
     */
    static FrontendPickers of(final EntityMetadata metadata, final List<FrontendFieldModel> inputs) {

        return new FrontendPickers(metadata, inputs.stream().filter(FrontendPickers::picks).toList(),
            FrontendPickerSearches.none());
    }

    /**
     * Returns these pickers, searching the related rows where the related entity allows it.
     *
     * @param  resolved how each picker searches.
     * @return          the pickers.
     */
    FrontendPickers searching(final FrontendPickerSearches resolved) {

        return new FrontendPickers(metadata, chosen, resolved);
    }

    /**
     * Returns how the pickers search the related rows.
     *
     * @return the searches.
     */
    FrontendPickerSearches searchPlans() {

        return searches;
    }

    /**
     * Returns whether the form edits the field by choosing a related row.
     *
     * @param  field the form field.
     * @return       {@code true} for an editable to-one relationship.
     */
    static boolean picks(final FrontendFieldModel field) {

        return field.editable() && field.link().toOne();
    }

    /**
     * Returns whether the form has any relationship to choose.
     *
     * @return {@code true} when an accessor is needed.
     */
    boolean applies() {

        return !chosen.isEmpty();
    }

    /**
     * Returns the relationships the form chooses.
     *
     * @return the fields, in declaration order.
     */
    List<FrontendFieldModel> fields() {

        return chosen;
    }

    /**
     * Returns the generated accessor's type.
     *
     * @return the type.
     */
    ClassName accessorType() {

        return ClassName.get(metadata.packageName() + FRONTEND_SUBPACKAGE,
            metadata.entitySimpleName() + ACCESSOR_SUFFIX);
    }

    /**
     * Returns the name of the accessor method listing a relationship's choices.
     *
     * @param  field the relationship.
     * @return       the method name.
     */
    static String optionsMethod(final FrontendFieldModel field) {

        return field.name() + OPTIONS_SUFFIX;
    }

    /**
     * Returns the value a submitted form field assembles to: the related row for a relationship, and the field's own
     * coercion otherwise.
     *
     * <p>
     * A field shown with a relationship is assembled to {@code null} while that relationship is empty, so a value the
     * browser or a crafted request still carries for it is ignored.
     * </p>
     *
     * @param  field      the form field.
     * @param  raw        the expression reading the submitted text.
     * @param  restricted the entity's write-restricted fields.
     * @param  rawOf      reads the submitted text of another field of the form, by name.
     * @return            the value expression.
     */
    CodeBlock writeValue(
        final FrontendFieldModel field, final CodeBlock raw, final FrontendRestrictedWritesEmission restricted,
        final Function<String, CodeBlock> rawOf) {

        if (picks(field)) {

            return FrontendConditionalFields.guarded(field, CodeBlock.of("$N.$L($L)", PARAM, field.name(), raw), rawOf);
        }
        return FrontendConditionalFields.guarded(field, restricted.value(field, raw), rawOf);
    }

    /**
     * Returns the Vaadin form field declaring a relationship's picker.
     *
     * @param  field    the relationship.
     * @param  model    the type the form edits.
     * @param  accessor the model's read accessor for the relationship.
     * @return          the field's declaration.
     */
    CodeBlock vaadinField(final FrontendFieldModel field, final ClassName model, final String accessor) {

        return picker(FrontendClassNames.FRONTEND_FORM_FIELD, field, model, accessor);
    }

    /**
     * Returns the htmx form field declaring a relationship's picker.
     *
     * @param  field    the relationship.
     * @param  model    the type the form edits.
     * @param  accessor the model's read accessor for the relationship.
     * @return          the field's declaration.
     */
    CodeBlock htmxField(final FrontendFieldModel field, final ClassName model, final String accessor) {

        return picker(FrontendClassNames.HTMX_FIELD, field, model, accessor);
    }

    private CodeBlock picker(
        final ClassName fieldType, final FrontendFieldModel field, final ClassName model, final String accessor) {

        final CodeBlock choices;
        final String factory;
        final Optional<FrontendPickerSearches.Plan> search = searches.of(field.name());

        if (search.isPresent()) {

            factory = "searchingPicker";
            choices = FrontendPickerSearches.declaration(PARAM, field);
        } else {

            factory = "picker";
            choices = CodeBlock.of("$N::$L", PARAM, optionsMethod(field));
        }
        return FrontendConditionalFields.gated(field, CodeBlock.of("$T.<$T>$L($S, $S, $L, $L, $T::$L, $L)", fieldType,
            model, factory, field.name(), field.label(), field.editable(), required(field), model, accessor, choices));
    }

    /**
     * Returns whether the entity cannot be stored without the relationship, which is so when it is not declared
     * {@code @Nullable}.
     *
     * @param  field the relationship.
     * @return       {@code true} when a row must be chosen.
     */
    boolean required(final FrontendFieldModel field) {

        return metadata.properties()
            .stream()
            .filter(property -> property.fieldName().equals(field.name()))
            .anyMatch(property -> !property.isNullable());
    }
}
