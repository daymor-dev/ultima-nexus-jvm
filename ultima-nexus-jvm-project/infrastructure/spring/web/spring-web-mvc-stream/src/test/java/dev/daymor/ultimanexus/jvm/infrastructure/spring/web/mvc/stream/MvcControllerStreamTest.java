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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.stream;

import java.util.concurrent.Flow;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import reactor.adapter.JdkFlowAdapter;
import reactor.core.publisher.Flux;
import reactor.test.StepVerifier;

import dev.daymor.ultimanexus.jvm.application.contract.changefeed.ChangeEvent;
import dev.daymor.ultimanexus.jvm.application.contract.changefeed.ChangeFeedPort;
import dev.daymor.ultimanexus.jvm.application.contract.changefeed.ChangeFeedRequest;
import dev.daymor.ultimanexus.jvm.application.contract.event.EventType;
import dev.daymor.ultimanexus.jvm.application.contract.security.EntityOwnershipContribution;
import dev.daymor.ultimanexus.jvm.application.contract.security.OwnershipPolicy;
import dev.daymor.ultimanexus.jvm.application.contract.security.OwnershipRegistry;
import dev.daymor.ultimanexus.jvm.application.contract.security.OwnershipResolver;
import dev.daymor.ultimanexus.jvm.application.contract.security.OwnershipScope;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link MvcControllerStream} verifying the change feed
 * is subscribed for the controller's entity type and each change is
 * rendered as a server-sent event carrying the id and lifecycle kind.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class MvcControllerStreamTest {

    /** A caller. */
    private static final String ALICE = "alice";

    /** The owner property. */
    private static final String OWNER = "owner";

    /** The entity type the stub controller streams. */
    private static final String ORDER = "Order";

    /** A sample entity id. */
    private static final String ID = "42";

    @Test
    void shouldSubscribeForTheControllersEntityType() {

        final RecordingPort port = new RecordingPort();
        final MvcControllerStream controller = controller(port);

        controller.stream().subscribe();

        assertThat(port.request).isNotNull().extracting(ChangeFeedRequest::entityType).isEqualTo(ORDER);
    }

    @Test
    void shouldRenderEachChangeToServerSentEventCarryingIdAndKind() {

        final ChangeEvent change = ChangeEvent.of(ORDER, ID, EventType.UPDATED);
        final MvcControllerStream controller = controller(request -> single(change));

        StepVerifier.create(controller.stream()).assertNext(sse -> {

            assertThat(sse.id()).isEqualTo(ID);
            assertThat(sse.event()).isEqualTo("updated");
            assertThat(sse.data()).isEqualTo(change);
        }).verifyComplete();
    }

    @Test
    void shouldNarrowOwnedFeedToTheScopeTheCallerResolves() {

        final RecordingPort port = new RecordingPort();
        final OwnershipScope alice = OwnershipScope.ownedOnly(ALICE);

        owned(port, policy -> alice).stream().subscribe();

        assertThat(port.request).isNotNull().extracting(ChangeFeedRequest::ownership).isEqualTo(alice);
    }

    @Test
    void shouldCloseAnOwnedEntitysFeedWhenNoResolverIsAvailable() {

        final RecordingPort port = new RecordingPort();

        owned(port, null).stream().subscribe();

        assertThat(port.request).isNotNull()
            .extracting(ChangeFeedRequest::ownership)
            .isEqualTo(OwnershipScope.closed());
    }

    @Test
    void shouldLeaveAnEntityThatDeclaresNoOwnerUnnarrowed() {

        final RecordingPort port = new RecordingPort();
        final MvcControllerStream controller = new MvcControllerStream() {

            @Override
            public ChangeFeedPort getChangeFeedPort() {

                return port;
            }

            @Override
            public String streamEntityType() {

                return ORDER;
            }

            @Override
            public OwnershipRegistry ownershipRegistry() {

                return OwnershipRegistry.empty();
            }
        };

        controller.stream().subscribe();

        assertThat(port.request).isNotNull().extracting(ChangeFeedRequest::ownership).isNull();
    }

    private static MvcControllerStream owned(final ChangeFeedPort port, final @Nullable OwnershipResolver resolver) {

        final OwnershipRegistry registry = OwnershipRegistry.of(java.util.List.of(new EntityOwnershipContribution() {

            @Override
            public String entityName() {

                return ORDER;
            }

            @Override
            public OwnershipPolicy policy() {

                return OwnershipPolicy.direct(OWNER, OWNER, java.util.List.of(), true, "");
            }
        }));

        return new MvcControllerStream() {

            @Override
            public ChangeFeedPort getChangeFeedPort() {

                return port;
            }

            @Override
            public String streamEntityType() {

                return ORDER;
            }

            @Override
            public OwnershipRegistry ownershipRegistry() {

                return registry;
            }

            @Override
            public @Nullable OwnershipResolver ownershipResolver() {

                return resolver;
            }
        };
    }

    private static MvcControllerStream controller(final ChangeFeedPort port) {

        return new MvcControllerStream() {

            @Override
            public ChangeFeedPort getChangeFeedPort() {

                return port;
            }

            @Override
            public String streamEntityType() {

                return ORDER;
            }
        };
    }

    private static Flow.Publisher<ChangeEvent> single(final ChangeEvent change) {

        return JdkFlowAdapter.publisherToFlowPublisher(Flux.just(change));
    }

    /**
     * A change-feed port recording the request it was subscribed with
     * and delivering nothing.
     *
     * @author Malcolm Rozé
     * @since  0.9.0
     */
    private static final class RecordingPort implements ChangeFeedPort {

        /** The last request the port was subscribed with, or {@code null} before any subscribe. */
        @Nullable
        private ChangeFeedRequest request;

        @Override
        public Flow.Publisher<ChangeEvent> subscribe(final ChangeFeedRequest changeFeedRequest) {

            this.request = changeFeedRequest;
            return JdkFlowAdapter.publisherToFlowPublisher(Flux.empty());
        }
    }
}
