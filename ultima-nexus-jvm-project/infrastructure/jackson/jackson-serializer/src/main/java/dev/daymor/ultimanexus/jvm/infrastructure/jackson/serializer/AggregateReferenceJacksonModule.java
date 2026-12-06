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

package dev.daymor.ultimanexus.jvm.infrastructure.jackson.serializer;

import org.jspecify.annotations.Nullable;
import org.springframework.data.jdbc.core.mapping.AggregateReference;
import tools.jackson.core.JsonGenerator;
import tools.jackson.core.JsonParser;
import tools.jackson.databind.BeanProperty;
import tools.jackson.databind.DeserializationContext;
import tools.jackson.databind.JavaType;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.SerializationContext;
import tools.jackson.databind.ValueDeserializer;
import tools.jackson.databind.ValueSerializer;
import tools.jackson.databind.module.SimpleModule;

/**
 * Jackson module that reads and writes a Spring Data JDBC
 * {@link AggregateReference} as an id reference, {@code {"id": ...}}.
 *
 * <p>
 * Spring Data JDBC holds a to-one association as an {@link AggregateReference}
 * rather than as the related type, and Jackson cannot construct that interface.
 * The module gives it the shape the JPA, jOOQ and R2DBC stores use for a
 * reference in a request or response body: an object carrying the related row's
 * identifier. The identifier is bound to the reference's declared id type.
 * </p>
 *
 * {@snippet :
 *
 * JsonMapper mapper = JsonMapper.builder().addModule(new AggregateReferenceJacksonModule()).build();
 *
 * String json = mapper.writeValueAsString(AggregateReference.to(UUID.randomUUID()));
 * // {"id":"..."}
 * }
 *
 * @author Malcolm Rozé
 * @see    AggregateReference
 * @since  0.9.0
 */
public final class AggregateReferenceJacksonModule extends SimpleModule {

    private static final long serialVersionUID = 1L;

    /** The property carrying the related row's identifier. */
    private static final String ID = "id";

    /** Creates the module. */
    public AggregateReferenceJacksonModule() {

        super("UltimaNexusAggregateReference");
        addSerializer(AggregateReference.class, new ReferenceSerializer());
        addDeserializer(AggregateReference.class, new ReferenceDeserializer(null));
    }

    /** Writes the reference as an object with the identifier. */
    private static final class ReferenceSerializer extends ValueSerializer<Object> {

        @Override
        public void serialize(final Object value, final JsonGenerator generator, final SerializationContext context) {

            generator.writeStartObject();
            generator.writePOJOProperty(ID, ((AggregateReference<?, ?>) value).getId());
            generator.writeEndObject();
        }
    }

    /** Reads the reference from an object with the identifier, bound to the declared id type. */
    private static final class ReferenceDeserializer extends ValueDeserializer<AggregateReference<?, ?>> {

        /** The declared id type, absent until the deserializer is bound to a property. */
        private final transient @Nullable JavaType idType;

        ReferenceDeserializer(final @Nullable JavaType idType) {

            super();
            this.idType = idType;
        }

        @Override
        public
            ValueDeserializer<?> createContextual(final DeserializationContext context, final BeanProperty property) {

            JavaType declared = context.getContextualType();

            if (property != null) {

                declared = property.getType();
            }

            if (declared == null) {

                return this;
            }
            return new ReferenceDeserializer(declared.containedTypeOrUnknown(1));
        }

        @Override
        public AggregateReference<?, ?> deserialize(final JsonParser parser, final DeserializationContext context) {

            final JsonNode node = context.readTree(parser);
            final JsonNode id = node.get(ID);

            if (id == null || id.isNull()) {

                return context.reportInputMismatch(AggregateReference.class, "A reference needs an \"id\" property");
            }
            return AggregateReference.to(context.readTreeAsValue(id, idOrObject(context)));
        }

        private JavaType idOrObject(final DeserializationContext context) {

            if (idType == null) {

                return context.getTypeFactory().constructType(Object.class);
            }
            return idType;
        }
    }
}
