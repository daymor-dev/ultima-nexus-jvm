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

import java.util.Arrays;
import java.util.List;
import java.util.Objects;

import dev.daymor.ultimanexus.jvm.adapter.serializer.BaseSerializer;
import dev.daymor.ultimanexus.jvm.application.contract.event.EventMessage;
import dev.daymor.ultimanexus.jvm.application.contract.event.InboundEventMessageMapper;

/**
 * Default {@link InboundEventMessageMapper} that rebuilds a model from
 * an {@link EventMessage} payload using the application's chosen
 * serializer.
 *
 * <p>
 * The payload is deserialized through the injected
 * {@link BaseSerializer} — the same serializer the publishing side
 * uses — so an application configured for DSL-JSON consumes DSL-JSON
 * payloads and one configured for Jackson consumes Jackson payloads,
 * with no serializer-specific type leaking into the broker binding. It
 * is the exact inverse of the flattening a publisher performs, so a
 * message a publisher emits drives a consumer unchanged.
 * </p>
 *
 * {@snippet :
 *
 * InboundEventMessageMapper mapper = new DefaultInboundEventMessageMapper(serializer);
 *
 * OrderModel model = mapper.toModel(message, OrderModel.class);
 * }
 *
 * @author Malcolm Rozé
 * @see    InboundEventMessageMapper
 * @see    BaseSerializer
 * @since  0.9.0
 */
public final class DefaultInboundEventMessageMapper implements InboundEventMessageMapper {

    /** The name of the message argument rejected when {@code null}. */
    private static final String ARG_MESSAGE = "message";

    /** The name of the model-class argument rejected when {@code null}. */
    private static final String ARG_MODEL_CLASS = "modelClass";

    /** Serializer rebuilding the model from the wire payload. */
    private final BaseSerializer<String> serializer;

    /**
     * Creates a mapper deserializing through the given serializer.
     *
     * @param serializer the application's chosen serializer, never
     *                   {@code null}.
     */
    public DefaultInboundEventMessageMapper(final BaseSerializer<String> serializer) {

        this.serializer = Objects.requireNonNull(serializer, "serializer");
    }

    @Override
    public <M> M toModel(final EventMessage message, final Class<M> modelClass) {

        Objects.requireNonNull(message, ARG_MESSAGE);
        Objects.requireNonNull(modelClass, ARG_MODEL_CLASS);

        final M model = serializer.deserialize(message.payload(), modelClass);

        if (model == null) {

            throw new IllegalArgumentException(
                "Inbound message payload deserialized to null for " + modelClass.getSimpleName());
        }
        return model;
    }

    @Override
    public <M> List<M> toModels(final EventMessage message, final Class<M> modelClass) {

        Objects.requireNonNull(message, ARG_MESSAGE);
        Objects.requireNonNull(modelClass, ARG_MODEL_CLASS);

        @SuppressWarnings("unchecked")
        final Class<M[]> arrayClass = (Class<M[]>) modelClass.arrayType();
        final M[] items = serializer.deserialize(message.payload(), arrayClass);

        if (items == null) {

            throw new IllegalArgumentException(
                "Inbound bulk message payload deserialized to null for " + modelClass.getSimpleName() + "[]");
        }
        return Arrays.asList(items);
    }
}
