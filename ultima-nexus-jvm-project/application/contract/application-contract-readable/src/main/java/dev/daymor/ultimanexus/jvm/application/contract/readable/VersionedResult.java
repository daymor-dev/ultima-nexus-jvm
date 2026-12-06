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

package dev.daymor.ultimanexus.jvm.application.contract.readable;

import java.util.Objects;

/**
 * A read or write result paired with the freshness coordinates of
 * the resource it represents.
 *
 * <p>
 * {@code VersionedResult} carries a body alongside the
 * {@link VersionSnapshot} captured at the persistence boundary, in
 * the same transaction that produced the body. It exists so a
 * controller can set proactive {@code ETag} / {@code Last-Modified}
 * response headers (RFC 7232 / RFC 9110) from the resource's
 * {@code @Version} and last-modified timestamp even when the body is
 * an application-layer model or DTO that deliberately omits those
 * persistence-side columns. Capturing the snapshot in the same
 * transaction guarantees it is consistent with the body — a
 * post-transaction re-read could observe a concurrently-mutated
 * version.
 * </p>
 *
 * {@snippet :
 *
 * VersionedResult<Item> result = outputPort.updateByIdVersioned(id, model);
 *
 * ResponseEntity<Dto> response = ConditionalRequestSupport.okWithNoStore(mapper.toDto(result.body()),
 *     result.snapshot().version(), result.snapshot().lastModifiedAt());
 * }
 *
 * @param  <M>      the body type.
 * @param  body     the read or write result.
 * @param  snapshot the freshness coordinates of the resource,
 *                  captured in the producing transaction.
 * @author          Malcolm Rozé
 * @see             VersionSnapshot
 * @since           0.9.0
 */
public record VersionedResult<M>(M body, VersionSnapshot snapshot) {

    /**
     * Canonical constructor enforcing non-null components.
     *
     * @param body     the read or write result.
     * @param snapshot the freshness coordinates.
     */
    public VersionedResult {

        Objects.requireNonNull(body, "body");
        Objects.requireNonNull(snapshot, "snapshot");
    }

    /**
     * Wraps a body with the {@linkplain VersionSnapshot#EMPTY empty}
     * snapshot — the correct pairing for a resource that carries
     * neither validator.
     *
     * @param  body the read or write result.
     * @param  <M>  the body type.
     * @return      the result paired with an empty snapshot.
     */
    public static <M> VersionedResult<M> of(final M body) {

        return new VersionedResult<>(body, VersionSnapshot.EMPTY);
    }
}
