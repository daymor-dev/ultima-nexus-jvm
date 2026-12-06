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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.webhook;

import java.util.Objects;

import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * Renders a changed entity into the body a subscriber receives.
 *
 * <p>
 * The rendered body is what the signature covers, so it must be produced
 * exactly once and transmitted unchanged — re-serializing it downstream would
 * yield a signature the consumer cannot reproduce.
 * </p>
 *
 * {@snippet :
 *
 * String body = payloads.render(order);
 *
 * String id = payloads.identifierOf(order);
 * }
 *
 * @author Malcolm Rozé
 * @see    WebhookEventBridge
 * @since  0.9.0
 */
public class WebhookPayloadWriter {

    /** The body sent when an entity cannot be rendered. */
    private static final String EMPTY_BODY = "{}";

    /** The identifier reported when an entity carries none. */
    private static final String NO_ID = "";

    /** The mapper the entity is serialized through. */
    private final ObjectMapper objectMapper;

    /**
     * Creates a writer over the application's mapper.
     *
     * @param objectMapper the mapper the entity is serialized through.
     */
    public WebhookPayloadWriter(final ObjectMapper objectMapper) {

        this.objectMapper = Objects.requireNonNull(objectMapper, "objectMapper");
    }

    /**
     * Renders the entity as the delivered JSON body.
     *
     * @param  entity the changed entity.
     * @return        the body a subscriber receives.
     */
    public String render(final Object entity) {

        try {

            return objectMapper.writeValueAsString(entity);
        } catch (final JacksonException exception) {

            // An entity that cannot be serialized must not stop the event being delivered: the consumer still needs
            // to know the change happened, and an empty body is honest about what could be rendered.
            return EMPTY_BODY;
        }
    }

    /**
     * Returns the identifier of the changed entity.
     *
     * @param  entity the changed entity.
     * @return        the identifier, or an empty string when it carries none.
     */
    public String identifierOf(final Object entity) {

        if (entity instanceof final Identifiable<?> identifiable) {

            final Object id = identifiable.getId();

            if (id != null) {

                return id.toString();
            }
        }
        return NO_ID;
    }
}
