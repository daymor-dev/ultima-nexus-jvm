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

package dev.daymor.ultimanexus.jvm.application.contract.event;

import java.util.List;

/**
 * The inbound counterpart of {@link EventMessageMapper}: rebuilds a
 * model instance from the serialized {@link EventMessage} payload that
 * drives a message-driven write.
 *
 * <p>
 * Where {@link EventMessageMapper} flattens a live event into a wire
 * message for an external backend, this seam does the reverse — it
 * deserializes the message {@code payload} back into the entity's model
 * type so a message-driven input adapter can call the matching use
 * case. The deserialization runs through the application's chosen
 * serializer, so the same envelope a publisher emits can drive a
 * consumer without either side naming the serializer.
 * </p>
 *
 * {@snippet :
 * InboundEventMessageMapper mapper = ...;
 * OrderModel model = mapper.toModel(message, OrderModel.class);
 * inputPortSave.save(model);
 *
 * List<OrderModel> models = mapper.toModels(bulkMessage, OrderModel.class);
 * inputPortSaveAll.saveAll(BulkRequest.of(models), limits);
 * }
 *
 * @author Malcolm Rozé
 * @see    EventMessage
 * @see    EventMessageMapper
 * @since  0.9.0
 */
public interface InboundEventMessageMapper {

    /**
     * Rebuilds a model instance from a message's serialized payload.
     *
     * @param  message    the inbound message whose payload carries the
     *                    serialized model, never {@code null}.
     * @param  modelClass the model type to deserialize into, never
     *                    {@code null}.
     * @param  <M>        the model type.
     * @return            the rebuilt model, never {@code null}.
     */
    <M> M toModel(EventMessage message, Class<M> modelClass);

    /**
     * Rebuilds a list of model instances from a message's serialized
     * payload, for a body-driven bulk command whose payload is a JSON
     * array of items.
     *
     * @param  message    the inbound bulk message whose payload carries
     *                    the serialized item list, never {@code null}.
     * @param  modelClass the element type to deserialize into, never
     *                    {@code null}.
     * @param  <M>        the element type.
     * @return            the rebuilt items in payload order, never
     *                    {@code null}, possibly empty.
     */
    <M> List<M> toModels(EventMessage message, Class<M> modelClass);
}
