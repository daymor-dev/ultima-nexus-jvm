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

package dev.daymor.ultimanexus.jvm.adapter.input.link;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.adapter.Adaptable;
import dev.daymor.ultimanexus.jvm.adapter.AdaptableResult;
import dev.daymor.ultimanexus.jvm.application.contract.link.LinkRequest;
import dev.daymor.ultimanexus.jvm.domain.identifiable.testing.TestIdentifiable;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

/**
 * Unit tests for {@link InputAdapterLink}.
 *
 * <p>
 * Exercises the {@link Adaptable}-based composition that surrounds
 * each {@code link} / {@code unlink} / {@code existsLink} call:
 * happy paths verify that the inbound request flows through the
 * input pipeline, reaches the stub port, and the resulting signal
 * is rendered by the output pipeline; failure paths verify that
 * exceptions from any stage (input adapter, port, output adapter)
 * surface unchanged.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class InputAdapterLinkTest {

    /** Boom message used by failure paths. */
    private static final String BOOM = "boom";

    private static StubLinkAdapter createAdapter(final RecordingInputPortLink port) {

        return new StubLinkAdapter(port, Pipelines.defaults());
    }

    private static
        AdaptableResult<LinkRequest<TestIdentifiable<Integer>, TestIdentifiable<Integer>, String>, String>
        throwArgumentBoom(final LinkParams ignored) {

        throw new IllegalArgumentException(BOOM);
    }

    private static AdaptableResult<String, String> throwStateBoom(final Void ignored) {

        throw new IllegalStateException(BOOM);
    }

    @Nested
    class LinkTests {

        @Test
        void shouldRouteRequestThroughPipelinesAndCallPortWhenLinking() {

            // Arrange
            final RecordingInputPortLink port = new RecordingInputPortLink();
            final StubLinkAdapter adapter = createAdapter(port);

            // Act
            final String result = adapter.link(new LinkParams(Pipelines.OWNER_ID, Pipelines.TARGET_ID));

            // Assert
            assertThat(result).isEqualTo(Pipelines.NO_CONTENT);
            assertThat(port.linkedOwner()).isNotNull().extracting(TestIdentifiable::id).isEqualTo(Pipelines.OWNER_ID);
            assertThat(port.linkedTarget()).isNotNull().extracting(TestIdentifiable::id).isEqualTo(Pipelines.TARGET_ID);
        }

        @Test
        void shouldPropagateExceptionFromInputPortWhenLinking() {

            // Arrange
            final RecordingInputPortLink port = new RecordingInputPortLink();
            port.setLinkFault(new IllegalStateException(BOOM));
            final StubLinkAdapter adapter = createAdapter(port);
            final LinkParams request = new LinkParams(Pipelines.OWNER_ID, Pipelines.TARGET_ID);

            // Act / Assert
            assertThatExceptionOfType(IllegalStateException.class).isThrownBy(() -> adapter.link(request))
                .withMessage(BOOM);
            assertThat(port.linkedOwner()).isNull();
        }
    }

    @Nested
    class UnlinkTests {

        @Test
        void shouldRouteRequestThroughPipelinesAndCallPortWhenUnlinking() {

            // Arrange
            final RecordingInputPortLink port = new RecordingInputPortLink();
            final StubLinkAdapter adapter = createAdapter(port);

            // Act
            final String result = adapter.unlink(new LinkParams(Pipelines.OWNER_ID, Pipelines.TARGET_ID));

            // Assert
            assertThat(result).isEqualTo(Pipelines.NO_CONTENT);
            assertThat(port.unlinkedKey()).isEqualTo(Pipelines.KEY);
        }
    }

    @Nested
    class ExistsLinkTests {

        @Test
        void shouldRenderTrueWhenPortReportsLinkExists() {

            // Arrange
            final RecordingInputPortLink port = new RecordingInputPortLink();
            port.setExistsAnswer(true);
            final StubLinkAdapter adapter = createAdapter(port);

            // Act
            final String result = adapter.existsLink(new LinkParams(Pipelines.OWNER_ID, Pipelines.TARGET_ID));

            // Assert
            assertThat(result).isEqualTo(Pipelines.EXISTS_TRUE);
            assertThat(port.existsKey()).isEqualTo(Pipelines.KEY);
        }

        @Test
        void shouldRenderFalseWhenPortReportsLinkAbsent() {

            // Arrange
            final RecordingInputPortLink port = new RecordingInputPortLink();
            port.setExistsAnswer(false);
            final StubLinkAdapter adapter = createAdapter(port);

            // Act
            final String result = adapter.existsLink(new LinkParams(Pipelines.OWNER_ID, Pipelines.TARGET_ID));

            // Assert
            assertThat(result).isEqualTo(Pipelines.EXISTS_FALSE);
            assertThat(port.existsKey()).isEqualTo(Pipelines.KEY);
        }
    }

    @Nested
    class PipelineFailureTests {

        @Test
        void shouldPropagateExceptionFromInputAdapterStage() {

            // Arrange
            final RecordingInputPortLink port = new RecordingInputPortLink();
            final Pipelines pipelines = Pipelines.defaults().withLinkInput(InputAdapterLinkTest::throwArgumentBoom);
            final StubLinkAdapter adapter = new StubLinkAdapter(port, pipelines);
            final LinkParams request = new LinkParams(Pipelines.OWNER_ID, Pipelines.TARGET_ID);

            // Act / Assert
            assertThatExceptionOfType(IllegalArgumentException.class).isThrownBy(() -> adapter.link(request))
                .withMessage(BOOM);
            assertThat(port.linkedOwner()).isNull();
        }

        @Test
        void shouldPropagateExceptionFromOutputAdapterStage() {

            // Arrange
            final RecordingInputPortLink port = new RecordingInputPortLink();
            final Pipelines pipelines = Pipelines.defaults().withLinkOutput(InputAdapterLinkTest::throwStateBoom);
            final StubLinkAdapter adapter = new StubLinkAdapter(port, pipelines);
            final LinkParams request = new LinkParams(Pipelines.OWNER_ID, Pipelines.TARGET_ID);

            // Act / Assert
            assertThatExceptionOfType(IllegalStateException.class).isThrownBy(() -> adapter.link(request))
                .withMessage(BOOM);
            assertThat(port.linkedOwner()).isNotNull();
        }
    }

    @Nested
    class PerformDelegationTests {

        @Test
        void shouldDelegatePerformLinkToInputPortAndReturnNull() {

            // Arrange
            final RecordingInputPortLink port = new RecordingInputPortLink();
            final StubLinkAdapter adapter = createAdapter(port);
            final TestIdentifiable<Integer> owner = new TestIdentifiable<>(Pipelines.OWNER_ID);
            final TestIdentifiable<Integer> target = new TestIdentifiable<>(Pipelines.TARGET_ID);

            // Act
            final Void result = adapter.performLink(new LinkRequest<>(owner, target, Pipelines.KEY));

            // Assert
            assertThat(result).isNull();
            assertThat(port.linkedOwner()).isEqualTo(owner);
            assertThat(port.linkedTarget()).isEqualTo(target);
        }

        @Test
        void shouldDelegatePerformUnlinkToInputPortAndReturnNull() {

            // Arrange
            final RecordingInputPortLink port = new RecordingInputPortLink();
            final StubLinkAdapter adapter = createAdapter(port);

            // Act
            final Void result = adapter.performUnlink(Pipelines.KEY);

            // Assert
            assertThat(result).isNull();
            assertThat(port.unlinkedKey()).isEqualTo(Pipelines.KEY);
        }

        @Test
        void shouldReturnPortAnswerWhenPerformExistsLinkCalled() {

            // Arrange
            final RecordingInputPortLink port = new RecordingInputPortLink();
            port.setExistsAnswer(true);
            final StubLinkAdapter adapter = createAdapter(port);

            // Act
            final Boolean result = adapter.performExistsLink(Pipelines.KEY);

            // Assert
            assertThat(result).isTrue();
            assertThat(port.existsKey()).isEqualTo(Pipelines.KEY);
        }
    }
}
