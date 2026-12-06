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

package dev.daymor.ultimanexus.jvm.application.contract.bulk;

import java.util.Objects;
import java.util.function.Function;

import org.jspecify.annotations.Nullable;

/**
 * One entry in a {@link BulkResult}'s outcomes list, reporting
 * what happened to a single item of a body-driven bulk request.
 *
 * <p>
 * The {@link #index()} is the zero-based position of the item in
 * the original {@code BulkRequest.items()} list, so a client can
 * correlate each outcome with the request it sent — outcomes are
 * also emitted in request order, but the explicit index survives
 * any reordering. {@link #clientId()} echoes back the
 * client-supplied per-item identifier (from
 * {@code BulkRequest.clientIds()}) when one was provided, which
 * lets clients that batch heterogeneous items match outcomes by a
 * stable token rather than by position.
 * </p>
 *
 * <p>
 * On success ({@link #status()} is anything other than
 * {@link BulkItemStatus#FAILED}) {@link #item()} carries the
 * resulting entity — the freshly-created row, the updated row, or
 * (for a delete) the row as it was just before removal — and
 * {@link #error()} is {@code null}. On failure {@link #item()} is
 * {@code null} and {@link #error()} carries an RFC-7807-shaped
 * {@link BulkItemError}. The canonical constructor enforces this
 * invariant.
 * </p>
 *
 * {@snippet :
 *
 * BulkItemOutcome<Company> ok = BulkItemOutcome.success(0, "client-ref-a", BulkItemStatus.CREATED, company);
 *
 * BulkItemOutcome<Company> bad = BulkItemOutcome.failure(1, null, BulkItemError.of(400, "name must not be blank"));
 * }
 *
 * @param  <T>      the item type carried on success (a domain
 *                  model or a generated output DTO).
 * @param  index    the zero-based position of this item in the
 *                  original request list; never negative.
 * @param  clientId the client-supplied per-item identifier echoed
 *                  back, or {@code null} when none was provided.
 * @param  status   the per-item disposition; never {@code null}.
 * @param  item     the resulting entity on success, or
 *                  {@code null} on failure.
 * @param  error    the failure detail on failure, or {@code null}
 *                  on success.
 * @author          Malcolm Rozé
 * @see             BulkResult
 * @see             BulkItemStatus
 * @see             BulkItemError
 * @since           0.9.0
 */
public record BulkItemOutcome<T>(
    int index, @Nullable String clientId, BulkItemStatus status, @Nullable T item, @Nullable BulkItemError error) {

    /**
     * Canonical constructor validating the success/failure
     * invariant.
     *
     * @throws NullPointerException     when {@code status} is
     *                                  {@code null}.
     * @throws IllegalArgumentException when {@code index} is
     *                                  negative, or when the
     *                                  {@code item}/{@code error}
     *                                  pair does not match
     *                                  {@code status}.
     */
    public BulkItemOutcome {

        Objects.requireNonNull(status, "status");

        if (index < 0) {

            throw new IllegalArgumentException("index must not be negative, but was " + index);
        }

        if (status == BulkItemStatus.FAILED) {

            if (error == null) {

                throw new IllegalArgumentException("a FAILED outcome must carry a BulkItemError");
            }
        } else if (error != null) {

            throw new IllegalArgumentException("a non-FAILED outcome must not carry a BulkItemError");
        }
    }

    /**
     * Creates a successful outcome.
     *
     * @param  <T>      the item type.
     * @param  index    the zero-based item position.
     * @param  clientId the client-supplied identifier, or
     *                  {@code null}.
     * @param  status   a non-{@link BulkItemStatus#FAILED}
     *                  status.
     * @param  item     the resulting entity (may itself be
     *                  {@code null} for a status that carries no
     *                  payload, though typically non-null).
     * @return          a new successful {@code BulkItemOutcome}.
     */
    public static <T> BulkItemOutcome<T> success(
        final int index, @Nullable final String clientId, final BulkItemStatus status, @Nullable final T item) {

        return new BulkItemOutcome<>(index, clientId, status, item, null);
    }

    /**
     * Creates a failed outcome.
     *
     * @param  <T>      the item type.
     * @param  index    the zero-based item position.
     * @param  clientId the client-supplied identifier, or
     *                  {@code null}.
     * @param  error    the failure detail; never {@code null}.
     * @return          a new failed {@code BulkItemOutcome} with
     *                  {@link BulkItemStatus#FAILED}.
     */
    public static <
        T> BulkItemOutcome<T> failure(final int index, @Nullable final String clientId, final BulkItemError error) {

        return new BulkItemOutcome<>(index, clientId, BulkItemStatus.FAILED, null, error);
    }

    /**
     * Returns whether this outcome denotes a successfully-processed
     * item.
     *
     * @return {@code true} when {@link #status()} is not
     *         {@link BulkItemStatus#FAILED}.
     */
    public boolean isSuccess() {

        return status.isSuccess();
    }

    /**
     * Returns a copy of this outcome with its success item mapped
     * to a new type, preserving the index, client id, status, and
     * any failure detail.
     *
     * <p>
     * A persistence adapter that speaks the application-layer
     * domain type while its repository speaks the JPA entity type
     * uses this to translate each successful entity into its domain
     * (or DTO) shape at the layer boundary. The mapper is invoked
     * only when {@link #item()} is non-{@code null}; a failed
     * outcome (which carries no item) passes through unchanged.
     * </p>
     *
     * {@snippet :
     *
     * BulkItemOutcome<CompanyEntity> entityOutcome = BulkItemOutcome.success(0, null, BulkItemStatus.CREATED, entity);
     *
     * BulkItemOutcome<Company> domainOutcome = entityOutcome.map(entityMapper::toDomain);
     * }
     *
     * @param  <R>    the mapped item type.
     * @param  mapper the function applied to a non-{@code null}
     *                success item; never {@code null}.
     * @return        a new {@code BulkItemOutcome} carrying the
     *                mapped item.
     */
    public <R> BulkItemOutcome<R> map(final Function<? super T, ? extends R> mapper) {

        Objects.requireNonNull(mapper, "mapper");

        if (item == null) {

            return new BulkItemOutcome<>(index, clientId, status, null, error);
        }
        return new BulkItemOutcome<>(index, clientId, status, mapper.apply(item), error);
    }
}
