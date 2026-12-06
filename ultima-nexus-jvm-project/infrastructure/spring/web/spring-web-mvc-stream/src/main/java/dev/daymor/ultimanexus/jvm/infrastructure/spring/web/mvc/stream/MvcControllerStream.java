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

import java.util.List;
import java.util.Optional;
import java.util.function.Supplier;

import org.jspecify.annotations.Nullable;
import org.springframework.http.MediaType;
import org.springframework.http.codec.ServerSentEvent;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import reactor.core.publisher.Flux;

import dev.daymor.ultimanexus.jvm.application.contract.changefeed.ChangeFeedPort;
import dev.daymor.ultimanexus.jvm.application.contract.changefeed.ChangeFeedRequest;
import dev.daymor.ultimanexus.jvm.application.contract.security.OwnershipPolicy;
import dev.daymor.ultimanexus.jvm.application.contract.security.OwnershipRegistry;
import dev.daymor.ultimanexus.jvm.application.contract.security.OwnershipResolver;
import dev.daymor.ultimanexus.jvm.application.contract.security.OwnershipScope;
import dev.daymor.ultimanexus.jvm.application.contract.tenancy.TenantContext;

/**
 * Spring web controller interface serving an entity's live change feed
 * as a Server-Sent Events stream.
 *
 * <p>
 * Implement this interface in a {@code @RestController} to expose a
 * {@code GET /stream} endpoint that subscribes to the neutral
 * {@link ChangeFeedPort} and streams a {@link ServerSentEvent} for every
 * committed change to the entity. A {@code Flux<ServerSentEvent>} return
 * with the {@code text/event-stream} content type is rendered by Spring
 * on both the servlet and the reactive stack, so a single base serves an
 * MVC and a WebFlux application alike. Each event carries the entity id
 * as its SSE id (so a reconnecting client resumes with
 * {@code Last-Event-ID}) and the lifecycle kind as its SSE event name (so
 * a client can listen for {@code created} / {@code updated} /
 * {@code deleted} selectively).
 * </p>
 *
 * <p>
 * The feed is scoped to the caller's tenant: {@link #tenantContext()}
 * supplies the current tenant so a multi-tenant deployment streams only
 * that tenant's changes. Path-level authorization is enforced ahead of
 * the handler by the framework's security filter chain, exactly as for
 * the entity's REST reads.
 * </p>
 *
 * {@snippet :
 * @RestController
 * @RequestMapping("/api/orders")
 * public class OrderController implements MvcControllerStream {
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
 *         return "Order";
 *     }
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    ChangeFeedPort
 * @see    ServerSentEvent
 * @since  0.9.0
 */
public interface MvcControllerStream {

    /**
     * Returns the change-feed port the stream subscribes to.
     *
     * @return the change-feed port.
     */
    ChangeFeedPort getChangeFeedPort();

    /**
     * Returns the simple name of the entity whose changes this
     * controller streams.
     *
     * @return the entity simple name.
     */
    String streamEntityType();

    /**
     * Returns the current-tenant seam scoping the stream, or
     * {@code null} in a single-tenant application.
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
     * @return the ownership resolver, or {@code null}.
     */
    @Nullable
    default OwnershipResolver ownershipResolver() {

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
        final Optional<OwnershipPolicy> policy = ownedPolicy();
        final ChangeFeedRequest scoped = policy.map(declared -> scopedRequest(request, declared)).orElse(request);

        return StreamEvents.serve(getChangeFeedPort(), scoped, lastEventId);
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

    private Optional<OwnershipPolicy> ownedPolicy() {

        final OwnershipRegistry registry = ownershipRegistry();

        if (registry == null) {

            return Optional.empty();
        }
        return registry.policyFor(streamEntityType());
    }

    // A subscription outlives the request that opened it, so the rows other subjects granted the subscriber are
    // asked again for every change: a grant revoked while the stream is open stops delivering at once.
    private ChangeFeedRequest scopedRequest(final ChangeFeedRequest request, final OwnershipPolicy policy) {

        final OwnershipScope scope = scopeOf(policy);
        final ChangeFeedRequest owned = request.withOwnership(scope);
        final OwnershipResolver resolver = ownershipResolver();

        if (resolver == null) {

            return owned;
        }
        final Supplier<List<Object>> refresh = resolver.grantRefresh(policy, scope);

        if (refresh == null) {

            return owned;
        }
        return owned.withGrantRefresh(refresh);
    }

    private OwnershipScope scopeOf(final OwnershipPolicy policy) {

        final OwnershipResolver resolver = ownershipResolver();

        if (resolver == null) {

            return OwnershipScope.closed();
        }
        return resolver.resolve(policy);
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
