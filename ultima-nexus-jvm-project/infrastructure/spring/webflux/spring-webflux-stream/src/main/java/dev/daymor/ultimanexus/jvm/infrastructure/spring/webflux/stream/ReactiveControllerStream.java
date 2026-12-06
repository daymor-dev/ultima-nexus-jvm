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

import java.util.Optional;

import org.jspecify.annotations.Nullable;
import org.springframework.http.MediaType;
import org.springframework.http.codec.ServerSentEvent;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.changefeed.ChangeFeedPort;
import dev.daymor.ultimanexus.jvm.application.contract.changefeed.ChangeFeedRequest;
import dev.daymor.ultimanexus.jvm.application.contract.security.OwnershipPolicy;
import dev.daymor.ultimanexus.jvm.application.contract.security.OwnershipRegistry;
import dev.daymor.ultimanexus.jvm.application.contract.security.OwnershipScope;
import dev.daymor.ultimanexus.jvm.application.contract.tenancy.TenantContext;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.security.reactive.ReactiveScopeResolver;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.stream.StreamEvents;

/**
 * Spring WebFlux controller interface serving an entity's live change
 * feed as a Server-Sent Events stream.
 *
 * <p>
 * The reactive counterpart of the servlet stream base: the wire format is
 * identical (both render through {@link StreamEvents}), but the caller's
 * ownership scope is resolved from the Reactor context inside the returned
 * {@link Flux}, because a reactive request has no thread-bound security
 * context. An entity declaring {@code @OwnedBy} is narrowed to the rows
 * the caller may read, exactly as its REST list is; an owned entity with
 * no scope resolver gets a closed feed.
 * </p>
 *
 * {@snippet :
 * @RestController
 * @RequestMapping("/api/parcels")
 * public class ParcelStreamController implements ReactiveControllerStream {
 *
 *     @Override
 *     public ChangeFeedPort getChangeFeedPort() {
 *
 *         return changeFeedPort;
 *     }
 *
 *     @Override
 *     public String streamEntityType() {
 *
 *         return "Parcel";
 *     }
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    ChangeFeedPort
 * @see    StreamEvents
 * @since  0.9.0
 */
public interface ReactiveControllerStream {

    /**
     * Returns the change-feed port the stream subscribes to.
     *
     * @return the change-feed port.
     */
    ChangeFeedPort getChangeFeedPort();

    /**
     * Returns the simple name of the entity whose changes this controller
     * streams.
     *
     * @return the entity simple name.
     */
    String streamEntityType();

    /**
     * Returns the current-tenant seam scoping the stream, or {@code null}
     * in a single-tenant application.
     *
     * @return the tenant context, or {@code null}.
     */
    @Nullable
    default TenantContext tenantContext() {

        return null;
    }

    /**
     * Returns the declared ownership of every entity, or {@code null} when
     * the application declares none.
     *
     * @return the ownership registry, or {@code null}.
     */
    @Nullable
    default OwnershipRegistry ownershipRegistry() {

        return null;
    }

    /**
     * Returns the resolver turning the calling principal into the rows it
     * may read, or {@code null} when none is available.
     *
     * @return the reactive scope resolver, or {@code null}.
     */
    @Nullable
    default ReactiveScopeResolver ownershipScopeResolver() {

        return null;
    }

    /**
     * Streams the entity's committed changes as Server-Sent Events,
     * resuming after the sequence the client's {@code Last-Event-ID} names.
     *
     * @param  lastEventId the {@code Last-Event-ID} header a reconnecting
     *                     client sends, or {@code null} on a first
     *                     connection.
     * @return             a {@link Flux} of the change events as
     *                     server-sent events.
     */
    @GetMapping(path = "/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    default Flux<ServerSentEvent<Object>> stream(
        @RequestHeader(name = "Last-Event-ID", required = false) final @Nullable String lastEventId) {

        final ChangeFeedRequest request = ChangeFeedRequest.ofType(streamEntityType(), currentTenant());

        return requestFor(request).flatMapMany(scoped -> StreamEvents.serve(getChangeFeedPort(), scoped, lastEventId));
    }

    /**
     * Streams the entity's committed changes from now on, as a first
     * connection would.
     *
     * @return a {@link Flux} of the change events as server-sent events.
     */
    default Flux<ServerSentEvent<Object>> stream() {

        return stream(null);
    }

    private Mono<ChangeFeedRequest> requestFor(final ChangeFeedRequest request) {

        final Optional<OwnershipPolicy> policy = ownedPolicy();

        if (policy.isEmpty()) {

            return Mono.just(request);
        }
        final ReactiveScopeResolver resolver = ownershipScopeResolver();

        if (resolver == null) {

            return Mono.just(request.withOwnership(OwnershipScope.closed()));
        }
        return resolver.scopeFor(policy.get()).map(request::withOwnership);
    }

    private Optional<OwnershipPolicy> ownedPolicy() {

        final OwnershipRegistry registry = ownershipRegistry();

        if (registry == null) {

            return Optional.empty();
        }
        return registry.policyFor(streamEntityType());
    }

    @Nullable
    private String currentTenant() {

        final TenantContext context = tenantContext();

        if (context == null) {

            return null;
        }
        return context.getCurrentTenant().map(String::valueOf).orElse(null);
    }
}
