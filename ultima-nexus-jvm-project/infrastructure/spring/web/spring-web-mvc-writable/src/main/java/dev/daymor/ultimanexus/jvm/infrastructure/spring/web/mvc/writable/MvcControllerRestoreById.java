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

import java.io.Serializable;
import java.util.function.Predicate;

import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;

import dev.daymor.ultimanexus.jvm.adapter.input.writable.InputAdapterRestoreById;
import dev.daymor.ultimanexus.jvm.application.contract.readable.VersionSnapshot;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * Spring MVC controller interface for restoring a soft-deleted entity by
 * its identifier.
 *
 * <p>
 * Implement this interface in a {@code @RestController} to expose a
 * {@code POST /{id}/restore} endpoint that delegates to an
 * {@link InputAdapterRestoreById}, the inverse of
 * {@link MvcControllerDeleteById}. Restore is a {@code POST} rather than
 * a {@code DELETE} because it is a non-idempotent state transition that
 * acts on a sub-resource of the entity ({@code /{id}/restore}).
 * </p>
 *
 * {@snippet :
 * @RestController
 * @RequestMapping("/api/drafts")
 * public class MyController implements MvcControllerRestoreById<UUID, UUID, Dto, Draft> {
 *
 *     private final InputAdapterRestoreById<UUID, UUID, Draft, ResponseEntity<?>> adapter;
 *
 *     @Override
 *     public InputAdapterRestoreById<UUID, UUID, Draft, ResponseEntity<?>> getInputAdapterRestoreById() {
 *
 *         return adapter;
 *     }
 * }
 * }
 *
 * @param  <I>         The ID of type Comparable and Serializable.
 * @param  <I_ADAPTED> The adapted ID of type Comparable and Serializable.
 * @param  <IN>        The input type.
 * @param  <M>         The {@link Identifiable} model.
 * @author             Malcolm Rozé
 * @see                MvcControllerDeleteById
 * @since              0.9.0
 */
public interface MvcControllerRestoreById<I extends Comparable<? super I> & Serializable,
    I_ADAPTED extends Comparable<? super I_ADAPTED> & Serializable, IN, M extends Identifiable<I_ADAPTED>> {

    /**
     * Returns the input adapter to restore by ID.
     *
     * @return The input adapter to restore by ID.
     */
    InputAdapterRestoreById<I, I_ADAPTED, M, ResponseEntity<?>> getInputAdapterRestoreById();

    /**
     * Builds the conditional-request precondition predicate from inbound
     * {@code If-Match} / {@code If-Unmodified-Since} headers. The default
     * implementation returns an always-{@code true} predicate;
     * controllers for entities that want RFC 7232 conditional restores
     * override this hook to compare the loaded entity's {@code @Version}
     * or last-modified timestamp against the supplied bounds.
     *
     * @param  ifMatch           The raw {@code If-Match} header value, or
     *                           {@code null} when absent.
     * @param  ifUnmodifiedSince The raw {@code If-Unmodified-Since} header
     *                           value, or {@code null} when absent.
     * @return                   A predicate evaluated against the loaded
     *                           entity inside the same transaction as the
     *                           restore.
     */
    default Predicate<VersionSnapshot> buildRestorePrecondition(
        @Nullable final String ifMatch, @Nullable final String ifUnmodifiedSince) {

        return model -> true;
    }

    /**
     * Restores a soft-deleted model by ID.
     *
     * @param  id                The ID of the model to restore.
     * @param  ifMatch           The inbound {@code If-Match} header
     *                           (RFC 7232 §3.1) — may be absent.
     * @param  ifUnmodifiedSince The inbound {@code If-Unmodified-Since}
     *                           header (RFC 7232 §3.4) — may be absent.
     * @return                   A {@link ResponseEntity} containing the
     *                           result of the restore.
     */
    @PostMapping("/{id}/restore")
    default ResponseEntity<?> restoreById(
        @PathVariable("id") final I id,
        @RequestHeader(value = HttpHeaders.IF_MATCH, required = false) @Nullable final String ifMatch,
        @RequestHeader(value = HttpHeaders.IF_UNMODIFIED_SINCE, required = false)
        @Nullable final String ifUnmodifiedSince) {

        return getInputAdapterRestoreById().restoreById(id, buildRestorePrecondition(ifMatch, ifUnmodifiedSince));
    }
}
