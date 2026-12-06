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

package dev.daymor.ultimanexus.jvm.infrastructure.event.consumer.messaging;

import java.util.Objects;
import java.util.function.Function;

import org.springframework.messaging.Message;
import org.springframework.messaging.support.MessageBuilder;

import dev.daymor.ultimanexus.jvm.adapter.serializer.BaseSerializer;
import dev.daymor.ultimanexus.jvm.application.contract.event.InboundTenantBinder;
import dev.daymor.ultimanexus.jvm.application.contract.event.LookupReply;
import dev.daymor.ultimanexus.jvm.application.contract.event.LookupRequest;
import dev.daymor.ultimanexus.jvm.application.exception.NotFoundException;
import dev.daymor.ultimanexus.jvm.application.port.input.readable.InputPortFindByBusinessKey;

/**
 * Answers a {@link LookupRequest} with the row holding the business key: the request/reply read of the message-driven
 * input adapter.
 *
 * <p>
 * The key properties arrive as a JSON object in the shape of a save payload and are read off the model the
 * application's
 * serializer rebuilds from it, so every key property keeps its own type. The row is read through the same
 * {@link InputPortFindByBusinessKey} the REST controller, the GraphQL resolver, the gRPC service and the command line
 * call, inside the binder the generated consumer supplies, which re-establishes the request's tenant and acts as the
 * configured messaging principal. A row of another owner, another tenant or a soft-deleted one is therefore answered as
 * an absent key is: {@link LookupReply.Outcome#NOT_FOUND}, never a failure that would confirm the row exists.
 * </p>
 *
 * <p>
 * The reply is published on the function's output binding, whose destination the deployment configures: nothing in a
 * request chooses where the answer goes, since a message naming its own reply destination could redirect rows to any
 * destination. The request's {@code correlationId} header is copied onto the reply so a requester can match it. A
 * request that names no key property is refused with an exception, which the binder retries and dead-letters like any
 * other refused command.
 * </p>
 *
 * {@snippet :
 *
 * MessageLookupDispatcher<String, CourierModel> dispatcher = new MessageLookupDispatcher<>(serializer,
 *     CourierModel.class, CourierModel::getReference, "CourierEntity", service, tenantBinder);
 *
 * Function<Message<LookupRequest>, Message<LookupReply>> function = dispatcher.function();
 * }
 *
 * @param  <K> the business-key value type: the property itself for a one-property key, the ordered map for a compound
 *             one.
 * @param  <M> the model type.
 * @author     Malcolm Rozé
 * @see        LookupRequest
 * @see        LookupReply
 * @since      0.9.0
 */
public final class MessageLookupDispatcher<K, M> {

    /** The header a requester matches its reply by. */
    public static final String CORRELATION_ID = "correlationId";

    /** Suppresses the spurious try-with-resources warning on the no-op tenant scope. */
    private static final String SUPPRESS_TRY = "try";

    /** Serializes the model the request names its key in, and the row the reply carries. */
    private final BaseSerializer<String> serializer;

    /** The model type each request payload is deserialized into. */
    private final Class<M> modelClass;

    /** Reads the key off the model the request payload names it in. */
    private final Function<M, K> keyOf;

    /** The entity name the reply carries. */
    private final String entityType;

    /** The lookup use case. */
    private final InputPortFindByBusinessKey<K, M> port;

    /** Re-establishes the request's tenant and the acting principal for the lookup's duration. */
    private final InboundTenantBinder tenantBinder;

    /**
     * Creates a dispatcher over an entity's find-by-business-key use case.
     *
     * @param serializer   the application's serializer, never {@code null}.
     * @param modelClass   the model type the payload is read into, never {@code null}.
     * @param keyOf        reads the key off that model, never {@code null}; it answers {@code null} for a key the
     *                     payload leaves out.
     * @param entityType   the entity name the reply carries, never {@code null}.
     * @param port         the lookup use case, never {@code null}.
     * @param tenantBinder the binder re-establishing tenant and principal, never {@code null}.
     */
    public MessageLookupDispatcher(
        final BaseSerializer<String> serializer, final Class<M> modelClass, final Function<M, K> keyOf,
        final String entityType, final InputPortFindByBusinessKey<K, M> port, final InboundTenantBinder tenantBinder) {

        this.serializer = Objects.requireNonNull(serializer, "serializer");
        this.modelClass = Objects.requireNonNull(modelClass, "modelClass");
        this.keyOf = Objects.requireNonNull(keyOf, "keyOf");
        this.entityType = Objects.requireNonNull(entityType, "entityType");
        this.port = Objects.requireNonNull(port, "port");
        this.tenantBinder = Objects.requireNonNull(tenantBinder, "tenantBinder");
    }

    /**
     * Answers one lookup request.
     *
     * @param  request the request, never {@code null}.
     * @return         the reply: the row, or the statement that no visible row holds the key.
     */
    @SuppressWarnings(SUPPRESS_TRY)
    public LookupReply onLookup(final LookupRequest request) {

        Objects.requireNonNull(request, "request");
        final K key = keyOf.apply(serializer.deserialize(request.payload(), modelClass));

        if (key == null) {

            throw new IllegalArgumentException("A lookup names the business key of " + entityType);
        }

        try (InboundTenantBinder.Scope ignored = tenantBinder.bind(request.tenant())) {

            return LookupReply.found(entityType, serializer.serialize(port.findByBusinessKey(key)));
        } catch (final NotFoundException absent) {

            return LookupReply.notFound(entityType);
        }
    }

    /**
     * Returns the function a Spring Cloud Stream binding drives: it answers each request message with a reply message
     * carrying the request's correlation id.
     *
     * @return the request/reply function.
     */
    public Function<Message<LookupRequest>, Message<LookupReply>> function() {

        return message -> {

            final MessageBuilder<LookupReply> reply = MessageBuilder.withPayload(onLookup(message.getPayload()));
            final Object correlation = message.getHeaders().get(CORRELATION_ID);

            if (correlation != null) {

                reply.setHeader(CORRELATION_ID, correlation);
            }
            return reply.build();
        };
    }
}
