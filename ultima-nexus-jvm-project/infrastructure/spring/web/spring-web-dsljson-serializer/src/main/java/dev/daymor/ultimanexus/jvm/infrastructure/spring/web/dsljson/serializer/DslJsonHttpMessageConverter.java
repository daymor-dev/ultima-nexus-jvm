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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.web.dsljson.serializer;

import java.io.IOException;
import java.io.InputStream;

import lombok.Getter;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpInputMessage;
import org.springframework.http.HttpOutputMessage;
import org.springframework.http.MediaType;
import org.springframework.http.converter.AbstractHttpMessageConverter;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.http.converter.HttpMessageNotWritableException;

import dev.daymor.ultimanexus.jvm.adapter.serializer.exception.SerializationException;
import dev.daymor.ultimanexus.jvm.infrastructure.dsljson.serializer.DslJsonSerializer;

/**
 * Spring {@link AbstractHttpMessageConverter} backed by DSL-JSON for
 * reading and writing JSON payloads.
 *
 * <p>
 * This converter delegates serialization and deserialization to a
 * {@link DslJsonSerializer}, supporting both {@code application/json}
 * and {@code application/*+json} media types. Register it in a Spring
 * configuration to replace or supplement the default Jackson converter.
 * </p>
 *
 * {@snippet :
 *
 * DslJson<Object> dslJson = new DslJson<>(Settings.withRuntime());
 *
 * DslJsonSerializer serializer = new DslJsonSerializer(dslJson);
 *
 * DslJsonHttpMessageConverter converter = new DslJsonHttpMessageConverter(serializer);
 *
 * // Register in Spring configuration
 * @Override
 * public void configureMessageConverters(HttpMessageConverters.ServerBuilder builder) {
 *
 *     builder.addCustomConverter(converter).registerDefaults();
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    AbstractHttpMessageConverter
 * @since  0.9.0
 */
@Getter
public class DslJsonHttpMessageConverter extends AbstractHttpMessageConverter<Object> {

    /**
     * The {@link DslJsonSerializer}.
     */
    private final DslJsonSerializer serializer;

    /**
     * Constructor with the given {@link DslJsonSerializer}.
     *
     * @param serializer the {@link DslJsonSerializer}
     */
    public DslJsonHttpMessageConverter(final DslJsonSerializer serializer) {

        super(MediaType.APPLICATION_JSON, new MediaType("application", "*+json"));
        this.serializer = serializer;
    }

    @Override
    protected boolean supports(final Class<?> clazz) {

        // A String holding JSON is a pre-rendered document, not a value to encode: serializing it
        // would emit a quoted, escaped JSON string and the receiver would parse a string where an
        // object was meant. Spring's own StringHttpMessageConverter passes it through verbatim, so
        // this converter declines it — the same choice Jackson's converter makes.
        return !byte[].class.equals(clazz)
            && !String.class.equals(clazz)
            && !CharSequence.class.isAssignableFrom(clazz)
            && !InputStream.class.isAssignableFrom(clazz)
            && !Resource.class.isAssignableFrom(clazz);
    }

    @Override
    protected Object readInternal(final Class<?> clazz, final HttpInputMessage inputMessage) throws IOException {

        try {

            final Object value = getSerializer().deserialize(inputMessage.getBody(), clazz);

            if (value == null) {

                throw new HttpMessageNotReadableException(
                    "JSON deserialization resulted in null; null body or " + "literal 'null' is not permitted",
                    inputMessage);
            }

            return value;
        } catch (final SerializationException e) {

            // The cause carries the only actionable detail — which type had no converter, or where
            // the document failed to parse — and a bare "Could not deserialize JSON" hides it behind
            // a 400 that names nothing.
            throw new HttpMessageNotReadableException(
                "Could not deserialize JSON into " + clazz.getName() + ": " + e.getMessage(), e, inputMessage);
        }
    }

    @Override
    protected void writeInternal(final Object object, final HttpOutputMessage outputMessage) throws IOException {

        try {

            getSerializer().serialize(object, outputMessage.getBody());
        } catch (final SerializationException e) {

            throw new HttpMessageNotWritableException("Could not serialize object", e);
        }
    }
}
