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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.link;

import java.io.Serializable;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;

import dev.daymor.ultimanexus.jvm.adapter.input.link.InputAdapterLink;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * Spring MVC controller interface for the link / unlink /
 * existsLink endpoints on a join entity.
 *
 * <p>
 * Implement this interface in a {@code @RestController} whose
 * {@code @RequestMapping} establishes the base URI of the form
 * {@code /owners/{id}/targets} (the owner-side {@code id} stays
 * a path variable supplied by the caller). The interface adds
 * the per-target endpoints:
 * </p>
 * <ul>
 * <li>{@code PUT /{targetId}} — link (idempotent),</li>
 * <li>{@code DELETE /{targetId}} — unlink,</li>
 * <li>{@code HEAD /{targetId}} — existsLink (returns 200 when
 * present, 404 otherwise).</li>
 * </ul>
 *
 * {@snippet :
 * @RestController
 * @RequestMapping("/api/companies/{id}/tags")
 * public class CompanyTagLinkController
 *     implements MvcControllerLink<UUID, CompanyEntity, TagEntity, CompanyTagEntity, CompanyTagId> {
 *
 *     private final CompanyTagInputAdapter adapter;
 *
 *     @Override
 *     public
 *         InputAdapterLink<LinkPathParams<UUID>, CompanyEntity, TagEntity, CompanyTagEntity, CompanyTagId,
 *             ResponseEntity<?>>
 *         getInputAdapterLink() {
 *
 *         return adapter;
 *     }
 * }
 * }
 *
 * @param  <I> The shared id type of owner and target.
 * @param  <O> The owner entity type.
 * @param  <T> The target entity type.
 * @param  <J> The join entity type, identifiable by {@code K}.
 * @param  <K> The composite-key type.
 * @author     Malcolm Rozé
 * @see        InputAdapterLink
 * @since      0.9.0
 */
public interface MvcControllerLink<I extends Comparable<? super I> & Serializable, O extends Identifiable<?>,
    T extends Identifiable<?>, J extends Identifiable<K>, K extends Comparable<? super K> & Serializable> {

    /**
     * Returns the input adapter that performs the link /
     * unlink / existsLink vocabulary.
     *
     * @return The input adapter; never {@code null}.
     */
    InputAdapterLink<LinkPathParams<I>, O, T, J, K, ResponseEntity<?>> getInputAdapterLink();

    /**
     * Idempotent link endpoint.
     *
     * @param  id       The owner identifier.
     * @param  targetId The target identifier.
     * @return          {@code 204 No Content} on success.
     */
    @PutMapping("/{targetId}")
    default ResponseEntity<?> link(@PathVariable("id") final I id, @PathVariable("targetId") final I targetId) {

        return getInputAdapterLink().link(new LinkPathParams<>(id, targetId));
    }

    /**
     * Idempotent unlink endpoint.
     *
     * @param  id       The owner identifier.
     * @param  targetId The target identifier.
     * @return          {@code 204 No Content} on success.
     */
    @DeleteMapping("/{targetId}")
    default ResponseEntity<?> unlink(@PathVariable("id") final I id, @PathVariable("targetId") final I targetId) {

        return getInputAdapterLink().unlink(new LinkPathParams<>(id, targetId));
    }

    /**
     * Existence-check endpoint. Returns 200 when the link is
     * present and 404 otherwise.
     *
     * @param  id       The owner identifier.
     * @param  targetId The target identifier.
     * @return          {@code 200 OK} or {@code 404 Not Found}.
     */
    @RequestMapping(method = RequestMethod.HEAD, value = "/{targetId}")
    default ResponseEntity<?> existsLink(@PathVariable("id") final I id, @PathVariable("targetId") final I targetId) {

        return getInputAdapterLink().existsLink(new LinkPathParams<>(id, targetId));
    }
}
