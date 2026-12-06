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

package dev.daymor.ultimanexus.jvm.processor.java.spring.action;

import java.util.Map;
import java.util.StringJoiner;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.action.ActionDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.action.ActionShape;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.NamingConventions;
import dev.daymor.ultimanexus.jvm.processor.java.spring.DomainTypes;
import dev.daymor.ultimanexus.jvm.processor.java.spring.ReactiveLinkClassNames;
import dev.daymor.ultimanexus.jvm.processor.java.spring.ReactorClassNames;
import dev.daymor.ultimanexus.jvm.processor.java.spring.statemachine.ActionStateGuard;
import dev.daymor.ultimanexus.jvm.processor.java.spring.statemachine.StateMachineClassNames;

/**
 * Builds the publisher pipeline an action's reactive use case returns from its {@code invoke}.
 *
 * <p>
 * The pipeline is the whole behaviour of the use case: load, mutate and write for an instance action, build and
 * save for a static factory, compute for a static query, and the bounded find-and-write series for a bulk action.
 * A write runs inside the use case's write transaction; on an {@code @OwnedBy} entity an instance action loads and
 * writes inside the caller's ownership scope.
 * </p>
 *
 * {@snippet :
 *
 * CodeBlock pipeline = new ReactiveActionPipeline(metadata, action, naming).build();
 * }
 *
 * @author Malcolm Rozé
 * @see    ReactivePlainActionUseCaseGenerator
 * @since  0.9.0
 */
final class ReactiveActionPipeline {

    /** The name of the command parameter. */
    private static final String COMMAND_PARAM = "command";

    /** The write-transaction field. */
    private static final String TRANSACTION_FIELD = "writeTransaction";

    /** The ownership scope resolver field. */
    private static final String SCOPE_RESOLVER_FIELD = "ownershipScopeResolver";

    /** The ownership policy field. */
    private static final String POLICY_FIELD = "ownershipPolicy";

    /** The local holding the scope an owned instance action runs in. */
    private static final String ACTION_SCOPE = "actionScope";

    /** Template of the user's method call on the source view. */
    private static final String CALL_SOURCE = "final $T result = source.$L($L);\n";

    /** The entity metadata. */
    private final EntityMetadata metadata;

    /** The action. */
    private final ActionDescriptor action;

    /** The user's source type. */
    private final ClassName sourceType;

    /** The domain type. */
    private final ClassName domainType;

    /** The write output port field name. */
    private final String portField;

    /** The action mapper field name. */
    private final String mapperField;

    /** The state-machine guard of an entity that has one. */
    private final ActionStateGuard stateGuard;

    /**
     * Creates the pipeline builder of one action.
     *
     * @param metadata the entity metadata.
     * @param action   the action.
     * @param naming   the shared action naming helper.
     */
    ReactiveActionPipeline(final EntityMetadata metadata, final ActionDescriptor action, final ActionNaming naming) {

        this.metadata = metadata;
        this.action = action;
        this.sourceType = metadata.sourceTypeName();
        this.domainType = DomainTypes.domainOf(metadata);
        this.portField = NamingConventions.decapitalize(DomainTypes.writeOutputPortSimpleName(metadata));
        this.mapperField = NamingConventions.decapitalize(naming.actionMapperType().simpleName());
        this.stateGuard = new ActionStateGuard(metadata, action.methodName(), null);
    }

    /**
     * Returns the arguments the user's method is called with, read from the command.
     *
     * @param  action the action.
     * @return        the comma-separated argument list.
     */
    static String callArguments(final ActionDescriptor action) {

        final StringJoiner joiner = new StringJoiner(", ");

        for (final ActionDescriptor.Parameter parameter: action.parameters()) {

            joiner.add(COMMAND_PARAM + "." + parameter.name() + "()");
        }
        return joiner.toString();
    }

    private String callArguments() {

        return callArguments(action);
    }

    private boolean ownedInstance() {

        return metadata.owned() && action.operatesOnTarget();
    }

    CodeBlock build() {

        return switch (action.shape()) {

            case SELF_MUTATION -> CodeBlock.of("$T.toFlow($N.run($L))", ReactorClassNames.REACTOR_FLOW,
                TRANSACTION_FIELD, instancePipeline());
            case VOID, QUERY -> CodeBlock.of("$T.toFlow($L)", ReactorClassNames.REACTOR_FLOW, instancePipeline());
            case STATIC_FACTORY -> factoryPipeline();
            case STATIC_QUERY
                -> CodeBlock.of("$T.toFlow($T.fromCallable(() -> $T.$L($L)))", ReactorClassNames.REACTOR_FLOW,
                    ReactorClassNames.MONO, sourceType, action.methodName(), callArguments());
            case BULK_MUTATION -> bulkPipeline();
        };
    }

