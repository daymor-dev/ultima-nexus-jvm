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

import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.reactivestreams.Publisher;
import org.springframework.core.MethodParameter;
import org.springframework.core.ResolvableType;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.core.io.buffer.DefaultDataBufferFactory;
import org.springframework.http.MediaType;
import org.springframework.util.MimeType;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.infrastructure.dsljson.serializer.DslJsonSerializer;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for the WebFlux DSL-JSON codecs.
 *
 * <p>
 * These run against a real {@link DslJsonSerializer} rather than a mock:
 * the point of the codecs is that the bytes on the wire round-trip, which
 * a stubbed serializer would assert nothing about.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class DslJsonCodecTest {

    /** The horizontal coordinate the decode fixture carries. */
    private static final int DECODED_LEFT = 7;

    /** The JSON that separates the left coordinate from the top one. */
    private static final String TOP_KEY = ",\"top\":";

    /** The vertical coordinate the decode fixture carries. */
    private static final int DECODED_TOP = 9;

    /** The buffer factory standing in for the server's allocator. */
    private static final DefaultDataBufferFactory FACTORY = new DefaultDataBufferFactory();

    /** The serializer both codecs delegate to. */
    private final DslJsonSerializer serializer = new DslJsonSerializer();

    /** The encoder under test. */
    private final DslJsonEncoder encoder = new DslJsonEncoder(serializer);

    /** The decoder under test. */
    private final DslJsonDecoder decoder = new DslJsonDecoder(serializer);

    @Test
    void shouldEncodeValueAsJsonWhenWritingResponse() {

        final DataBuffer buffer = encoder.encodeValue(new Point(3, 4), FACTORY, ResolvableType.forClass(Point.class),
            MediaType.APPLICATION_JSON, null);

        assertThat(bytesOf(buffer)).contains("\"left\":3").contains("\"top\":4");
    }

    @Test
    void shouldDecodeJsonBackToTheValueWhenReadingRequest() {

        final String json = "{\"left\":" + DECODED_LEFT + TOP_KEY + DECODED_TOP + "}";
        final DataBuffer body = FACTORY.wrap(json.getBytes(StandardCharsets.UTF_8));

        final Object decoded
            = decoder.decode(body, ResolvableType.forClass(Point.class), MediaType.APPLICATION_JSON, null);

        assertThat(decoded).isEqualTo(new Point(DECODED_LEFT, DECODED_TOP));
    }

    @Test
    void shouldBindGenericBodyItemsToTheTypeTheHandlerFixesWhenReadingRequest() throws NoSuchMethodException {

        // The handler declares Envelope<IN> on a generic interface and the controller fixes IN: the
        // decoder has to read the items as Point, not as the maps an erased Envelope would give.
        final Method handler = Handler.class.getMethod("handle", Envelope.class);
        final ResolvableType bodyType = ResolvableType
            .forMethodParameter(new MethodParameter(handler, 0).withContainingClass(PointHandler.class));
        final String json
            = "{\"items\":[{\"left\":1,\"top\":2},{\"left\":" + DECODED_LEFT + TOP_KEY + DECODED_TOP + "}]}";
        final DataBuffer body = FACTORY.wrap(json.getBytes(StandardCharsets.UTF_8));

        final Object decoded = decoder.decode(body, bodyType, MediaType.APPLICATION_JSON, null);

        assertThat(decoded).isEqualTo(new Envelope<>(List.of(new Point(1, 2), new Point(DECODED_LEFT, DECODED_TOP))));
    }

    @Test
    void shouldClaimJsonMediaTypeWhenAskedToEncode() {

        assertThat(encoder.canEncode(ResolvableType.forClass(Point.class), MediaType.APPLICATION_JSON)).isTrue();
        assertThat(decoder.canDecode(ResolvableType.forClass(Point.class), MediaType.APPLICATION_JSON)).isTrue();
    }

    @Test
    void shouldDeclineNonJsonMediaTypeWhenAskedToEncode() {

        final MimeType xml = MediaType.APPLICATION_XML;

        assertThat(encoder.canEncode(ResolvableType.forClass(Point.class), xml)).isFalse();
        assertThat(decoder.canDecode(ResolvableType.forClass(Point.class), xml)).isFalse();
    }

    @Test
    void shouldDeclineStringWhenAskedToEncode() {

        // A String holding JSON is a pre-rendered document: claiming it would emit a quoted,
        // escaped JSON string where the receiver expects an object.
        assertThat(encoder.canEncode(ResolvableType.forClass(String.class), MediaType.APPLICATION_JSON)).isFalse();
    }

    @Test
    void shouldDeclineByteArrayAndResourceWhenAskedToEncode() {

        assertThat(encoder.canEncode(ResolvableType.forClass(byte[].class), MediaType.APPLICATION_JSON)).isFalse();
        assertThat(encoder.canEncode(ResolvableType.forClass(DataBuffer.class), MediaType.APPLICATION_JSON)).isFalse();
    }

    @Test
    void shouldEncodeEveryPublishedElementIntoOneJsonArray() {

        // The case the endpoint tests could not see: every other test here calls encodeValue, the
        // single-value method, so a publisher emitting more than one element was never encoded. It
        // produced a run of concatenated documents, which no JSON parser accepts.
        final String json = encodedFlux(Flux.just(new Point(1, 2), new Point(3, 4)));

        assertThat(json).isEqualTo("[{\"left\":1,\"top\":2},{\"left\":3,\"top\":4}]");
    }

    @Test
    void shouldEncodeTheOneElementPublisherIntoSingletonArray() {

        // A one-element Flux is still a collection. Emitting the bare object would be valid JSON of
        // the wrong shape, which a client decodes as an empty collection rather than as an error.
        final String json = encodedFlux(Flux.just(new Point(1, 2)));

        assertThat(json).isEqualTo("[{\"left\":1,\"top\":2}]");
    }

    @Test
    void shouldEncodeAnEmptyPublisherAsAnEmptyJsonArray() {

        assertThat(encodedFlux(Flux.empty())).isEqualTo("[]");
    }

    @Test
    void shouldEncodeTheMonoIntoBareValueRatherThanArray() {

        // A Mono is one value, not a collection of one: wrapping it would change every single-object
        // endpoint on the reactive stack into an array.
        final String json = encodedFlux(Mono.just(new Point(5, 6)));

        assertThat(json).isEqualTo("{\"left\":5,\"top\":6}");
    }

    @Test
    void shouldAdvertiseJsonMimeTypesWhenQueried() {

        assertThat(encoder.getEncodableMimeTypes()).contains(MediaType.APPLICATION_JSON);
        assertThat(decoder.getDecodableMimeTypes()).contains(MediaType.APPLICATION_JSON);
    }

    private String encodedFlux(final Publisher<Point> values) {

        final StringBuilder encoded = new StringBuilder();
        encoder.encode(values, FACTORY, ResolvableType.forClass(Point.class), MediaType.APPLICATION_JSON, null)
            .toStream()
            .forEach(buffer -> encoded.append(bytesOf(buffer)));

        return encoded.toString();
    }

    private static String bytesOf(final DataBuffer buffer) {

        final byte[] bytes = new byte[buffer.readableByteCount()];
        buffer.read(bytes);
        return new String(bytes, StandardCharsets.UTF_8);
    }

    /**
     * A minimal value the runtime converter can round-trip.
     *
     * @param left the horizontal coordinate.
     * @param top  the vertical coordinate.
     */
    public record Point(int left, int top) {

    }

    /**
     * A generic request body, the shape of a bulk envelope.
     *
     * @param <T>   the item type.
     * @param items the items.
     */
    public record Envelope<T>(List<T> items) {

    }

    /**
     * A handler whose body type is generic in a type the implementing class fixes.
     *
     * @param <IN> the item type.
     */
    public interface Handler<IN> {

        /**
         * Handles a body.
         *
         * @param body the body.
         */
        void handle(Envelope<IN> body);
    }

    /** The handler fixing the item type to {@link Point}. */
    public static class PointHandler implements Handler<Point> {

        @Override
        public void handle(final Envelope<Point> body) {

            // Not invoked: only its generic signature is read.
        }
    }
}
