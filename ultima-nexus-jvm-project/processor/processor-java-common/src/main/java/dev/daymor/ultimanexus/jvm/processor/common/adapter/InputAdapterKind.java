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

package dev.daymor.ultimanexus.jvm.processor.common.adapter;

/**
 * A driving (input) adapter that carries a use case into the
 * application core.
 *
 * <p>
 * An entity's use cases are transport-neutral: they are reached
 * through input ports, and any number of input adapters can drive
 * those ports as peers. This enum names the input transports the
 * generator can emit. The set of input adapters chosen for an entity
 * is carried by {@link AdapterPlan}; when none is named explicitly,
 * {@link #REST} is the applied default.
 * </p>
 *
 * {@snippet :
 *
 * if (adapterPlan.inputs().contains(InputAdapterKind.REST)) {
 *
 *     // emit the REST controller + its input adapter
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    AdapterPlan
 * @see    OutputAdapterKind
 * @since  0.9.0
 */
public enum InputAdapterKind {

    /**
     * A REST controller driving the use cases over HTTP. The applied
     * default when an entity names no input adapter.
     */
    REST,

    /**
     * A message-driven listener driving the use cases from an incoming
     * broker message, selected by {@code @ExposeMessaging}. The generator
     * emits a consumer over the write input ports for each carried
     * operation.
     */
    MESSAGING,

    /**
     * A reactive REST controller driving the use cases over HTTP
     * non-blockingly with Spring WebFlux, selected by
     * {@code @ExposeReactiveRest}. The generated controller returns {@code
     * Mono} / {@code Flux} responses so the request never occupies a
     * blocking thread, the peer of {@link #REST} for the reactive stack.
     */
    REACTIVE_REST,

    /**
     * A reactive message-driven listener driving the use cases from an
     * incoming broker message over a reactive stream binding, selected by
     * {@code @ExposeReactiveMessaging}. The generated consumer processes a
     * reactive stream of messages non-blockingly, the peer of {@link
     * #MESSAGING} for the reactive stack.
     */
    REACTIVE_MESSAGING,

    /**
     * A command-line listener driving the write use cases from arguments
     * passed on the command line, selected by {@code @ExposeCli}. The
     * generator emits a picocli command group with one subcommand per
     * carried write operation, each rebuilding the model and calling the
     * matching write input port — the peer of {@link #REST} and
     * {@link #MESSAGING} for the command-line stack.
     */
    CLI,

    /**
     * A live change-feed endpoint streaming the entity's committed
     * changes to subscribed clients, selected by {@code @ExposeStream}.
     * The generated controller subscribes to the neutral change-feed
     * port and streams each change as a Server-Sent Event, driven from
     * the entity's existing domain-event stream rather than from an
     * inbound request.
     */
    STREAM,

    /**
     * A GraphQL surface driving the use cases from queries and
     * mutations, selected by {@code @ExposeGraphQl}. The generator emits
     * a schema fragment describing the entity plus an annotated
     * controller whose resolvers call the same input ports as the REST
     * controller — the peer of {@link #REST} for the GraphQL stack.
     */
    GRAPHQL,

    /**
     * A gRPC surface driving the use cases from remote procedure calls,
     * selected by {@code @ExposeGrpc}. The generator emits a
     * {@code .proto} describing the entity's messages and service plus a
     * service implementation whose procedures call the same input ports
     * as the REST controller — the peer of {@link #REST} for the gRPC
     * stack.
     */
    GRPC
}
