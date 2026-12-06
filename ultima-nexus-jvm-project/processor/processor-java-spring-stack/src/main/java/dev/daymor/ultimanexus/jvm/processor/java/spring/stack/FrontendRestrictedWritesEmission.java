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

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.FieldSpec;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.FrontendViewModel.FrontendFieldModel;
import dev.daymor.ultimanexus.jvm.processor.common.security.RestrictedWriteRules;

/**
 * What an entity's write-restricted fields add to its generated Vaadin form and
 * htmx controller.
 *
 * <p>
 * The forms run on the server and hand the model straight to the service, so no
 * serializer guard stands between the viewer and a restricted field. The
 * generated form therefore declares the entity's restricted fields as a
 * {@code RestrictedFieldWrites} constant, shows such a field only to a viewer
 * holding one of its roles, marks it required on create where the row needs it,
 * says so instead of offering a create the viewer can never complete, and checks
 * every submission against the constant before writing. The rules come from
 * {@link RestrictedWriteRules}, the resolution the command line and messaging
 * checks share.
 * </p>
 *
 * {@snippet :
 *
 * FrontendRestrictedWritesEmission restricted = new FrontendRestrictedWritesEmission(metadata);
 *
 * if (restricted.applies()) {
 *
 *     type.addField(restricted.ruleField());
 * }
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class FrontendRestrictedWritesEmission {

    /** The constant holding the entity's restricted fields on a generated view. */
    static final String CONSTANT = "RESTRICTED_WRITES";

    /** The entity's write-restricted fields. */
    private final List<RestrictedWriteRules.Rule> rules;

    /** The entity's fields read masked by a principal without their roles. */
    private final List<RestrictedWriteRules.MaskedRule> masked;

    /** The names of those fields. */
    private final Set<String> restrictedNames;

    /**
     * Resolves the restricted fields of one entity.
     *
     * @param metadata the entity metadata.
     */
    FrontendRestrictedWritesEmission(final EntityMetadata metadata) {

        this.rules = RestrictedWriteRules.of(metadata);
        this.masked = RestrictedWriteRules.maskedReads(metadata);
        final Set<String> names = new LinkedHashSet<>();

        for (final RestrictedWriteRules.Rule rule: rules) {

            names.add(rule.field());
        }
        this.restrictedNames = names;
    }

    /**
     * Returns whether the entity restricts any write, so the form needs its
     * viewer and the restriction constant.
     *
     * @return {@code true} when at least one field is write-restricted or read
     *         masked.
     */
    boolean applies() {

        return !rules.isEmpty() || !masked.isEmpty();
    }

    /**
     * Returns whether the named field is write-restricted.
     *
     * @param  field the field's name.
     * @return       {@code true} when only some roles may write it.
     */
    boolean restricts(final String field) {

        return restrictedNames.contains(field);
    }

    /**
     * Returns whether a submission of the named field is checked: it is
     * write-restricted, or a viewer without its roles reads it masked and must
     * not submit the mask back.
     *
     * @param  field the field's name.
     * @return       {@code true} when the form's enforcement reads the field.
     */
    boolean checks(final String field) {

        return restricts(field) || masked.stream().anyMatch(rule -> rule.field().equals(field));
    }

    /**
     * Returns the {@code RESTRICTED_WRITES} constant a generated view declares.
     *
     * @return the constant.
     */
    FieldSpec ruleField() {

        return FieldSpec
            .builder(RestrictedWriteClassNames.RESTRICTED_FIELD_WRITES, CONSTANT, Modifier.PRIVATE, Modifier.STATIC,
                Modifier.FINAL)
            .initializer(CommandFieldAccessEmission.writesOf(rules, masked))
            .build();
    }

    /**
     * Returns the value a restricted or masked field's submitted text assembles
     * to: nothing when the input was left blank or not sent — a viewer the field
     * is hidden from sends none — and the coerced value otherwise. A field
     * anyone may write and read keeps the plain coercion.
     *
     * @param  field the form field.
     * @param  raw   the expression reading the submitted text.
     * @return       the value expression.
     */
    CodeBlock value(final FrontendFieldModel field, final CodeBlock raw) {

        final CodeBlock coerced = FrontendCoercion.coerce(raw, field.type(), field.isEnum());

        if (!checks(field.name())) {

            return coerced;
        }
        return CodeBlock.of("$L == null || $L.isBlank() ? null : $L", raw, raw, coerced);
    }
}
