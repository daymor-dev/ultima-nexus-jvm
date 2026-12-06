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

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.TypeName;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.client.ClientOperationDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.client.ClientOperationKind;
import dev.daymor.ultimanexus.jvm.processor.common.client.ClientParameter;
import dev.daymor.ultimanexus.jvm.processor.common.client.ClientPathBase;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.NamingConventions;
import dev.daymor.ultimanexus.jvm.processor.common.statemachine.StateMachineDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.statemachine.TransitionDescriptor;
import dev.daymor.ultimanexus.jvm.processor.java.spring.DomainTypes;

/**
 * Plans the typed-client methods for a {@code @StateMachine} entity's lifecycle
 * endpoints, mirroring the transitions controller exactly.
 *
 * <p>
 * Emits {@code availableTransitions(id)} for {@code GET /{id}/transitions} —
 * decoding the server's set of legal event names into a {@code List<String>} —
 * and one fire method per type-level (pure state-change) event for
 * {@code POST /{id}/<kebab-event>}, decoding the entity's response type. A
 * transition whose effect is carried by a business method is exposed by
 * {@link ClientActionPlanner} as an ordinary action, so it is skipped here to
 * avoid a duplicate method.
 * </p>
 *
 * {@snippet :
 *
 * List<ClientOperationDescriptor> ops = new ArrayList<>();
 * ClientStateMachinePlanner.plan(ops, metadata);
 * }
 *
 * @author Malcolm Rozé
 * @see    ClientOperationPlanner
 * @since  0.9.0
 */
final class ClientStateMachinePlanner {

    /** The id path-parameter name. */
    private static final String ID = "id";

    /** HTTP GET. */
    private static final String GET = "GET";

    /** HTTP POST. */
    private static final String POST = "POST";

    /** The available-transitions sub-resource path. */
    private static final String TRANSITIONS_PATH = "/{id}/transitions";

    /** The path prefix for a fire-transition endpoint. */
    private static final String FIRE_PREFIX = "/{id}/";

    /** The available-transitions client method name. */
    private static final String AVAILABLE_TRANSITIONS = "availableTransitions";

    /** The kebab-case word separator to camel-case a method name over. */
    private static final char KEBAB_SEPARATOR = '-';

    private ClientStateMachinePlanner() {

        // Not instantiable
    }

    /**
     * Appends the state-machine client operations to {@code operations}.
     *
     * @param operations the accumulating operation list.
     * @param metadata   the entity metadata.
     */
    static void plan(final List<ClientOperationDescriptor> operations, final EntityMetadata metadata) {

        final StateMachineDescriptor machine = metadata.stateMachine();

        if (!machine.isPresent()) {

            return;
        }
        operations.add(availableTransitionsOperation(metadata));
        appendFireOperations(operations, metadata, machine);
    }

    private static ClientOperationDescriptor availableTransitionsOperation(final EntityMetadata metadata) {

        return new ClientOperationDescriptor(AVAILABLE_TRANSITIONS, GET, TRANSITIONS_PATH,
            List.of(new ClientParameter(ID, metadata.boxedIdType(), ID)), List.of(), null, ClientClassNames.LIST,
            ClassName.get(String.class), ClientOperationKind.EXCHANGE, ClientPathBase.ENTITY);
    }

    private static void appendFireOperations(
        final List<ClientOperationDescriptor> operations, final EntityMetadata metadata,
        final StateMachineDescriptor machine) {

        final ClassName response = DomainTypes.responseOf(metadata);
        final TypeName idType = metadata.boxedIdType();
        final Set<String> fired = new LinkedHashSet<>();

        for (final TransitionDescriptor transition: machine.publicTransitions()) {

            if (!transition.hasMethod() && fired.add(transition.event())) {

                operations.add(fireOperation(transition.event(), idType, response));
            }
        }
    }

    private static
        ClientOperationDescriptor fireOperation(final String event, final TypeName idType, final ClassName response) {

        final String kebab = NamingConventions.toKebabCase(event);

        return new ClientOperationDescriptor(methodNameOf(kebab), POST, FIRE_PREFIX + kebab,
            List.of(new ClientParameter(ID, idType, ID)), List.of(), null, response, null, ClientOperationKind.EXCHANGE,
            ClientPathBase.ENTITY);
    }

    private static String methodNameOf(final String kebabEvent) {

        final StringBuilder name = new StringBuilder(kebabEvent.length());
        boolean capitalizeNext = false;

        for (int index = 0; index < kebabEvent.length(); index++) {

            final char character = kebabEvent.charAt(index);

            if (character == KEBAB_SEPARATOR) {

                capitalizeNext = true;
            } else if (capitalizeNext) {

                name.append(Character.toUpperCase(character));
                capitalizeNext = false;
            } else {

                name.append(character);
            }
        }
        return name.toString();
    }
}
