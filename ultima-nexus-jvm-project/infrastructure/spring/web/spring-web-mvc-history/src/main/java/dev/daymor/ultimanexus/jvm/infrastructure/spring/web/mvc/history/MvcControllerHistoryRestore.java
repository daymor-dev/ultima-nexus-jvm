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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.history;

import java.io.Serializable;
import java.util.Optional;
import java.util.Set;

import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;

import dev.daymor.ultimanexus.jvm.application.contract.history.HistoryRecord;
import dev.daymor.ultimanexus.jvm.application.contract.history.HistoryReplay;
import dev.daymor.ultimanexus.jvm.application.contract.history.HistoryStrategy;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.history.HistoryRestoreRequests;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.readable.MvcControllerFindById;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.writable.MvcControllerUpdateById;

/**
 * Spring web controller interface restoring an entity to one of its recorded revisions.
 *
 * <p>
 * Implement it beside {@link MvcControllerHistory} to expose {@code POST /{id}/history/{revision}/restore}. A restore
 * is an ordinary replace of the entity: the entity is read as the caller sees it, the fields the revision recorded are
 * put back, and the result goes through the entity's own replace — the same ownership check, version precondition
 * ({@code If-Match}, {@code If-Unmodified-Since}), field restrictions and validation as a {@code PUT}, recorded as a
 * new revision. Nothing in the trail is rewritten. The answer is the replace's answer: the restored entity, or
 * {@code 404} when the entity or the revision does not exist, {@code 412} when the precondition fails, and a refusal
 * when the revision records a delete or its values are no longer valid.
 * </p>
 *
 * <p>
 * Who may restore is decided ahead of the handler by the security filter chain: a caller needs the entity's write
 * roles and may read its trail.
 * </p>
 *
 * {@snippet :
 * @RestController
 * @RequestMapping("/orders")
 * public class OrderHistoryController implements MvcControllerHistoryRestore<UUID, OrderRequest> {
 *
 *     @Override
 *     public UUID restoreIdentifier(final String id) {
 *
 *         return UUID.fromString(id);
 *     }
 * }
 * }
 *
 * @param  <I>  the entity's identifier type.
 * @param  <IN> the entity's replace request type.
 * @author      Malcolm Rozé
 * @see         HistoryReplay
 * @see         HistoryRestoreRequests
 * @since       0.9.0
 */
public interface MvcControllerHistoryRestore<I extends Comparable<? super I> & Serializable, IN>
    extends MvcControllerHistory {

    /**
     * Returns what each revision of the entity records, which decides how the state at a revision is rebuilt.
     *
     * @return the recording strategy.
     */
    HistoryStrategy historyStrategy();

    /**
     * Returns the builder of the replace request a restore sends.
     *
     * @return the restore request builder.
     */
    HistoryRestoreRequests getHistoryRestoreRequests();

    /**
     * Returns the entity's own read by identifier, which the restore starts from.
     *
     * @return the entity's read controller.
     */
    MvcControllerFindById<I, ?, ?> restoreReader();

    /**
     * Returns the entity's own replace, which the restore goes through.
     *
     * @return the entity's replace controller.
     */
    MvcControllerUpdateById<I, ?, IN, ?> restoreWriter();

    /**
     * Converts the path identifier to the entity's identifier type.
     *
     * @param  id the identifier as the path carries it.
     * @return    the typed identifier.
     */
    I restoreIdentifier(String id);

    /**
     * Returns the request fields a revision may put back: the entity's own recorded values.
     *
     * @return the restorable field names.
     */
    Set<String> restorableFields();

    /**
     * Returns the request fields a restore leaves out so they keep their stored value: those under a field
     * restriction.
     *
     * @return the withheld field names.
     */
    Set<String> withheldFields();

    /**
     * Returns the entity's replace request type.
     *
     * @return the request type.
     */
    Class<IN> restoreRequestType();

    /**
     * Restores the entity to one of its recorded revisions.
     *
     * @param  id                the identifier of the entity to restore.
     * @param  revision          the revision to put back.
     * @param  ifMatch           the version the caller last read, or {@code null}.
     * @param  ifUnmodifiedSince the last modification the caller last read, or {@code null}.
     * @return                   the replace's answer, or {@code 404} when the revision was never recorded.
     */
    @PostMapping("/{id}/history/{revision}/restore")
    default ResponseEntity<?> restoreRevision(
        @PathVariable("id") final String id, @PathVariable("revision") final long revision,
        @RequestHeader(value = HttpHeaders.IF_MATCH, required = false) @Nullable final String ifMatch,
        @RequestHeader(value = HttpHeaders.IF_UNMODIFIED_SINCE, required = false)
        @Nullable final String ifUnmodifiedSince) {

        requireTrailReadable(id);
        final Optional<HistoryRecord> recorded
            = HistoryReplay.stateAt(getHistoryPort(), auditedRef(id), revision, historyStrategy());

        if (recorded.isEmpty()) {

            return ResponseEntity.notFound().build();
        }

        final I identifier = restoreIdentifier(id);
        final ResponseEntity<?> current = restoreReader().findById(identifier, null, null);
        final Object body = current.getBody();

        if (!current.getStatusCode().is2xxSuccessful() || body == null) {

            return current;
        }

        final IN request = getHistoryRestoreRequests().restoredRequest(body, recorded.get(), restorableFields(),
            withheldFields(), restoreRequestType());
        return restoreWriter().updateById(identifier, request, ifMatch, ifUnmodifiedSince);
    }
}
