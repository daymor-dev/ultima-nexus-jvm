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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.web.patch;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.annotation.PatchStrategy;
import dev.daymor.ultimanexus.jvm.application.contract.patch.JsonPatch;
import dev.daymor.ultimanexus.jvm.application.contract.patch.MergeDtoPatch;
import dev.daymor.ultimanexus.jvm.application.contract.patch.MergePatch;
import dev.daymor.ultimanexus.jvm.application.contract.patch.Patch;
import dev.daymor.ultimanexus.jvm.application.exception.UnsupportedPatchStrategyException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

/**
 * Unit tests for the {@link PatchPayloadParser} façade — the
 * single dispatch surface that resolves the inbound
 * {@code Content-Type}, validates against the per-resource
 * allow-list, and parses the body via the matching parser.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class PatchPayloadParserTest {

    /** Body sentinel — content irrelevant; the parsers are stubbed. */
    private static final byte[] BODY = "ignored".getBytes(StandardCharsets.UTF_8);

    /** All three strategies — maximally-permissive allow-list. */
    private static final Set<PatchStrategy> ALL = EnumSet.allOf(PatchStrategy.class);

    /** {@code application/json} media-type literal. */
    private static final String APPLICATION_JSON = "application/json";

    /** {@code application/json-patch+json} media-type literal. */
    private static final String APPLICATION_JSON_PATCH = "application/json-patch+json";

    /** {@code application/merge-patch+json} media-type literal. */
    private static final String APPLICATION_MERGE_PATCH = "application/merge-patch+json";

    /** Sample partial-DTO instance returned by the stubbed deserializer. */
    private static final SamplePartial PARTIAL = new SamplePartial("Acme");

    /** Negotiator wired with framework defaults, shared across tests. */
    private static final PatchContentTypeNegotiator NEGOTIATOR
        = new PatchContentTypeNegotiator(PatchProperties.defaults());

    private static BodyDeserializer returningPartial() {

        return new BodyDeserializer() {

            @Override
            public <T> T deserialize(final byte[] body, final Class<T> type) {

                return type.cast(PARTIAL);
            }
        };
    }

    private static BodyDeserializer returningTree() {

        return new BodyDeserializer() {

            @Override
            public <T> T deserialize(final byte[] body, final Class<T> type) {

                return type.cast(new LinkedHashMap<>());
            }
        };
    }

    private static BodyDeserializer returningEmptyArray() {

        return new BodyDeserializer() {

            @Override
            public <T> T deserialize(final byte[] body, final Class<T> type) {

                return type.cast(List.of());
            }
        };
    }

    private static BodyDeserializer alwaysFailing() {

        return new BodyDeserializer() {

            @Override
            public <T> T deserialize(final byte[] body, final Class<T> type) throws IOException {

                throw new IOException("must not be called");
            }
        };
    }

    private static
        PatchPayloadParser facadeWith(final BodyDeserializer mergePatchSource, final BodyDeserializer jsonPatchSource) {

        return new PatchPayloadParser(NEGOTIATOR, new MergePatchParser(mergePatchSource),
            new JsonPatchParser(jsonPatchSource));
    }

    @Nested
    class ConstructorValidationTests {

        @Test
        void shouldRejectNullNegotiator() {

            assertThatNullPointerException().isThrownBy(() -> new PatchPayloadParser(null,
                new MergePatchParser(alwaysFailing()), new JsonPatchParser(alwaysFailing())));
        }

        @Test
        void shouldRejectNullMergePatchParser() {

            assertThatNullPointerException()
                .isThrownBy(() -> new PatchPayloadParser(NEGOTIATOR, null, new JsonPatchParser(alwaysFailing())));
        }

        @Test
        void shouldRejectNullJsonPatchParser() {

            assertThatNullPointerException()
                .isThrownBy(() -> new PatchPayloadParser(NEGOTIATOR, new MergePatchParser(alwaysFailing()), null));
        }
    }

    @Nested
    class DispatchTests {

        @Test
        void shouldDispatchToMergeDtoParserWhenContentTypeIsApplicationJson() {

            final PatchPayloadParser facade = facadeWith(alwaysFailing(), alwaysFailing());
            final MergeDtoPatchParser<SamplePartial> dtoParser
                = new MergeDtoPatchParser<>(returningPartial(), SamplePartial.class);

            final Patch parsed = facade.parse(APPLICATION_JSON, BODY, ALL, dtoParser);

            assertThat(parsed).isInstanceOf(MergeDtoPatch.class);
            assertThat(((MergeDtoPatch<?>) parsed).partial()).isSameAs(PARTIAL);
        }

        @Test
        void shouldDispatchToMergePatchParserWhenContentTypeIsMergePatchJson() {

            final PatchPayloadParser facade = facadeWith(returningTree(), alwaysFailing());

            final Patch parsed = facade.parse(APPLICATION_MERGE_PATCH, BODY, ALL, null);

            assertThat(parsed).isInstanceOf(MergePatch.class);
        }

        @Test
        void shouldDispatchToJsonPatchParserWhenContentTypeIsJsonPatchJson() {

            final PatchPayloadParser facade = facadeWith(alwaysFailing(), returningEmptyArray());

            final Patch parsed = facade.parse(APPLICATION_JSON_PATCH, BODY, ALL, null);

            assertThat(parsed).isInstanceOf(JsonPatch.class);
        }
    }

    @Nested
    class AllowListTests {

        @Test
        void shouldRejectStrategyOutsideAllowList() {

            final PatchPayloadParser facade = facadeWith(alwaysFailing(), alwaysFailing());

            assertThatExceptionOfType(UnsupportedPatchStrategyException.class)
                .isThrownBy(() -> facade.parse(APPLICATION_JSON_PATCH, BODY, EnumSet.of(PatchStrategy.MERGE_DTO),
                    new MergeDtoPatchParser<>(alwaysFailing(), SamplePartial.class)));
        }

        @Test
        void shouldFailFastWhenMergeDtoStrategyIsAllowedButParserIsNull() {

            final PatchPayloadParser facade = facadeWith(alwaysFailing(), alwaysFailing());

            assertThatExceptionOfType(IllegalStateException.class)
                .isThrownBy(() -> facade.parse(APPLICATION_JSON, BODY, ALL, null))
                .withMessageContaining("No parser wired");
        }
    }

    /**
     * Minimal partial-DTO record used by the parser stubs.
     *
     * @param name the {@code name} component.
     */
    record SamplePartial(String name) {}
}
