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

package dev.daymor.ultimanexus.jvm.processor.java.spring.test.functional;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeSpec;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.action.ActionDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.NamingConventions;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.SampleValues;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.SpringTestClassNames;

/**
 * Emits the {@code FTMessagingActionTest} template-method override on a generated
 * {@code {Entity}MessagingFT} for a message-driven entity carrying business
 * actions.
 *
 * <p>
 * The action suite drives each generated action command over messaging and
 * asserts the mutation persists, so it needs, per action, the consumer operation
 * suffix, a serialized command template carrying the seeded id and a sampled
 * mutated value, and that value to assert against. Only single-target commands
 * (self-mutation and void shapes) with a {@code String} parameter are covered —
 * the {@code String} value gives a column-agnostic assertion the persisted row
 * must carry.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class MessagingActionAccessMethods {

    /** The id placeholder the suite substitutes with the seeded row id. */
    private static final String ID_PLACEHOLDER = "{id}";

    private MessagingActionAccessMethods() {

        // Not instantiable
    }

    /**
     * Returns whether the action-command message suite applies — the entity is
     * message-driven and carries at least one messaging-command action with a
     * {@code String} parameter to assert.
     *
     * @param  metadata the entity metadata
     * @return          {@code true} when the action-command message suite applies
     */
    static boolean applies(final EntityMetadata metadata) {

        return metadata.adapterPlan().hasMessagingInput()
            && metadata.adapterPlan().hasRelationalStore()
            && !coveredActions(metadata).isEmpty();
    }

    /**
     * Returns whether the reactive action-command message suite applies - the entity is reactive message-driven over
     * a relational store, its save function can seed a row, and it carries at least one messaging-command action
     * with a {@code String} parameter to assert.
     *
     * @param  metadata the entity metadata
     * @return          {@code true} when the reactive action-command message suite applies
     */
    static boolean appliesReactive(final EntityMetadata metadata) {

        return MessagingSuiteGates.reactiveAssertableOverTable(metadata) && !coveredActions(metadata).isEmpty();
    }

    /**
     * Returns the action consumer bean names the generated test drives, so they
     * are named in {@code spring.cloud.function.definition}.
     *
     * @param  metadata the entity metadata
     * @param  prefix   the entity's consumer bean-name prefix
     * @return          the action consumer bean names
     */
    static List<String> consumerNames(final EntityMetadata metadata, final String prefix) {

        return coveredActions(metadata).stream()
            .map(covered -> prefix + NamingConventions.capitalize(covered.action().methodName()))
            .toList();
    }

    /**
     * Adds the {@code messagingActionInvocations()} override when the suite
     * applies.
     *
     * @param typeBuilder the messaging FT class builder
     * @param metadata    the entity metadata
     */
    static void addAll(final TypeSpec.Builder typeBuilder, final EntityMetadata metadata) {

        final List<CoveredAction> actions = coveredActions(metadata);

        if (actions.isEmpty()) {

            return;
        }
        typeBuilder.addMethod(invocationsMethod(actions));
    }

    private static List<CoveredAction> coveredActions(final EntityMetadata metadata) {

        final List<CoveredAction> covered = new ArrayList<>();

        for (final ActionDescriptor action: metadata.actions().actions()) {

            final ActionDescriptor.Parameter stringParam = stringParameter(action);

            if (action.isMessagingCommand() && action.operatesOnTarget() && stringParam != null) {

                covered.add(new CoveredAction(action, stringParam));
            }
        }
        return covered;
    }

    private static ActionDescriptor.@Nullable Parameter stringParameter(final ActionDescriptor action) {

        for (final ActionDescriptor.Parameter parameter: action.parameters()) {

            if (ClassName.get(String.class).equals(parameter.type())) {

                return parameter;
            }
        }
        return null;
    }

    private static MethodSpec invocationsMethod(final List<CoveredAction> actions) {

        final ParameterizedTypeName listType
            = ParameterizedTypeName.get(ClassName.get(List.class), SpringTestClassNames.FT_MESSAGING_ACTION_INVOCATION);
        final CodeBlock invocations
            = CodeBlock.join(actions.stream().map(MessagingActionAccessMethods::invocation).toList(), ", ");

        return MethodSpec.methodBuilder("messagingActionInvocations")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(listType)
            .addStatement("return $T.of($L)", List.class, invocations)
            .build();
    }

    private static CodeBlock invocation(final CoveredAction covered) {

        final String suffix = NamingConventions.capitalize(covered.action().methodName());
        final String sample = SampleValues.forStringField(covered.stringParam().name());
        final String template = commandTemplate(covered.action(), covered.stringParam(), sample);

        return CodeBlock.of("new $T($S, $S, $S)", SpringTestClassNames.FT_MESSAGING_ACTION_INVOCATION, suffix, template,
            sample);
    }

    private static String commandTemplate(
        final ActionDescriptor action, final ActionDescriptor.Parameter stringParam, final String sample) {

        final String fields = action.parameters()
            .stream()
            .map(parameter -> "\"" + parameter.name() + "\":" + cellLiteral(parameter, stringParam, sample))
            .collect(Collectors.joining(","));

        return "{\"id\":\"" + ID_PLACEHOLDER + "\"," + fields + "}";
    }

    private static String cellLiteral(
        final ActionDescriptor.Parameter parameter, final ActionDescriptor.Parameter stringParam, final String sample) {

        if (parameter.name().equals(stringParam.name())) {

            return '"' + sample + '"';
        }
        final String literal = FtSampleValue.jsonValue(parameter.type(), parameter.name());

        if (literal == null) {

            return "null";
        }
        return literal;
    }

    /**
     * A covered action paired with the {@code String} parameter whose sampled value
     * the suite asserts the persisted row carries.
     *
     * @param action      the action to drive over messaging
     * @param stringParam the action's first {@code String} parameter
     */
    private record CoveredAction(ActionDescriptor action, ActionDescriptor.Parameter stringParam) {

    }
}