    private CodeBlock instancePipeline() {

        if (!ownedInstance()) {

            return loadAndRun(CodeBlock.of("$T.toFlux(getReactiveOutputPortFindById().findById($N.$L())).next()",
                ReactorClassNames.REACTOR_FLOW, COMMAND_PARAM, ActionCommandRecordGenerator.ID_COMPONENT), null);
        }
        final String scopeMethod;

        if (action.shape() == ActionShape.SELF_MUTATION) {

            scopeMethod = ".writable()";
        } else {

            scopeMethod = "";
        }
        final CodeBlock load
            = CodeBlock.of("$T.toFlux($N.findById($N, $N.$L())).next()", ReactorClassNames.REACTOR_FLOW, portField,
                ACTION_SCOPE, COMMAND_PARAM, ActionCommandRecordGenerator.ID_COMPONENT);

        return CodeBlock.builder()
            .add("$N.scopeFor($N).flatMap(scope -> {\n", SCOPE_RESOLVER_FIELD, POLICY_FIELD)
            .indent()
            .add("final $T $N = scope$L;\n", ReactiveLinkClassNames.OWNERSHIP_SCOPE, ACTION_SCOPE, scopeMethod)
            .add("return $L;\n", loadAndRun(load, ACTION_SCOPE))
            .unindent()
            .add("})")
            .build();
    }

    private CodeBlock loadAndRun(final CodeBlock load, final @Nullable String scopeName) {

        return CodeBlock.builder()
            .add(load)
            .add("\n.switchIfEmpty($T.error(new $T($T.class, $N.$L())))\n", ReactorClassNames.MONO,
                StateMachineClassNames.NOT_FOUND_EXCEPTION, domainType, COMMAND_PARAM,
                ActionCommandRecordGenerator.ID_COMPONENT)
            .add(".flatMap(entity -> {\n")
            .indent()
            .add("final $T source = $N.toSource(entity);\n", sourceType, mapperField)
            .add(instanceBody(scopeName))
            .unindent()
            .add("})")
            .build();
    }

    private CodeBlock instanceBody(final @Nullable String scopeName) {

        return switch (action.shape()) {

            case SELF_MUTATION -> selfMutationBody(scopeName);
            case VOID -> CodeBlock.builder()
                .add("source.$L($L);\n", action.methodName(), callArguments())
                .add("return $T.<$T>empty();\n", ReactorClassNames.MONO, Void.class)
                .build();
            case QUERY -> CodeBlock.of("return $T.justOrEmpty(source.$L($L));\n", ReactorClassNames.MONO,
                action.methodName(), callArguments());
            default -> throw new IllegalStateException("Not an instance action: " + action.shape());
        };
    }

    private CodeBlock selfMutationBody(final @Nullable String scopeName) {

        final CodeBlock scopeArgument;

        if (scopeName == null) {

            scopeArgument = CodeBlock.of("");
        } else {

            scopeArgument = CodeBlock.of("$N, ", scopeName);
        }
        return CodeBlock.builder()
            .add(CALL_SOURCE, sourceType, action.methodName(), callArguments())
            .add("final $T mapped = $N.toModel(result);\n", domainType, mapperField)
            .add(stateGuard.refusalFragment())
            .add("return $T.toFlux($N.updateById($Lentity.getId(), $L)).next()\n", ReactorClassNames.REACTOR_FLOW,
                portField, scopeArgument, ActionMergeExpression.of(metadata, stateGuard))
            .add("    .switchIfEmpty($T.error(new $T($T.class, entity.getId())));\n", ReactorClassNames.MONO,
                StateMachineClassNames.NOT_FOUND_EXCEPTION, domainType)
            .build();
    }

    private CodeBlock factoryPipeline() {

        return CodeBlock.builder()
            .add("$T.toFlow($N.run($T.defer(() -> {\n", ReactorClassNames.REACTOR_FLOW, TRANSACTION_FIELD,
                ReactorClassNames.MONO)
            .indent()
            .add("final $T source = $T.$L($L);\n", sourceType, sourceType, action.methodName(), callArguments())
            .add("final $T entity = $N.toModel(source);\n", domainType, mapperField)
            .add("return $T.toFlux(getReactiveOutputPortSave().save(entity)).next();\n", ReactorClassNames.REACTOR_FLOW)
            .unindent()
            .add("})))")
            .build();
    }

    private CodeBlock bulkPipeline() {

        return CodeBlock.builder()
            .add("$T.<$T, $T, $T>run(\n", ReactiveActionClassNames.FILTERED_WRITES, metadata.boxedIdType(), domainType,
                domainType)
            .indent()
            .add("query -> getReactiveOutputPortFindAllFiltered().findAll(filterOf($N), query),\n", COMMAND_PARAM)
            .add("row -> $N.updateById(row.getId(), applyTo(row, $N)),\n", portField, COMMAND_PARAM)
            .add("$T.of(maxAffectedRows(), maxAffectedRows(), $T.of(), $T.OFF),\n",
                ReactiveActionClassNames.BULK_LIMITS, Map.class, ReactiveActionClassNames.BULK_SAFETY)
            .add("$N)", TRANSACTION_FIELD)
            .unindent()
            .build();
    }
}
