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

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeSpec;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.action.ActionDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.action.ActionShape;
import dev.daymor.ultimanexus.jvm.processor.common.statemachine.TransitionDescriptor;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.ControllerSurfaceFlags;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.SpringTestClassNames;

/**
 * Emits the {@code FTActionTest} template-method override on a generated
 * {@code {Entity}FT} for an entity declaring business actions.
 *
 * <p>
 * The generated {@code actionInvocations()} returns one
 * {@code ActionInvocation} per action whose request body the generator
 * can synthesise — the {@link ActionInvocation} carries the HTTP method,
 * whether the endpoint targets a persisted id, the path segment, the
 * JSON request body (or {@code null} for a no-argument action), the
 * shape-specific expected status, and the async flag. The mixin's
 * default test walks them and asserts each shape's HTTP contract. An
 * action whose parameter type the generator cannot sample (an enum,
 * temporal, or nested object) is skipped — it relies on a hand-written
 * test alongside its hand-written customization.
 * </p>
 *
 * <p>
 * A method-level state-machine transition action is also skipped here: a
 * transition's HTTP outcome depends on the entity's runtime state (a
 * transition not legal from the freshly-persisted initial state returns
 * {@code 409 Conflict}), so a fixed success assertion is unsound. Those
 * transitions are exercised by the state-machine suite, which sequences
 * the states.
 * </p>
 *
 * <p>
 * On a {@code @StateMachine} entity readable by id, the synchronous
 * self-mutations on a persisted target move to the separate
 * {@code FTActionStateGuardTest} suite instead, emitted by
 * {@link ActionStateGuardAccessMethods}.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class ActionAccessMethods {

    /** Self-mutation success status. */
    private static final int STATUS_OK = 200;

    /** Void-action success status. */
    private static final int STATUS_NO_CONTENT = 204;

    /** Static-factory success status. */
    private static final int STATUS_CREATED = 201;

    private ActionAccessMethods() {

        // Not instantiable
    }

    /**
     * Returns whether the action suite should be mixed in: the entity
     * declares at least one action whose request body the generator can
     * synthesise.
     *
     * @param  metadata the entity metadata
     * @param  flags    the resolved surface flags
     * @return          {@code true} when the suite applies
     */
    static boolean applies(final EntityMetadata metadata, final ControllerSurfaceFlags flags) {

        return flags.writes().hasAction() && !sampleableActions(metadata).isEmpty();
    }

    /**
     * Returns whether the action suite needs a freshly-persisted target
     * entity — true when at least one sampleable action operates on a
     * loaded id. Drives whether the FT emits
     * {@code createAndPersistEntityReturningIdPath()} for an action-only
     * entity that exposes no CRUD by-id surface.
     *
     * @param  metadata the entity metadata
     * @param  flags    the resolved surface flags
     * @return          {@code true} when a persisted target is required
     */
    static boolean needsTargetPersistence(final EntityMetadata metadata, final ControllerSurfaceFlags flags) {

        if (!applies(metadata, flags)) {

            return false;
        }

        for (final ActionDescriptor action: sampleableActions(metadata)) {

            if (action.operatesOnTarget()) {

                return true;
            }
        }
        return false;
    }

    /**
     * Returns the action suites the FT class mixes in: {@code FTActionTest}
     * for the actions with a fixed HTTP contract, and — through
     * {@link ActionStateGuardAccessMethods} — {@code FTActionStateGuardTest}
     * for the self-mutations whose state a state machine guards.
     *
     * @param  metadata the entity metadata
     * @param  flags    the resolved surface flags
     * @return          the mixins, possibly empty
     */
    static List<ClassName> mixins(final EntityMetadata metadata, final ControllerSurfaceFlags flags) {

        final List<ClassName> mixins = new ArrayList<>(2);

        if (!applies(metadata, flags)) {

            return mixins;
        }
        final List<ActionDescriptor> sampleable = sampleableActions(metadata);
        final List<ActionDescriptor> guarded
            = ActionStateGuardAccessMethods.guardedActions(metadata, flags, sampleable);

        if (sampleable.size() > guarded.size()) {

            mixins.add(SpringTestClassNames.FT_ACTION_TEST);
        }
        ActionStateGuardAccessMethods.mixinOf(guarded).ifPresent(mixins::add);
        return mixins;
    }

    /**
     * Adds the override hooks of every applying action suite to the builder;
     * otherwise leaves the builder untouched.
     *
     * @param typeBuilder the FT class builder
     * @param metadata    the entity metadata
     * @param flags       the resolved surface flags
     */
    static void addAll(
        final TypeSpec.Builder typeBuilder, final EntityMetadata metadata, final ControllerSurfaceFlags flags) {

        if (!applies(metadata, flags)) {

            return;
        }
        final List<ActionDescriptor> contractActions = new ArrayList<>(sampleableActions(metadata));
        final List<ActionDescriptor> guarded
            = ActionStateGuardAccessMethods.guardedActions(metadata, flags, contractActions);
        contractActions.removeAll(guarded);

        if (!contractActions.isEmpty()) {

            typeBuilder.addMethod(invocationsMethod("actionInvocations", contractActions));
        }
        ActionStateGuardAccessMethods.addAll(typeBuilder, metadata, guarded);
    }

    /**
     * Builds the override returning one {@code ActionInvocation} per action,
     * shared by the contract suite and the state-guard suite.
     *
     * @param  name    the overridden hook's name
     * @param  actions the actions, in declaration order
     * @return         the hook override
     */
    static MethodSpec invocationsMethod(final String name, final List<ActionDescriptor> actions) {

        final ClassName listClass = ClassName.get(List.class);
        final ParameterizedTypeName listType
            = ParameterizedTypeName.get(listClass, SpringTestClassNames.FT_ACTION_INVOCATION);
        final CodeBlock.Builder list = CodeBlock.builder().add("return $T.of(", listClass);
        boolean first = true;

        for (final ActionDescriptor action: actions) {

            if (!first) {

                list.add(", ");
            }
            list.add(invocationExpression(action));
            first = false;
        }
        list.add(")");
        return MethodSpec.methodBuilder(name)
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(listType)
            .addStatement("$L", list.build())
            .build();
    }

    private static CodeBlock invocationExpression(final ActionDescriptor action) {

        final String body = requestBody(action);
        final CodeBlock bodyArg;

        if (body == null) {

            bodyArg = CodeBlock.of("null");
        } else {

            bodyArg = CodeBlock.of("$S", body);
        }
        return CodeBlock.of("new $T($T.$L, $S, $L, $S, $L, $L, $L)", SpringTestClassNames.FT_ACTION_INVOCATION,
            SpringTestClassNames.FT_ACTION_KIND, kind(action.shape()), action.httpMethod(), action.operatesOnTarget(),
            action.pathSegment(), bodyArg, expectedStatus(action), action.async());
    }

    private static String kind(final ActionShape shape) {

        return switch (shape) {

            case SELF_MUTATION -> "SELF_MUTATION";
            case VOID -> "VOID";
            case QUERY -> "QUERY";
            case STATIC_FACTORY -> "STATIC_FACTORY";
            case STATIC_QUERY -> "STATIC_QUERY";
            case BULK_MUTATION -> "BULK_MUTATION";
        };
    }

    private static int expectedStatus(final ActionDescriptor action) {

        return switch (action.shape()) {

            case VOID -> STATUS_NO_CONTENT;
            case STATIC_FACTORY -> STATUS_CREATED;
            default -> STATUS_OK;
        };
    }

    private static @Nullable String requestBody(final ActionDescriptor action) {

        if (action.parameters().isEmpty()) {

            return null;
        }
        final StringBuilder json = new StringBuilder("{");
        boolean first = true;

        for (final ActionDescriptor.Parameter parameter: action.parameters()) {

            final String value = FtSampleValue.jsonValue(parameter.type(), parameter.name());

            if (!first) {

                json.append(',');
            }
            json.append('"').append(parameter.name()).append("\":").append(value);
            first = false;
        }
        return json.append('}').toString();
    }

    private static List<ActionDescriptor> sampleableActions(final EntityMetadata metadata) {

        final List<ActionDescriptor> sampleable = new ArrayList<>();

        for (final ActionDescriptor action: metadata.actions().actions()) {

            if (isSampleable(action) && !isTransitionBacked(metadata, action)) {

                sampleable.add(action);
            }
        }
        return sampleable;
    }

    private static boolean isTransitionBacked(final EntityMetadata metadata, final ActionDescriptor action) {

        for (final TransitionDescriptor transition: metadata.stateMachine().transitions()) {

            if (action.methodName().equals(transition.methodName())) {

                return true;
            }
        }
        return false;
    }

    private static boolean isSampleable(final ActionDescriptor action) {

        if (action.isBulk()) {

            return false;
        }

        for (final ActionDescriptor.Parameter parameter: action.parameters()) {

            if (FtSampleValue.jsonValue(parameter.type(), parameter.name()) == null) {

                return false;
            }
        }
        return true;
    }
}
