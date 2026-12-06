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

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import org.jspecify.annotations.Nullable;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.ObjectReader;
import tools.jackson.databind.ObjectWriter;

import dev.daymor.ultimanexus.jvm.application.contract.client.ClientCodec;
import dev.daymor.ultimanexus.jvm.application.contract.client.ClientException;
import dev.daymor.ultimanexus.jvm.application.contract.client.ClientPage;
import dev.daymor.ultimanexus.jvm.application.contract.client.ClientWire;

/**
 * {@link ClientCodec} backed by a Jackson {@link ObjectMapper}.
 *
 * <p>
 * The default body codec for a generated typed client. It delegates to the
 * application's Jackson {@link ObjectMapper} so a client's wire format matches
 * the server's, and translates any Jackson failure into the neutral
 * {@link ClientException} so no serializer type leaks past the contract. Paged
 * decoding tolerates the framework's HAL envelope — content under
 * {@code _embedded.<rel>} and metadata under {@code page} — as well as a plain
 * {@code content} array. Object decoding is lenient about unknown properties so
 * a client targeting a HATEOAS-enabled resource ignores the {@code _links}
 * hypermedia envelope its typed response record does not model, without
 * loosening the application's own strict server-side mapper.
 * </p>
 *
 * {@snippet :
 *
 * ClientCodec codec = new JacksonClientCodec(objectMapper);
 *
 * String json = codec.encode(request);
 *
 * CompanyResponse company = codec.decode(json, CompanyResponse.class);
 *
 * ClientPage<CompanyResponse> page = codec.decodePage(pageJson, CompanyResponse.class);
 * }
 *
 * @author Malcolm Rozé
 * @see    ClientCodec
 * @since  0.9.0
 */
public final class JacksonClientCodec implements ClientCodec {

    /** The HAL embedded-content object key. */
    private static final String EMBEDDED = "_embedded";

    /** The plain content-array key. */
    private static final String CONTENT = "content";

    /** The page-metadata object key. */
    private static final String PAGE = "page";

    /** The page-size metadata key. */
    private static final String SIZE = "size";

    /** The total-elements metadata key. */
    private static final String TOTAL_ELEMENTS = "totalElements";

    /** The total-pages metadata key. */
    private static final String TOTAL_PAGES = "totalPages";

    /** The page-number metadata key. */
    private static final String NUMBER = "number";

    /** The metadata default when the server did not compute a value. */
    private static final long UNKNOWN = -1L;

    /** The Jackson mapper delegated to for encoding and decoding. */
    private final ObjectMapper objectMapper;

    /**
     * The unknown-property-tolerant reader used for every response decode, marked as the client's own wire exchange.
     */
    private final ObjectReader lenientReader;

    /** The writer used for every request encode, marked as the client's own wire exchange. */
    private final ObjectWriter wireWriter;

    /**
     * Creates a codec over the given mapper.
     *
     * @param objectMapper the Jackson mapper, never {@code null}.
     */
    @SuppressFBWarnings(
        value = "EI_EXPOSE_REP2",
        justification = "The ObjectMapper is intentionally shared — it is the application's configured mapper, held so "
            + "the client's wire format matches the server's")
    public JacksonClientCodec(final ObjectMapper objectMapper) {

        this.objectMapper = objectMapper;
        this.lenientReader = objectMapper.reader()
            .without(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
            .withAttribute(ClientWire.ATTRIBUTE, Boolean.TRUE);
        this.wireWriter = objectMapper.writer().withAttribute(ClientWire.ATTRIBUTE, Boolean.TRUE);
    }

    @Override
    public String encode(final Object body) {

        try {

            return wireWriter.writeValueAsString(body);
        } catch (final JacksonException exception) {

            throw new ClientException("Failed to encode client request body", exception);
        }
    }

    @Override
    public <T> @Nullable T decode(final String content, final Class<T> type) {

        try {

            return type.cast(lenientReader.forType(type).readValue(content));
        } catch (final JacksonException exception) {

            throw new ClientException("Failed to decode client response body", exception);
        }
    }

    @Override
    public <E> List<E> decodeList(final String content, final Class<E> elementType) {

        try {

            return elements(objectMapper.readTree(content), elementType);
        } catch (final JacksonException exception) {

            throw new ClientException("Failed to decode client response list", exception);
        }
    }

    @Override
    public <E> ClientPage<E> decodePage(final String content, final Class<E> elementType) {

        try {

            final JsonNode root = objectMapper.readTree(content);
            return new ClientPage<>(elements(contentNode(root), elementType), metadataOf(root));
        } catch (final JacksonException exception) {

            throw new ClientException("Failed to decode client response page", exception);
        }
    }

    private <E> List<E> elements(@Nullable final JsonNode arrayNode, final Class<E> elementType) {

        final List<E> content = new ArrayList<>();

        if (arrayNode != null && arrayNode.isArray()) {

            for (final JsonNode element: arrayNode) {

                content.add(elementType.cast(lenientReader.forType(elementType).readValue(element)));
            }
        }
        return content;
    }

    private static @Nullable JsonNode contentNode(final JsonNode root) {

        final JsonNode embedded = root.get(EMBEDDED);

        if (embedded != null && embedded.isObject()) {

            for (final Map.Entry<String, JsonNode> entry: embedded.properties()) {

                if (entry.getValue().isArray()) {

                    return entry.getValue();
                }
            }
        }
        return root.get(CONTENT);
    }

    private static ClientPage.@Nullable PageMetadata metadataOf(final JsonNode root) {

        final JsonNode page = root.get(PAGE);

        if (page == null || !page.isObject()) {

            return null;
        }
        return new ClientPage.PageMetadata(longValue(page, SIZE), longValue(page, TOTAL_ELEMENTS),
            longValue(page, TOTAL_PAGES), longValue(page, NUMBER));
    }

    private static long longValue(final JsonNode node, final String field) {

        final JsonNode value = node.get(field);

        if (value == null || !value.isNumber()) {

            return UNKNOWN;
        }
        return value.asLong();
    }
}
