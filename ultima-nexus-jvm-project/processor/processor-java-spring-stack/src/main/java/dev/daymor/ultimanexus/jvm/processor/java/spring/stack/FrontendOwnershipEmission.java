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
import com.squareup.javapoet.FieldSpec;
import com.squareup.javapoet.MethodSpec;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.FrontendOwnershipModel;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.FrontendViewModel;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.FrontendViewModel.FrontendFieldModel;

/**
 * Emits what an entity's {@code @OwnedBy} declaration adds to its generated Vaadin
 * views and htmx controller.
 *
 * <p>
 * Both renderers follow one rule from the neutral UI contract ({@code UiOwnership}),
 * so they offer the same actions on the same row: the generated class holds the
 * rule as a constant, learns its viewer through an injected {@code UiViewerSource},
 * gates each row's Edit and Delete on the row's owner, drops the owner from the form
 * inputs, and still writes the owner — decided, never typed — so an update never
 * drops or moves it.
 * </p>
 *
 * {@snippet :
 *
 * FrontendOwnershipEmission ownership = new FrontendOwnershipEmission(metadata, binding, view);
 *
 * if (ownership.applies()) {
 *
 *     type.addField(ownership.ruleField());
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    FrontendOwnershipModel
 * @since  0.9.0
 */
final class FrontendOwnershipEmission {

    /** The constant holding the entity's ownership rule. */
    static final String CONSTANT = "OWNERSHIP";

    /** The viewer-source constructor parameter and field name. */
    static final String VIEWERS = "viewers";

    /** The resolved ownership of the entity. */
    private final FrontendOwnershipModel ownership;

    /** The data-binding resolver (service vs client). */
    private final FrontendBinding binding;

    /** The owner field the form's writes carry, or {@code null} when the entity is not owned. */
    private final @Nullable FrontendFieldModel owner;

    /**
     * Creates the emission for one entity's views.
     *
     * @param metadata the entity metadata
     * @param binding  the data-binding resolver
     * @param view     the neutral view model
     */
    FrontendOwnershipEmission(
        final EntityMetadata metadata, final FrontendBinding binding, final FrontendViewModel view) {

        this.ownership = FrontendOwnershipModel.of(metadata);
        this.binding = binding;
        this.owner = ownership.carriedOwner(view.fields());
    }

    /**
     * Whether the views follow an ownership rule at all.
     *
     * @return {@code true} for an owned entity whose form holds the owner.
     */
    boolean applies() {

        return owner != null;
    }

    /**
     * The form fields rendered as inputs: every field but the owner.
     *
     * @param  fields the view's form fields
     * @return        the inputs
     */
    List<FrontendFieldModel> inputFields(final List<FrontendFieldModel> fields) {

        return ownership.inputFields(fields);
    }

    /**
     * The owner property's name.
     *
     * @return the owner field name
     */
    String ownerName() {

        return ownerField().name();
    }

    /**
     * The {@code private static final UiOwnership OWNERSHIP} constant.
     *
     * @return the field
     */
    FieldSpec ruleField() {

        final List<CodeBlock> roles = new ArrayList<>();

        for (final String role: ownership.sharedRoles()) {

            roles.add(CodeBlock.of("$S", role));
        }

        return FieldSpec
            .builder(FrontendClassNames.UI_OWNERSHIP, CONSTANT, Modifier.PRIVATE, Modifier.STATIC, Modifier.FINAL)
            .initializer("new $T($T.of($L), $L)", FrontendClassNames.UI_OWNERSHIP, FrontendClassNames.SET,
                CodeBlock.join(roles, ", "), ownership.tracksSubject())
            .build();
    }

    /**
     * Adds the {@code UiViewerSource viewers} constructor parameter.
     *
     * @param constructor the constructor being built
     */
    void addViewerParameter(final MethodSpec.Builder constructor) {

        constructor.addParameter(FrontendClassNames.UI_VIEWER_SOURCE, VIEWERS, Modifier.FINAL);
    }

    /**
     * The owner accessor on the rendered model, as a method reference.
     *
     * @return the {@code Model::getOwner} reference
     */
    CodeBlock ownerOf() {

        final FrontendFieldModel field = ownerField();
        final ClassName model = binding.modelType();

        return CodeBlock.of("$T::$L", model, binding.accessor(field.name(), field.type()));
    }

    /**
     * Reads the owner a row carries.
     *
     * @param  row the row expression
     * @return     the owner read
     */
    CodeBlock ownerOf(final CodeBlock row) {

        final FrontendFieldModel field = ownerField();

        return CodeBlock.of("$L.$L()", row, binding.accessor(field.name(), field.type()));
    }

    /**
     * The owner as the write body carries it, coerced from its submitted string.
     *
     * <p>
     * An absent owner stays absent rather than being parsed: {@code null} is what a
     * shared row, or a create the server stamps, submits.
     * </p>
     *
     * @param  raw the submitted string expression, possibly {@code null}
     * @return     the coerced owner expression
     */
    CodeBlock ownerValue(final CodeBlock raw) {

        final FrontendFieldModel field = ownerField();
        final CodeBlock coerced = FrontendCoercion.coerce(raw, field.type(), field.isEnum());

        if (coerced.equals(raw)) {

            return raw;
        }
        return CodeBlock.of("$L == null ? null : $L", raw, coerced);
    }

    private FrontendFieldModel ownerField() {

        if (owner == null) {

            throw new IllegalStateException("the entity carries no owner field");
        }
        return owner;
    }
}
