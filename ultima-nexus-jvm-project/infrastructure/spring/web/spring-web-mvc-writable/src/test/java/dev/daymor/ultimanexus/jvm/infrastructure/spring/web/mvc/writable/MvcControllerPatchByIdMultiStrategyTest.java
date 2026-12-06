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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.writable;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Predicate;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.http.ResponseEntity;

import dev.daymor.ultimanexus.jvm.adapter.input.writable.InputAdapterPatchById;
import dev.daymor.ultimanexus.jvm.annotation.PatchStrategy;
import dev.daymor.ultimanexus.jvm.application.contract.patch.JsonPatch;
import dev.daymor.ultimanexus.jvm.application.contract.patch.MergeDtoPatch;
import dev.daymor.ultimanexus.jvm.application.contract.patch.MergePatch;
import dev.daymor.ultimanexus.jvm.application.contract.patch.Patch;
import dev.daymor.ultimanexus.jvm.application.contract.readable.VersionSnapshot;
import dev.daymor.ultimanexus.jvm.application.exception.UnsupportedPatchStrategyException;
import dev.daymor.ultimanexus.jvm.domain.identifiable.testing.TestIdentifiable;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.patch.BodyDeserializer;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.patch.JsonPatchParser;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.patch.MergeDtoPatchParser;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.patch.MergePatchParser;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.patch.PatchContentTypeNegotiator;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.patch.PatchPayloadParser;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.patch.PatchProperties;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

