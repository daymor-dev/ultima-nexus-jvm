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

import java.io.Serializable;
import java.util.function.Predicate;

import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;

import dev.daymor.ultimanexus.jvm.adapter.input.readable.InputAdapterFindById;
import dev.daymor.ultimanexus.jvm.application.contract.readable.VersionSnapshot;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.adapter.ConditionalRequestSupport;

/**
 * Spring MVC controller interface for finding an entity by its
 * identifier.
 *
 * <p>
 * Implement this interface in a {@code @RestController} to expose a
 * {@code GET /{id}} endpoint that delegates to an
 * {@link InputAdapterFindById} for entity retrieval.
 * </p>
 *
 * {@snippet :
 * @RestController
 * @RequestMapping("/api/items")
 * public class MyController implements MvcControllerFindById<UUID, Long, Item> {
 *
 *     private final InputAdapterFindById<UUID, Long, Item, ResponseEntity<?>> adapter;
 *
 *     @Override
 *     public InputAdapterFindById<UUID, Long, Item, ResponseEntity<?>> getInputAdapterFindById() {
 *
 *         return adapter;
 *     }
 * }
 * }
 *
 * @param  <I>         The ID of type Comparable and Serializable.
 * @param  <I_ADAPTED> The adapted ID of type Comparable and Serializable.
 * @param  <M>         The {@link Identifiable} model.
 * @author             Malcolm Rozé
 * @since              0.9.0
 */
public interface MvcControllerFindById<I extends Comparable<? super I> & Serializable,
    I_ADAPTED extends Comparable<? super I_ADAPTED> & Serializable, M extends Identifiable<I_ADAPTED>> {

    /**
     * Returns the input adapter to find by ID.
     *
     * @return The input adapter to find by ID.
     */
    InputAdapterFindById<I, I_ADAPTED, M, ResponseEntity<?>> getInputAdapterFindById();

    /**
     * Builds the conditional-request freshness predicate from inbound
     * {@code If-None-Match} / {@code If-Modified-Since} headers. The
     * default implementation returns an always-{@code true} predicate
     * (treat the cache as always stale, send the body); controllers
     * for entities that want RFC 7232 conditional reads override this
     * hook to compare the inbound bound to the loaded entity's
     * {@code @Version} or last-modified timestamp.
     *
     * <p>
     * Returning {@code true} from the predicate means the resource
     * is fresh (send the body); returning {@code false} means the
     * cache is fresh (the controller emits {@code 304 Not Modified}).
     * </p>
     *
     * @param  ifNoneMatch     The raw {@code If-None-Match} header
     *                         value, or {@code null} when absent.
     * @param  ifModifiedSince The raw {@code If-Modified-Since}
     *                         header value, or {@code null} when
     *                         absent.
     * @return                 A predicate evaluated against the
     *                         loaded resource's freshness snapshot.
     */
    default Predicate<VersionSnapshot> buildFreshnessPredicate(
        @Nullable final String ifNoneMatch, @Nullable final String ifModifiedSince) {

        return snapshot -> true;
    }

    /**
     * Builds the {@code 304 Not Modified} response for a freshness
     * miss, deriving {@code ETag} and {@code Last-Modified} headers
     * from the loaded entity. The default implementation returns a
     * 304 with no validators; controllers for entities that want RFC
     * 7232 conditional reads override this hook so the 304 still
     * carries the current resource's validators (clients use them to
     * resume cached navigation).
     *
     * @param  loaded The loaded resource's freshness snapshot.
     * @return        A {@code 304 Not Modified} response.
     */
    default ResponseEntity<Void> buildNotModifiedResponse(final VersionSnapshot loaded) {

        return ConditionalRequestSupport.notModified(null, null);
    }

    /**
     * Finds a model by ID.
     *
     * @param  id              The ID of the model to find.
     * @param  ifNoneMatch     The inbound {@code If-None-Match} header
     *                         (RFC 7232 §3.2) — may be absent.
     * @param  ifModifiedSince The inbound {@code If-Modified-Since}
     *                         header (RFC 7232 §3.3) — may be absent.
     * @return                 A {@link ResponseEntity} containing the
     *                         model, or {@code 304 Not Modified} when
     *                         the client's cached representation is
     *                         still fresh.
     */
    @GetMapping("/{id}")
    default ResponseEntity<?> findById(
        @PathVariable("id") final I id,
        @RequestHeader(value = HttpHeaders.IF_NONE_MATCH, required = false) @Nullable final String ifNoneMatch,
        @RequestHeader(value = HttpHeaders.IF_MODIFIED_SINCE, required = false)
        @Nullable final String ifModifiedSince) {

        if (ifNoneMatch == null && ifModifiedSince == null) {

            return getInputAdapterFindById().findById(id);
        }

        final VersionSnapshot loaded = getInputAdapterFindById().loadVersionSnapshot(id);

        if (loaded != null && !buildFreshnessPredicate(ifNoneMatch, ifModifiedSince).test(loaded)) {

            return buildNotModifiedResponse(loaded);
        }

        return getInputAdapterFindById().findById(id);
    }
}
