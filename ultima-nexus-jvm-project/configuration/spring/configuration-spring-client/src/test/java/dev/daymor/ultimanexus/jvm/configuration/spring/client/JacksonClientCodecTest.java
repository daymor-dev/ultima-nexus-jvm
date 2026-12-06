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

package dev.daymor.ultimanexus.jvm.configuration.spring.client;

import java.util.List;

import org.junit.jupiter.api.Test;
import tools.jackson.core.JsonGenerator;
import tools.jackson.core.JsonParser;
import tools.jackson.databind.DeserializationContext;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.SerializationContext;
import tools.jackson.databind.ValueDeserializer;
import tools.jackson.databind.ValueSerializer;
import tools.jackson.databind.annotation.JsonDeserialize;
import tools.jackson.databind.annotation.JsonSerialize;

import dev.daymor.ultimanexus.jvm.application.contract.client.ClientPage;
import dev.daymor.ultimanexus.jvm.application.contract.client.ClientWire;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link JacksonClientCodec}, covering scalar, list, and
 * HAL-envelope paged decoding.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class JacksonClientCodecTest {

    /** A sample expected total-elements value. */
    private static final int TOTAL_ELEMENTS = 2;

    /** The scalar widget name asserted across the scalar-decode cases. */
    private static final String GEAR = "gear";

    /** A scalar body naming the gear widget. */
    private static final String GEAR_BODY = "{\"name\":\"gear\"}";

    /** The codec under test over a real Jackson mapper. */
    private final JacksonClientCodec codec = new JacksonClientCodec(new ObjectMapper());

    @Test
    void shouldDecodeScalarBody() {

        final Widget widget = codec.decode(GEAR_BODY, Widget.class);

        assertThat(widget).extracting(Widget::name).isEqualTo(GEAR);
    }

    @Test
    void shouldIgnoreHateoasLinksEnvelopeWhenDecodingScalarBody() {

        final Widget widget
            = codec.decode("{\"name\":\"gear\",\"_links\":{\"self\":{\"href\":\"/widgets/1\"}}}", Widget.class);

        assertThat(widget).as("the _links hypermedia envelope is ignored").extracting(Widget::name).isEqualTo(GEAR);
    }

    @Test
    void shouldMarkEncodeAsClientWire() {

        final String wire = codec.encode(new Marked());

        assertThat(wire).isEqualTo("{\"marked\":true}");
    }

    @Test
    void shouldMarkDecodeAsClientWire() {

        final Probe probe = codec.decode(GEAR_BODY, Probe.class);

        assertThat(probe).extracting(Probe::marked).isEqualTo(Boolean.TRUE);
    }

    @Test
    void shouldDecodeList() {

        final List<Widget> widgets = codec.decodeList("[{\"name\":\"a\"},{\"name\":\"b\"}]", Widget.class);

        assertThat(widgets).extracting(Widget::name).containsExactly("a", "b");
    }

    @Test
    void shouldDecodeHalEmbeddedPageWithMetadata() {

        final String body = "{\"_embedded\":{\"widgetList\":[{\"name\":\"a\"},{\"name\":\"b\"}]},"
            + "\"page\":{\"size\":20,\"totalElements\":2,\"totalPages\":1,\"number\":0}}";

        final ClientPage<Widget> page = codec.decodePage(body, Widget.class);

        assertThat(page.content()).extracting(Widget::name).containsExactly("a", "b");
        assertThat(page.metadata()).isNotNull();
        assertThat(page.metadata().totalElements()).isEqualTo(TOTAL_ELEMENTS);
    }

    @Test
    void shouldDecodePlainContentPageWhenNotHalEmbedded() {

        final ClientPage<Widget> page = codec.decodePage("{\"content\":[{\"name\":\"a\"}]}", Widget.class);

        assertThat(page.content()).extracting(Widget::name).containsExactly("a");
        assertThat(page.metadata()).isNull();
    }

    /** A body whose serializer writes whether the encode was marked as the client's own wire exchange. */
    @JsonSerialize(using = MarkedSerializer.class)
    private record Marked() {}

    /** Writes {@code {"marked":<attribute present>}}. */
    private static final class MarkedSerializer extends ValueSerializer<Marked> {

        @Override
        public void serialize(final Marked value, final JsonGenerator gen, final SerializationContext ctxt) {

            gen.writeStartObject();
            gen.writeBooleanProperty("marked", Boolean.TRUE.equals(ctxt.getAttribute(ClientWire.ATTRIBUTE)));
            gen.writeEndObject();
        }
    }

    /**
     * A decodable element that records whether its decode was marked as the client's own wire exchange.
     *
     * @param marked whether the decode carried the client-wire attribute.
     */
    @JsonDeserialize(using = ProbeDeserializer.class)
    private record Probe(boolean marked) {}

    /** Builds a {@link Probe} from the decode context's client-wire attribute. */
    private static final class ProbeDeserializer extends ValueDeserializer<Probe> {

        @Override
        public Probe deserialize(final JsonParser parser, final DeserializationContext ctxt) {

            parser.skipChildren();
            return new Probe(Boolean.TRUE.equals(ctxt.getAttribute(ClientWire.ATTRIBUTE)));
        }
    }

    /**
     * A minimal decodable element used across the codec tests.
     *
     * @param name the widget name.
     */
    private record Widget(String name) {}
}