/**
 * Unit tests for {@link MvcControllerPatchByIdMultiStrategy} dispatch
 * across the three PATCH wire formats.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class MvcControllerPatchByIdMultiStrategyTest {

    /** Test ID value. */
    private static final int TEST_ID = 42;

    /** Body sentinel — content irrelevant; the parsers are stubbed. */
    private static final byte[] BODY = "ignored".getBytes(StandardCharsets.UTF_8);

    /** All three strategies — used as the maximally-permissive allow-list. */
    private static final Set<PatchStrategy> ALL = EnumSet.allOf(PatchStrategy.class);

    /** {@code application/json} media-type literal. */
    private static final String APPLICATION_JSON = "application/json";

    /** {@code application/json-patch+json} media-type literal. */
    private static final String APPLICATION_JSON_PATCH = "application/json-patch+json";

    /** {@code application/merge-patch+json} media-type literal. */
    private static final String APPLICATION_MERGE_PATCH = "application/merge-patch+json";

    /** Sample partial-DTO instance returned by the stubbed deserializer. */
    private static final SamplePartial PARTIAL = new SamplePartial("Acme");

    /** Sample {@code If-Match} header value used by the precondition tests. */
    private static final String IF_MATCH_TAG_SEVEN = "\"7\"";

    /** Sample {@code If-Unmodified-Since} HTTP-date used by the precondition tests. */
    private static final String IF_UNMODIFIED_SINCE_DATE = "Wed, 21 Oct 2026 07:28:00 GMT";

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
    class DispatchTests {

        @Test
        void shouldDispatchToMergeDtoParserWhenContentTypeIsApplicationJson() {

            final AtomicReference<@Nullable Patch> received = new AtomicReference<>();
            final StubController controller = new StubController(facadeWith(alwaysFailing(), alwaysFailing()), ALL,
                new MergeDtoPatchParser<>(returningPartial(), SamplePartial.class),
                new CapturingPatchAdapter(received));

            controller.patchById(TEST_ID, BODY, APPLICATION_JSON, null, null);

            assertThat(received.get()).isInstanceOf(MergeDtoPatch.class);
            assertThat(((MergeDtoPatch<?>) received.get()).partial()).isSameAs(PARTIAL);
        }

        @Test
        void shouldDispatchToMergePatchParserWhenContentTypeIsMergePatchJson() {

            final AtomicReference<@Nullable Patch> received = new AtomicReference<>();
            final StubController controller = new StubController(facadeWith(returningTree(), alwaysFailing()), ALL,
                null, new CapturingPatchAdapter(received));

            controller.patchById(TEST_ID, BODY, APPLICATION_MERGE_PATCH, null, null);

            assertThat(received.get()).isInstanceOf(MergePatch.class);
        }

        @Test
        void shouldDispatchToJsonPatchParserWhenContentTypeIsJsonPatchJson() {

            final AtomicReference<@Nullable Patch> received = new AtomicReference<>();
            final StubController controller = new StubController(facadeWith(alwaysFailing(), returningEmptyArray()),
                ALL, null, new CapturingPatchAdapter(received));

            controller.patchById(TEST_ID, BODY, APPLICATION_JSON_PATCH, null, null);

            assertThat(received.get()).isInstanceOf(JsonPatch.class);
        }
    }

    @Nested
    class AllowListTests {

        @Test
        void shouldRejectStrategyOutsideAllowList() {

            final StubController controller = new StubController(facadeWith(alwaysFailing(), alwaysFailing()),
                EnumSet.of(PatchStrategy.MERGE_DTO), new MergeDtoPatchParser<>(alwaysFailing(), SamplePartial.class),
                new CapturingPatchAdapter(new AtomicReference<>()));

            assertThatExceptionOfType(UnsupportedPatchStrategyException.class)
                .isThrownBy(() -> controller.patchById(TEST_ID, BODY, APPLICATION_JSON_PATCH, null, null));
        }

        @Test
        void shouldFailFastWhenAllowedMergeDtoStrategyHasNoParser() {

            final StubController controller = new StubController(facadeWith(alwaysFailing(), alwaysFailing()), ALL,
                null, new CapturingPatchAdapter(new AtomicReference<>()));

            assertThatExceptionOfType(IllegalStateException.class)
                .isThrownBy(() -> controller.patchById(TEST_ID, BODY, APPLICATION_JSON, null, null))
                .withMessageContaining("No parser wired");
        }

        @Test
        void shouldAcceptNullMergeDtoParserWhenMergeDtoStrategyIsNotAllowed() {

            // Arrange — entity opts only into the RFC 7396 + RFC 6902 strategies;
            // the partial-DTO parser is legitimately null because MERGE_DTO is not in the allow-list.
            final AtomicReference<@Nullable Patch> received = new AtomicReference<>();
            final StubController controller = new StubController(facadeWith(returningTree(), alwaysFailing()),
                EnumSet.of(PatchStrategy.MERGE_PATCH, PatchStrategy.JSON_PATCH), null,
                new CapturingPatchAdapter(received));

            // Act
            controller.patchById(TEST_ID, BODY, APPLICATION_MERGE_PATCH, null, null);

            // Assert
            assertThat(controller.getMergeDtoPatchParser()).isNull();
            assertThat(received.get()).isInstanceOf(MergePatch.class);
        }
    }

    @Nested
    class PreconditionTests {

        @Test
        void shouldDefaultToAlwaysTruePreconditionWhenHookNotOverridden() {

            final StubController controller = new StubController(facadeWith(alwaysFailing(), alwaysFailing()), ALL,
                new MergeDtoPatchParser<>(returningPartial(), SamplePartial.class),
                new CapturingPatchAdapter(new AtomicReference<>()));

            final Predicate<VersionSnapshot> defaultPredicate = controller.buildPrecondition("\"5\"", null);

            assertThat(defaultPredicate.test(VersionSnapshot.EMPTY)).isTrue();
        }

        @Test
        void shouldInvokeBuildPreconditionWithSuppliedHeaders() {

            final RecordingPreconditionStubController controller
                = new RecordingPreconditionStubController(facadeWith(alwaysFailing(), alwaysFailing()), ALL,
                    new MergeDtoPatchParser<>(returningPartial(), SamplePartial.class),
                    new CapturingPatchAdapter(new AtomicReference<>()));

            controller.patchById(TEST_ID, BODY, APPLICATION_JSON, IF_MATCH_TAG_SEVEN, IF_UNMODIFIED_SINCE_DATE);

            assertThat(controller.getLastIfMatch()).isEqualTo(IF_MATCH_TAG_SEVEN);
            assertThat(controller.getLastIfUnmodifiedSince()).isEqualTo(IF_UNMODIFIED_SINCE_DATE);
        }
    }

    /**
     * Minimal partial-DTO record used by the parser stubs.
     *
     * @param name the {@code name} component.
     */
    record SamplePartial(String name) {}

    /**
     * Stub controller that captures the {@link Patch} forwarded to
     * the input adapter so each dispatch path can be asserted.
     * Non-{@code final} so the recording precondition variant below
     * can override the {@code buildPrecondition} hook.
     */
    private static class StubController
        implements MvcControllerPatchByIdMultiStrategy<Integer, Integer, TestIdentifiable<Integer>> {

        /** The shared façade returned by the corresponding accessor. */
        private final PatchPayloadParser facade;

        /** The allow-list returned by {@code getAllowedStrategies()}. */
        private final Set<PatchStrategy> allowed;

        /** The per-entity partial-DTO parser, or {@code null} when not wired. */
        @Nullable
        private final MergeDtoPatchParser<?> mergeDtoParser;

        /** The input adapter capturing the dispatched patch. */
        private final InputAdapterPatchById<Integer, Integer, TestIdentifiable<Integer>, ResponseEntity<?>> adapter;

        StubController(
            final PatchPayloadParser facade, final Set<PatchStrategy> allowed,
            @Nullable final MergeDtoPatchParser<?> mergeDtoParser,
            final InputAdapterPatchById<Integer, Integer, TestIdentifiable<Integer>, ResponseEntity<?>> adapter) {

            this.facade = facade;
            this.allowed = allowed;
            this.mergeDtoParser = mergeDtoParser;
            this.adapter = adapter;
        }

        @Override
        public PatchPayloadParser getPatchPayloadParser() {

            return facade;
        }

        @Override
        public Set<PatchStrategy> getAllowedStrategies() {

            return allowed;
        }

        @Override
        @Nullable
        public MergeDtoPatchParser<?> getMergeDtoPatchParser() {

            return mergeDtoParser;
        }

        @Override
        public
            InputAdapterPatchById<Integer, Integer, TestIdentifiable<Integer>, ResponseEntity<?>>
            getInputAdapterPatchById() {

            return adapter;
        }
    }

    /**
     * Stub controller that records the inbound conditional-request
     * headers passed to {@link
     * MvcControllerPatchByIdMultiStrategy#buildPrecondition(String, String)}.
     */
    private static final class RecordingPreconditionStubController extends StubController {

        /** The {@code If-Match} header captured from the most recent invocation. */
        @Nullable
        private String lastIfMatch;

        /** The {@code If-Unmodified-Since} header captured from the most recent invocation. */
        @Nullable
        private String lastIfUnmodifiedSince;

        RecordingPreconditionStubController(
            final PatchPayloadParser facade, final Set<PatchStrategy> allowed,
            @Nullable final MergeDtoPatchParser<?> mergeDtoParser,
            final InputAdapterPatchById<Integer, Integer, TestIdentifiable<Integer>, ResponseEntity<?>> adapter) {

            super(facade, allowed, mergeDtoParser, adapter);
        }

        @Nullable
        String getLastIfMatch() {

            return lastIfMatch;
        }

        @Nullable
        String getLastIfUnmodifiedSince() {

            return lastIfUnmodifiedSince;
        }

        @Override
        public Predicate<VersionSnapshot> buildPrecondition(
            @Nullable final String ifMatch, @Nullable final String ifUnmodifiedSince) {

            this.lastIfMatch = ifMatch;
            this.lastIfUnmodifiedSince = ifUnmodifiedSince;
            return snapshot -> true;
        }
    }
}
