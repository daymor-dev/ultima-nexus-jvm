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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.webflux.stream;

import java.util.List;
import java.util.concurrent.Flow;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import reactor.adapter.JdkFlowAdapter;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

import dev.daymor.ultimanexus.jvm.application.contract.changefeed.ChangeEvent;
import dev.daymor.ultimanexus.jvm.application.contract.changefeed.ChangeFeedPort;
import dev.daymor.ultimanexus.jvm.application.contract.changefeed.ChangeFeedRequest;
import dev.daymor.ultimanexus.jvm.application.contract.event.EventType;
import dev.daymor.ultimanexus.jvm.application.contract.security.EntityOwnershipContribution;
import dev.daymor.ultimanexus.jvm.application.contract.security.OwnershipPolicy;
import dev.daymor.ultimanexus.jvm.application.contract.security.OwnershipRegistry;
import dev.daymor.ultimanexus.jvm.application.contract.security.OwnershipScope;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.security.reactive.ReactiveScopeResolver;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link ReactiveControllerStream} verifying that the caller's
 * ownership scope is resolved inside the returned stream and that a change
 * is rendered exactly as the servlet base renders it.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ReactiveControllerStreamTest {

    /** A caller. */
    private static final String ALICE = "alice";

    /** The owner property. */
    private static final String OWNER = "owner";

    /** The entity type the stub controller streams. */
    private static final String PARCEL = "Parcel";

    @Test
    void shouldNarrowAnOwnedEntitysFeedToTheScopeResolvedFromTheCaller() {

        final RecordingPort port = new RecordingPort();
        final OwnershipScope alice = OwnershipScope.ownedOnly(ALICE);

        StepVerifier.create(owned(port, policy -> Mono.just(alice)).stream()).verifyComplete();

        assertThat(port.request).isNotNull().extracting(ChangeFeedRequest::ownership).isEqualTo(alice);
    }

    @Test
    void shouldNotResolveTheScopeUntilTheStreamIsSubscribed() {

        final RecordingPort port = new RecordingPort();

        final Flux<?> stream = owned(port, policy -> Mono.just(OwnershipScope.ownedOnly(ALICE))).stream();

        assertThat(port.request).isNull();
        StepVerifier.create(stream).verifyComplete();
        assertThat(port.request).isNotNull();
    }

    @Test
    void shouldCloseAnOwnedEntitysFeedWhenNoResolverIsAvailable() {

        final RecordingPort port = new RecordingPort();

        StepVerifier.create(owned(port, null).stream()).verifyComplete();

        assertThat(port.request).isNotNull()
            .extracting(ChangeFeedRequest::ownership)
            .isEqualTo(OwnershipScope.closed());
    }

    @Test
    void shouldRenderEachChangeToServerSentEventCarryingIdAndKind() {

        final ChangeEvent change = ChangeEvent.of(PARCEL, "42", EventType.UPDATED);
        final ReactiveControllerStream controller
            = controller(request -> JdkFlowAdapter.publisherToFlowPublisher(Flux.just(change)));

        StepVerifier.create(controller.stream()).assertNext(sse -> {

            assertThat(sse.id()).isEqualTo("42");
            assertThat(sse.event()).isEqualTo("updated");
            assertThat(sse.data()).isEqualTo(change);
        }).verifyComplete();
    }

    private static ReactiveControllerStream controller(final ChangeFeedPort port) {

        return new ReactiveControllerStream() {

            @Override
            public ChangeFeedPort getChangeFeedPort() {

                return port;
            }

            @Override
            public String streamEntityType() {

                return PARCEL;
            }
        };
    }

    private static
        ReactiveControllerStream owned(final ChangeFeedPort port, final @Nullable ReactiveScopeResolver resolver) {

        final OwnershipRegistry registry = OwnershipRegistry.of(List.of(new EntityOwnershipContribution() {

            @Override
            public String entityName() {

                return PARCEL;
            }

            @Override
            public OwnershipPolicy policy() {

                return OwnershipPolicy.direct(OWNER, OWNER, List.of(), true, "");
            }
        }));

        return new ReactiveControllerStream() {

            @Override
            public ChangeFeedPort getChangeFeedPort() {

                return port;
            }

            @Override
            public String streamEntityType() {

                return PARCEL;
            }

            @Override
            public OwnershipRegistry ownershipRegistry() {

                return registry;
            }

            @Override
            public @Nullable ReactiveScopeResolver ownershipScopeResolver() {

                return resolver;
            }
        };
    }

    /** A port recording the request it was subscribed with and delivering nothing. */
    private static final class RecordingPort implements ChangeFeedPort {

        /** The last request, or {@code null} before any subscribe. */
        @Nullable
        private ChangeFeedRequest request;

        @Override
        public Flow.Publisher<ChangeEvent> subscribe(final ChangeFeedRequest changeFeedRequest) {

            this.request = changeFeedRequest;
            return JdkFlowAdapter.publisherToFlowPublisher(Flux.empty());
        }
    }
}
