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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.webflux.dsljson.serializer;

import java.util.List;
import java.util.Map;

import org.jspecify.annotations.Nullable;
import org.reactivestreams.Publisher;
import org.springframework.core.ResolvableType;
import org.springframework.core.codec.Encoder;
import org.springframework.core.codec.EncodingException;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.core.io.buffer.DataBufferFactory;
import org.springframework.core.io.buffer.DataBufferUtils;
import org.springframework.http.MediaType;
import org.springframework.util.MimeType;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.adapter.serializer.exception.SerializationException;
import dev.daymor.ultimanexus.jvm.infrastructure.dsljson.serializer.DslJsonSerializer;

/**
 * Encodes response values to JSON with DSL-JSON on the reactive stack.
 *
 * <p>
 * This is the WebFlux peer of the servlet stack's DSL-JSON
 * {@code HttpMessageConverter}. WebFlux does not use
 * {@code HttpMessageConverter} at all — it encodes through
 * {@link Encoder} / {@code Decoder} codecs over {@link DataBuffer}s — so
 * the reflection-free serializer needs this adapter to reach a
 * non-blocking application.
 * </p>
 *
 * <p>
 * Encoding is per-element and fully buffered into one {@link DataBuffer}:
 * DSL-JSON writes a complete document per value, which is exactly what a
 * REST response body is. Streaming a single value in chunks would require
 * an incremental writer DSL-JSON does not expose, and the framework's
 * streaming surfaces emit one JSON document per element rather than one
 * document split across buffers.
 * </p>
 *
 * {@snippet :
 *
 * Encoder<Object> encoder = new DslJsonEncoder(serializer);
 *
 * Flux<DataBuffer> body = encoder.encode(Mono.just(account), bufferFactory, elementType, mediaType, hints);
 * }
 *
 * @author Malcolm Rozé
 * @see    DslJsonDecoder
 * @since  0.9.0
 */
public class DslJsonEncoder implements Encoder<Object> {

    /** Opens a JSON array. */
    private static final byte[] ARRAY_OPEN = {
        '['
    };

    /** Closes a JSON array. */
    private static final byte[] ARRAY_CLOSE = {
        ']'
    };

    /** Separates two elements of a JSON array. */
    private static final byte[] ELEMENT_SEPARATOR = {
        ','
    };

    /** The JSON media types this encoder writes. */
    private static final List<MimeType> MIME_TYPES
        = List.of(MediaType.APPLICATION_JSON, new MediaType("application", "*+json"));

    /** The reflection-free serializer doing the actual writing. */
    private final DslJsonSerializer serializer;

    /**
     * Creates an encoder over the shared DSL-JSON serializer.
     *
     * @param dslJsonSerializer the reflection-free serializer.
     */
    public DslJsonEncoder(final DslJsonSerializer dslJsonSerializer) {

        this.serializer = dslJsonSerializer;
    }

    @Override
    public boolean canEncode(final ResolvableType elementType, final @Nullable MimeType mimeType) {

        if (mimeType != null && !supportsMimeType(mimeType)) {

            return false;
        }
        return CodecSupport.isEncodable(elementType.toClass());
    }

    @Override
    public Flux<DataBuffer> encode(
        final Publisher<?> inputStream, final DataBufferFactory bufferFactory, final ResolvableType elementType,
        final @Nullable MimeType mimeType, final @Nullable Map<String, Object> hints) {

        if (inputStream instanceof Mono) {

            return Mono.from(inputStream)
                .map(value -> encodeValue(value, bufferFactory, elementType, mimeType, hints))
                .flux();
        }
        // A multi-element publisher is one JSON array, not a run of documents. This encoder advertises
        // only application/json and application/*+json -- never a streaming type such as
        // application/x-ndjson -- so there is no case in which element-per-document output would be
        // correct, and emitting it produced a body no parser accepts.
        // The collected elements are released when the source fails or the request is cancelled before
        // they are joined: collectList hands what it gathered to the discard hook rather than to anyone.
        return Flux.from(inputStream)
            .map(value -> encodeValue(value, bufferFactory, elementType, mimeType, hints))
            .collectList()
            .map(elements -> joinAsArray(elements, bufferFactory))
            .doOnDiscard(DataBuffer.class, DataBufferUtils::release)
            .flux();
    }

    private static DataBuffer joinAsArray(final List<DataBuffer> elements, final DataBufferFactory bufferFactory) {

        final DataBuffer array = bufferFactory.allocateBuffer(arrayCapacity(elements));
        array.write(ARRAY_OPEN);

        for (int index = 0; index < elements.size(); index++) {

            if (index > 0) {

                array.write(ELEMENT_SEPARATOR);
            }
            final DataBuffer element = elements.get(index);
            array.write(element);
            DataBufferUtils.release(element);
        }
        array.write(ARRAY_CLOSE);

        return array;
    }

    private static int arrayCapacity(final List<DataBuffer> elements) {

        int capacity = ARRAY_OPEN.length + ARRAY_CLOSE.length;

        for (final DataBuffer element: elements) {

            capacity += element.readableByteCount() + ELEMENT_SEPARATOR.length;
        }
        return capacity;
    }

    @Override
    public DataBuffer encodeValue(
        final Object value, final DataBufferFactory bufferFactory, final ResolvableType valueType,
        final @Nullable MimeType mimeType, final @Nullable Map<String, Object> hints) {

        try {

            final byte[] bytes = serializer.serialize(value);
            return bufferFactory.wrap(bytes);
        } catch (final SerializationException e) {

            throw new EncodingException("Could not serialize object to JSON: " + e.getMessage(), e);
        }
    }

    @Override
    public List<MimeType> getEncodableMimeTypes() {

        return MIME_TYPES;
    }

    private static boolean supportsMimeType(final MimeType mimeType) {

        for (final MimeType candidate: MIME_TYPES) {

            if (candidate.isCompatibleWith(mimeType)) {

                return true;
            }
        }
        return false;
    }
}
