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

package dev.daymor.ultimanexus.jvm.processor.java.spring;

import dev.daymor.ultimanexus.jvm.annotation.AsyncOperation;
import dev.daymor.ultimanexus.jvm.annotation.BulkOperation;
import dev.daymor.ultimanexus.jvm.processor.common.async.AsyncConfig;
import dev.daymor.ultimanexus.jvm.processor.common.bulk.BulkConfig;

/**
 * Records which bulk and filtered-write handlers the
 * {@link AsyncControllerWeave} overrides with the {@code 202 Accepted} + poll
 * response shape, gated on both the entity's enabled bulk operations and its
 * {@code @Async} selection.
 *
 * <p>
 * Exposing the claims as booleans keeps {@code BulkOperation} and the
 * {@code Set} lookups out of the weave's emission code and mirrors the
 * single-entity {@link WriteOverrideClaims}.
 * </p>
 *
 * <p>
 * There is one generated handler for deleting by filter
 * ({@code deleteAllFiltered}); it serves both the delete-all case (no filter
 * present) and the filtered-delete case. Because a delete is idempotent
 * whether or not a predicate narrows it, selecting either
 * {@link AsyncOperation#DELETE_ALL} or {@link AsyncOperation#DELETE_FILTERED}
 * makes that single handler asynchronous, and the override is emitted exactly
 * once.
 * </p>
 *
 * @param  saveAll        whether {@code saveAll} is overridden.
 * @param  updateAll      whether {@code updateAll} is overridden.
 * @param  patchAll       whether {@code patchAll} is overridden.
 * @param  deleteAllById  whether {@code deleteAllById} is overridden.
 * @param  updateFiltered whether {@code updateAllFiltered} is overridden.
 * @param  patchFiltered  whether {@code patchAllFiltered} is overridden.
 * @param  deleteFiltered whether {@code deleteAllFiltered} is overridden.
 * @author                Malcolm Rozé
 * @since                 0.9.0
 */
record BulkOverrideClaims(
    boolean saveAll, boolean updateAll, boolean patchAll, boolean deleteAllById, boolean updateFiltered,
    boolean patchFiltered, boolean deleteFiltered) {

    /** Shared "nothing claimed" instance for the no-async path. */
    private static final BulkOverrideClaims NONE
        = new BulkOverrideClaims(false, false, false, false, false, false, false);

    /**
     * Resolves which exposed bulk and filtered-write operations the entity
     * makes asynchronous through {@code @Async}.
     *
     * @param  async the resolved async config.
     * @param  bulk  the resolved bulk config.
     * @return       the claims.
     */
    static BulkOverrideClaims resolve(final AsyncConfig async, final BulkConfig bulk) {

        if (!async.enabled()) {

            return NONE;
        }
        return new BulkOverrideClaims(claims(async, bulk, BulkOperation.SAVE_ALL, AsyncOperation.SAVE_ALL),
            claims(async, bulk, BulkOperation.UPDATE_ALL, AsyncOperation.UPDATE_ALL),
            claims(async, bulk, BulkOperation.PATCH_ALL, AsyncOperation.PATCH_ALL),
            claims(async, bulk, BulkOperation.DELETE_ALL_BY_ID, AsyncOperation.DELETE_ALL_BY_ID),
            claims(async, bulk, BulkOperation.UPDATE_FILTERED, AsyncOperation.UPDATE_FILTERED),
            claims(async, bulk, BulkOperation.PATCH_FILTERED, AsyncOperation.PATCH_FILTERED),
            deleteFilteredClaim(async, bulk));
    }

    private static boolean claims(
        final AsyncConfig async, final BulkConfig bulk, final BulkOperation op, final AsyncOperation as) {

        return bulk.operations().contains(op) && async.isAsync(as);
    }

    private static boolean deleteFilteredClaim(final AsyncConfig async, final BulkConfig bulk) {

        final boolean deleteAll
            = bulk.operations().contains(BulkOperation.DELETE_ALL) && async.isAsync(AsyncOperation.DELETE_ALL);
        return claims(async, bulk, BulkOperation.DELETE_FILTERED, AsyncOperation.DELETE_FILTERED) || deleteAll;
    }

    /**
     * Returns whether any bulk operation is claimed.
     *
     * @return {@code true} when at least one bulk handler is overridden.
     */
    boolean any() {

        return saveAll || updateAll || patchAll || deleteAllById || updateFiltered || patchFiltered || deleteFiltered;
    }
}
