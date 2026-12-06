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
import org.springframework.core.codec.Decoder;
import org.springframework.core.codec.DecodingException;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.core.io.buffer.DataBufferUtils;
import org.springframework.http.MediaType;
import org.springframework.util.MimeType;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.adapter.serializer.exception.SerializationException;
import dev.daymor.ultimanexus.jvm.infrastructure.dsljson.serializer.DslJsonSerializer;

/**
 * Decodes JSON request bodies with DSL-JSON on the reactive stack.
 *
 * <p>
 * The WebFlux peer of the servlet stack's DSL-JSON
 * {@code HttpMessageConverter} read path. A request body arrives as a
 * stream of {@link DataBuffer}s, which are joined into one buffer before
 * parsing: DSL-JSON parses a complete document, and a JSON object split
 * across network buffers cannot be parsed incrementally without an
 * incremental reader it does not expose.
 * </p>
 *
 * <p>
 * The joined buffer is always released, including on a parse failure, so a
 * malformed body cannot leak a pooled Netty buffer.
 * </p>
 *
 * {@snippet :
 *
 * Decoder<Object> decoder = new DslJsonDecoder(serializer);
 *
 * Mono<Object> account = decoder.decodeToMono(body, elementType, mediaType, hints);
 * }
 *
 * @author Malcolm Rozé
 * @see    DslJsonEncoder
 * @since  0.9.0
 */
public class DslJsonDecoder implements Decoder<Object> {

    /** The JSON media types this decoder reads. */
    private static final List<MimeType> MIME_TYPES
        = List.of(MediaType.APPLICATION_JSON, new MediaType("application", "*+json"));

    /** The reflection-free serializer doing the actual parsing. */
    private final DslJsonSerializer serializer;

    /**
     * Creates a decoder over the shared DSL-JSON serializer.
     *
     * @param dslJsonSerializer the reflection-free serializer.
     */
    public DslJsonDecoder(final DslJsonSerializer dslJsonSerializer) {

        this.serializer = dslJsonSerializer;
    }

    @Override
    public boolean canDecode(final ResolvableType elementType, final @Nullable MimeType mimeType) {

        if (mimeType != null && !supportsMimeType(mimeType)) {

            return false;
        }
        return CodecSupport.isEncodable(elementType.toClass());
    }

    @Override
    public Flux<Object> decode(
        final Publisher<DataBuffer> inputStream, final ResolvableType elementType, final @Nullable MimeType mimeType,
        final @Nullable Map<String, Object> hints) {

        return decodeToMono(inputStream, elementType, mimeType, hints).flux();
    }

    @Override
    public Object decode(
        final DataBuffer buffer, final ResolvableType targetType, final @Nullable MimeType mimeType,
        final @Nullable Map<String, Object> hints) {

        return decodeBuffer(buffer, targetType);
    }

    @Override
    public Mono<Object> decodeToMono(
        final Publisher<DataBuffer> inputStream, final ResolvableType elementType, final @Nullable MimeType mimeType,
        final @Nullable Map<String, Object> hints) {

        return DataBufferUtils.join(inputStream).map(buffer -> decodeBuffer(buffer, elementType));
    }

    @Override
    public List<MimeType> getDecodableMimeTypes() {

        return MIME_TYPES;
    }

    private Object decodeBuffer(final DataBuffer buffer, final ResolvableType targetType) {

        final byte[] bytes = new byte[buffer.readableByteCount()];
        buffer.read(bytes);

        // A pooled buffer must be released on every path; a malformed body would otherwise leak one
        // per failed request, which only shows up under load as exhaustion rather than as an error.
        DataBufferUtils.release(buffer);

        try {

            final Object value = serializer.deserialize(bytes, ResolvedTypes.of(targetType));

            if (value == null) {

                throw new DecodingException(
                    "JSON deserialization resulted in null; null body or literal 'null' is not permitted");
            }
            return value;
        } catch (final SerializationException e) {

            // The cause names the type that had no converter, or where parsing failed; a bare
            // message would hide that behind a 400 that explains nothing.
            throw new DecodingException("Could not deserialize JSON into " + targetType + ": " + e.getMessage(), e);
        }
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
