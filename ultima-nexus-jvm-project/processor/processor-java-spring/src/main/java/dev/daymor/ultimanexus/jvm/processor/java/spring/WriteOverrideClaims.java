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
import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.async.AsyncConfig;

/**
 * Records which single-entity write handlers the {@link AsyncControllerWeave}
 * has overridden, so the HATEOAS and per-method security weaves skip those
 * handlers and never emit a second override of the same method.
 *
 * <p>
 * Exposing the claims as four booleans keeps {@code AsyncOperation} out of
 * the consuming weaves and the controller generator, holding their import
 * coupling down, and lets each weave fold a claim into its existing
 * operation gate without an extra {@code Set} lookup.
 * </p>
 *
 * @param  save   whether the async weave overrode {@code save}.
 * @param  update whether the async weave overrode {@code updateById}.
 * @param  patch  whether the async weave overrode {@code patchById}.
 * @param  delete whether the async weave overrode {@code deleteById}.
 * @author        Malcolm Rozé
 * @since         0.9.0
 */
record WriteOverrideClaims(boolean save, boolean update, boolean patch, boolean delete) {

    /** Shared "nothing claimed" instance for the no-async path. */
    private static final WriteOverrideClaims NONE = new WriteOverrideClaims(false, false, false, false);

    /**
     * Resolves which exposed single-entity write operations the entity
     * makes asynchronous through {@code @Async}.
     *
     * @param  async the resolved async config.
     * @param  ops   the resolved CRUD operation set.
     * @return       the claims.
     */
    static WriteOverrideClaims resolve(final AsyncConfig async, final CrudOperationSet ops) {

        if (!async.enabled()) {

            return NONE;
        }
        return new WriteOverrideClaims(ops.exposesSave() && async.isAsync(AsyncOperation.SAVE),
            ops.hasUpdateById() && async.isAsync(AsyncOperation.UPDATE_BY_ID),
            ops.hasPatchById() && async.isAsync(AsyncOperation.PATCH_BY_ID),
            ops.hasDeleteById() && async.isAsync(AsyncOperation.DELETE_BY_ID));
    }

    /**
     * Returns whether any write operation is claimed.
     *
     * @return {@code true} when at least one write handler is overridden.
     */
    boolean any() {

        return save || update || patch || delete;
    }
}
