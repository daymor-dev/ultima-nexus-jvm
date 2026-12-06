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
import java.util.Set;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.ParameterSpec;
import com.squareup.javapoet.ParameterizedTypeName;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.ValidationGroupsConfig;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.ProcessorClassNames;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.WriteValidationGroups;
import dev.daymor.ultimanexus.jvm.processor.common.resolve.RequiredOnCreateFields;
import dev.daymor.ultimanexus.jvm.processor.common.security.RestrictedWriteRules;
import dev.daymor.ultimanexus.jvm.processor.java.spring.DomainTypes;
import dev.daymor.ultimanexus.jvm.processor.java.spring.SpringClassNames;

/**
 * Emits an entity's restricted-field write check for the surfaces that hand a
 * model straight to the input ports — the command line and broker messages.
 *
 * <p>
 * Both the rule list and the field reader are generated from
 * {@link RestrictedWriteRules}, the resolution every write surface shares,
 * so the reader always covers exactly the fields the rules name. An entity
 * restricting no write gets {@code CommandFieldAccess.none()}, and its
 * generated binding needs no principal at all.
 * </p>
 *
 * {@snippet :
 *
 * CommandFieldAccessEmission emission = new CommandFieldAccessEmission(metadata, domainType);
 *
 * if (emission.restricts()) {
 *
 *     CodeBlock access = emission.access(CodeBlock.of("principal.getIfAvailable(CliPrincipal::anonymous).roles()"));
 * }
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class CommandFieldAccessEmission {

    /** The generated binding's parameter providing the application's command validator. */
    private static final String VALIDATORS = "commandValidators";

    /** One constructor argument of the emitted check, followed by the next one's line. */
    private static final String ARGUMENT_LINE = "$L,\n";

    /** One case of the reader's switch, returning the model's accessor for the field. */
    private static final String CASE = "case $S -> $N.$N();\n";

    /** The reader lambda's model parameter. */
    private static final String MODEL = "model";

    /** The reader lambda's field-name parameter. */
    private static final String FIELD = "field";

    /** The entity whose check is emitted. */
    private final EntityMetadata metadata;

    /** The model type the check reads, as the surface's dispatcher binds it. */
    private final ClassName modelType;

    /** The entity's write-restricted fields. */
    private final List<RestrictedWriteRules.Rule> rules;

    /** The entity's fields read masked by a principal without their roles. */
    private final List<RestrictedWriteRules.MaskedRule> masked;

    /**
     * Creates the emission for one entity.
     *
     * @param metadata  the entity metadata.
     * @param modelType the model type the surface writes.
     */
    CommandFieldAccessEmission(final EntityMetadata metadata, final ClassName modelType) {

        this.metadata = metadata;
        this.modelType = modelType;
        this.rules = RestrictedWriteRules.of(metadata);
        this.masked = RestrictedWriteRules.maskedReads(metadata);
    }

    /**
     * Returns whether the entity restricts any write or masks a field on read,
     * so the binding needs the surface's principal.
     *
     * @return {@code true} when at least one field is write-restricted or read
     *         masked.
     */
    boolean restricts() {

        return !rules.isEmpty() || !masked.isEmpty();
    }

    /**
     * Returns the binding parameter the write checks read the application's
     * command validator from; absent when the application configures no
     * validation, in which case commands go unvalidated as REST bodies do.
     *
     * @return the {@code ObjectProvider<CommandValidator>} parameter.
     */
    static ParameterSpec validatorsParameter() {

        return ParameterSpec
            .builder(ParameterizedTypeName.get(SpringClassNames.OBJECT_PROVIDER, ProcessorClassNames.COMMAND_VALIDATOR),
                VALIDATORS)
            .build();
    }

    /**
     * Returns the expression building every check the dispatcher runs on a
     * model before writing it: the restricted-field check when the entity
     * restricts a field, the required-on-create check when a create must
     * carry a field, then the Bean Validation check over the groups the
     * entity's REST peer names. A patch passes only the restricted-field
     * check: the other two judge a whole model and accept a partial one.
     *
     * <p>
     * The required-on-create check is emitted rather than left to Bean
     * Validation because a command writes the domain model, which carries only
     * the constraints the author declared; the requirement the generator
     * derives lives on the REST request type.
     * </p>
     *
     * @param  actingRoles the expression yielding the acting principal's roles;
     *                     unused when the entity restricts nothing.
     * @return             the {@code CommandWriteCheck} expression.
     */
    CodeBlock writeChecks(final CodeBlock actingRoles) {

        final ValidationGroupsConfig groups = metadata.dtoContext().validationGroups();
        final CodeBlock validation = CodeBlock.of("$N.getIfAvailable($T::none).<$T>checking($L, $L)", VALIDATORS,
            ProcessorClassNames.COMMAND_VALIDATOR, modelType,
            WriteValidationGroups.listLiteral(WriteValidationGroups.createGroups(groups)),
            WriteValidationGroups.listLiteral(WriteValidationGroups.replaceGroups(groups)));
        final List<CodeBlock> checks = new ArrayList<>(3);

        if (restricts()) {

            checks.add(access(actingRoles));
        }
        requiredOnCreate().ifPresent(checks::add);
        checks.add(validation);
        return CodeBlock.of("$L$L", CodeBlock.join(checks, "\n.andThen("), ")".repeat(checks.size() - 1));
    }

    private Optional<CodeBlock> requiredOnCreate() {

        final List<PropertyDescriptor> required
            = metadata.properties().stream().filter(RequiredOnCreateFields::isMarked).toList();

        if (required.isEmpty()) {

            return Optional.empty();
        }
        final CodeBlock.Builder check
            = CodeBlock.builder().add("$T.<$T>builder()", ProcessorClassNames.REQUIRED_ON_CREATE_CHECK, modelType);

        for (final PropertyDescriptor property: required) {

            check.add("\n.field($S, $T::$N)", property.fieldName(), modelType, accessorOf(property));
        }
        return Optional.of(check.add("\n.build()").build());
    }

    /**
     * Returns the expression building the entity's {@code CommandFieldAccess}.
     *
     * @param  actingRoles the expression yielding the acting principal's roles;
     *                     unused when the entity restricts nothing.
     * @return             the {@code CommandFieldAccess} expression.
     */
    private CodeBlock access(final CodeBlock actingRoles) {

        if (!restricts()) {

            return CodeBlock.of("$T.<$T>none()", RestrictedWriteClassNames.COMMAND_FIELD_ACCESS, modelType);
        }
        return CodeBlock.builder()
            .add("new $T<$T>(", RestrictedWriteClassNames.COMMAND_FIELD_ACCESS, modelType)
            .add(ARGUMENT_LINE, writesOf(rules, masked))
            .add(ARGUMENT_LINE, reader())
            .add("$L)", actingRoles)
            .build();
    }

    /**
     * Returns the expression building a {@code RestrictedFieldWrites} over the
     * given rules — the literal every restricted-field check is built from.
     *
     * @param  writeRules  the entity's write-restricted fields.
     * @param  maskedReads the entity's fields read masked by a principal
     *                     without their roles.
     * @return             the {@code RestrictedFieldWrites.of(...)} expression.
     */
    static CodeBlock writesOf(
        final List<RestrictedWriteRules.Rule> writeRules, final List<RestrictedWriteRules.MaskedRule> maskedReads) {

        final List<CodeBlock> entries = new ArrayList<>(writeRules.size());

        for (final RestrictedWriteRules.Rule rule: writeRules) {

            entries.add(CodeBlock.of("new $T($S, $T.of($L), $L)", RestrictedWriteClassNames.RESTRICTED_FIELD_WRITE,
                rule.field(), Set.class, rolesOf(rule.roles()), rule.requiredOnCreate()));
        }
        final List<CodeBlock> masks = new ArrayList<>(maskedReads.size());

        for (final RestrictedWriteRules.MaskedRule rule: maskedReads) {

            masks.add(
                CodeBlock.of("new $T($S, $T.of($L), $T.$L)", RestrictedWriteClassNames.MASKED_READ_WRITE, rule.field(),
                    Set.class, rolesOf(rule.roles()), RestrictedWriteClassNames.MASK_STRATEGY, rule.mask().name()));
        }

        if (masks.isEmpty()) {

            return CodeBlock.of("$T.of($T.of($L))", RestrictedWriteClassNames.RESTRICTED_FIELD_WRITES, List.class,
                CodeBlock.join(entries, ", "));
        }
        return CodeBlock.of("$T.of($T.of($L), $T.of($L))", RestrictedWriteClassNames.RESTRICTED_FIELD_WRITES,
            List.class, CodeBlock.join(entries, ", "), List.class, CodeBlock.join(masks, ", "));
    }

    private static CodeBlock rolesOf(final List<String> names) {

        final List<CodeBlock> roles = new ArrayList<>(names.size());

        for (final String role: names) {

            roles.add(CodeBlock.of("$S", role));
        }
        return CodeBlock.join(roles, ", ");
    }

    private CodeBlock reader() {

        final CodeBlock.Builder reader = CodeBlock.builder().add("($N, $N) -> switch ($N) {\n$>", MODEL, FIELD, FIELD);

        for (final RestrictedWriteRules.Rule rule: rules) {

            reader.add(CASE, rule.field(), MODEL, accessorOf(rule.property()));
        }

        for (final RestrictedWriteRules.MaskedRule rule: masked) {

            reader.add(CASE, rule.field(), MODEL, accessorOf(rule.property()));
        }
        return reader.add("default -> null;\n$<}").build();
    }

    private String accessorOf(final PropertyDescriptor property) {

        return DomainTypes.readAccessor(metadata, modelType, property.fieldName(), property.type());
    }
}
