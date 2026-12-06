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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.readable;

import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Predicate;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import dev.daymor.ultimanexus.jvm.adapter.Adaptable;
import dev.daymor.ultimanexus.jvm.adapter.input.readable.InputAdapterFindById;
import dev.daymor.ultimanexus.jvm.application.contract.readable.VersionSnapshot;
import dev.daymor.ultimanexus.jvm.application.port.input.readable.InputPortFindById;
import dev.daymor.ultimanexus.jvm.domain.identifiable.testing.TestIdentifiable;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link MvcControllerFindById} default method delegation
 * to the input adapter.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class MvcControllerFindByIdTest {

    /** Test ID value. */
    private static final int TEST_ID = 42;

    /** Sample body payload reused across the read-path tests. */
    private static final String FOUND_BODY = "found";

    /** Sample {@code If-None-Match} header value reused across the conditional-request tests. */
    private static final String IF_NONE_MATCH_TAG_SEVEN = "\"7\"";

    /** Sample {@code If-Modified-Since} HTTP-date reused across the conditional-request tests. */
    private static final String IF_MODIFIED_SINCE_DATE = "Wed, 21 Oct 2026 07:28:00 GMT";

    @Nested
    class FindByIdTests {

        @Test
        void shouldDelegateToAdapterWhenFindByIdCalled() {

            // Arrange
            final ResponseEntity<?> expected = ResponseEntity.ok(FOUND_BODY);
            final StubController controller = new StubController(expected);

            // Act
            final ResponseEntity<?> result = controller.findById(TEST_ID, null, null);

            // Assert
            assertThat(result).isSameAs(expected);
        }
    }

    /**
     * Exercises the three conditional-request branches inside the
     * default {@code findById(I, String, String)} method:
     * <ul>
     * <li>both {@code If-None-Match} and {@code If-Modified-Since}
     * absent — the snapshot-load short-circuit is skipped entirely
     * (already covered by {@link FindByIdTests});</li>
     * <li>at least one header present but the adapter returns a
     * {@code null} snapshot — the full body is still emitted (no 304
     * short-circuit when the snapshot cannot be loaded);</li>
     * <li>at least one header present, snapshot loaded, and the
     * overridden {@link MvcControllerFindById#buildFreshnessPredicate}
     * returns a predicate that says "cache is fresh" — the controller
     * delegates to the overridden
     * {@link MvcControllerFindById#buildNotModifiedResponse} to emit
     * the {@code 304 Not Modified} response.</li>
     * </ul>
     * Would regress if the conditional branch is removed, the
     * predicate/snapshot-handler hooks lose their override path, or
     * the 304 short-circuit is reordered with the body emission.
     */
    @Nested
    class ConditionalRequestTests {

        @Test
        void shouldEmitBodyWhenHeadersPresentButSnapshotIsNull() {

            // Arrange
            final ResponseEntity<?> body = ResponseEntity.ok(FOUND_BODY);
            final StubController controller = new StubController(body, null);

            // Act
            final ResponseEntity<?> result = controller.findById(TEST_ID, IF_NONE_MATCH_TAG_SEVEN, null);

            // Assert
            assertThat(result).isSameAs(body);
        }

        @Test
        void shouldInvokeBuildFreshnessPredicateWithSuppliedHeadersWhenSnapshotPresent() {

            // Arrange
            final RecordingFreshnessStubController controller = new RecordingFreshnessStubController(
                ResponseEntity.ok(FOUND_BODY), VersionSnapshot.EMPTY, snapshot -> true);

            // Act
            controller.findById(TEST_ID, IF_NONE_MATCH_TAG_SEVEN, IF_MODIFIED_SINCE_DATE);

            // Assert
            assertThat(controller.getLastIfNoneMatch()).isEqualTo(IF_NONE_MATCH_TAG_SEVEN);
            assertThat(controller.getLastIfModifiedSince()).isEqualTo(IF_MODIFIED_SINCE_DATE);
        }

        @Test
        void shouldEmitNotModifiedFromOverrideWhenPredicateRejectsFreshness() {

            // Arrange
            final ResponseEntity<Void> notModified = ResponseEntity.status(HttpStatus.NOT_MODIFIED).build();
            final RecordingFreshnessStubController controller = new RecordingFreshnessStubController(
                ResponseEntity.ok(FOUND_BODY), VersionSnapshot.EMPTY, snapshot -> false, notModified);

            // Act
            final ResponseEntity<?> result = controller.findById(TEST_ID, IF_NONE_MATCH_TAG_SEVEN, null);

            // Assert
            assertThat(result).isSameAs(notModified);
            assertThat(controller.getNotModifiedSnapshotArg()).isSameAs(VersionSnapshot.EMPTY);
        }
    }

    /**
     * Stub controller for testing the default method. Non-{@code final}
     * so the recording-freshness variant can override the predicate
     * and not-modified-response hooks.
     */
    private static class StubController implements MvcControllerFindById<Integer, Integer, TestIdentifiable<Integer>> {

        /** The response to return from the underlying adapter. */
        private final ResponseEntity<?> response;

        /** The snapshot returned by the stub adapter, or {@code null} when the snapshot port is not wired. */
        @Nullable
        private final VersionSnapshot snapshot;

        StubController(final ResponseEntity<?> response) {

            this(response, null);
        }

        StubController(final ResponseEntity<?> response, @Nullable final VersionSnapshot snapshot) {

            this.response = response;
            this.snapshot = snapshot;
        }

        @Override
        public
            InputAdapterFindById<Integer, Integer, TestIdentifiable<Integer>, ResponseEntity<?>>
            getInputAdapterFindById() {

            return new StubInputAdapterFindById(response, snapshot);
        }
    }

    /**
     * Stub controller that records the inbound conditional-request
     * headers and can short-circuit with a caller-supplied
     * {@code 304 Not Modified} response.
     */
    private static final class RecordingFreshnessStubController extends StubController {

        /** The freshness predicate returned by the overridden hook. */
        private final Predicate<VersionSnapshot> predicate;

        /** The {@code 304} response returned by the overridden hook. */
        @Nullable
        private final ResponseEntity<Void> notModified;

        /** Slot capturing the inbound {@code If-None-Match} header. */
        private final AtomicReference<@Nullable String> ifNoneMatch = new AtomicReference<>();

        /** Slot capturing the inbound {@code If-Modified-Since} header. */
        private final AtomicReference<@Nullable String> ifModifiedSince = new AtomicReference<>();

        /** Slot capturing the snapshot passed to {@code buildNotModifiedResponse}. */
        private final AtomicReference<@Nullable VersionSnapshot> notModifiedSnapshot = new AtomicReference<>();

        RecordingFreshnessStubController(
            final ResponseEntity<?> response, final VersionSnapshot snapshot,
            final Predicate<VersionSnapshot> predicate) {

            this(response, snapshot, predicate, null);
        }

        RecordingFreshnessStubController(
            final ResponseEntity<?> response, final VersionSnapshot snapshot,
            final Predicate<VersionSnapshot> predicate, @Nullable final ResponseEntity<Void> notModified) {

            super(response, snapshot);
            this.predicate = predicate;
            this.notModified = notModified;
        }

        @Nullable
        String getLastIfNoneMatch() {

            return ifNoneMatch.get();
        }

        @Nullable
        String getLastIfModifiedSince() {

            return ifModifiedSince.get();
        }

        @Nullable
        VersionSnapshot getNotModifiedSnapshotArg() {

            return notModifiedSnapshot.get();
        }

        @Override
        public Predicate<VersionSnapshot> buildFreshnessPredicate(
            @Nullable final String ifNoneMatchHeader, @Nullable final String ifModifiedSinceHeader) {

            ifNoneMatch.set(ifNoneMatchHeader);
            ifModifiedSince.set(ifModifiedSinceHeader);
            return predicate;
        }

        @Override
        public ResponseEntity<Void> buildNotModifiedResponse(final VersionSnapshot loaded) {

            notModifiedSnapshot.set(loaded);
            final ResponseEntity<Void> override = notModified;

            if (override == null) {

                return super.buildNotModifiedResponse(loaded);
            }
            return override;
        }
    }

    /**
     * Stub adapter that returns a fixed response and (optionally) a
     * fixed {@link VersionSnapshot} bypassing the
     * {@code OutputPortLoadVersionSnapshot} wiring of the
     * production default method.
     */
    private static final class StubInputAdapterFindById
        implements InputAdapterFindById<Integer, Integer, TestIdentifiable<Integer>, ResponseEntity<?>> {

        /** The response to return. */
        private final ResponseEntity<?> response;

        /** The snapshot to return, or {@code null} to mirror "no port wired". */
        @Nullable
        private final VersionSnapshot snapshot;

        StubInputAdapterFindById(final ResponseEntity<?> response, @Nullable final VersionSnapshot snapshot) {

            this.response = response;
            this.snapshot = snapshot;
        }

        @Override
        public InputPortFindById<Integer, TestIdentifiable<Integer>> getInputPortFindById() {

            return null;
        }

        @Override
        public Adaptable<Integer, Integer, ResponseEntity<?>> findByIdInputAdapters() {

            return null;
        }

        @Override
        public Adaptable<TestIdentifiable<Integer>, ResponseEntity<?>, ResponseEntity<?>> findByIdOutputAdapters() {

            return null;
        }

        @Override
        public ResponseEntity<?> findById(final Integer id) {

            return response;
        }

        @Override
        @Nullable
        public VersionSnapshot loadVersionSnapshot(final Integer id) {

            return snapshot;
        }
    }
}
