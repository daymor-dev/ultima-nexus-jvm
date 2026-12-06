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

package dev.daymor.ultimanexus.jvm.application.port.input.reactive;

import java.io.Serializable;
import java.util.List;
import java.util.concurrent.Flow;

import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkLimits;
import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkResult;
import dev.daymor.ultimanexus.jvm.application.contract.security.OwnershipScope;

/**
 * Reactive input port for the body-driven bulk-delete use case.
 *
 * <p>
 * The reactive peer of the blocking {@code InputPortDeleteAllById}: it deletes the row each identifier names
 * and emits one {@link BulkResult} reporting {@code DELETED} for a removed row and {@code SKIPPED} for one that
 * was not there. The publisher emits exactly one result; a request refused as a whole signals an error
 * instead. The scope-taking overload is the one the controller calls; an entity without row ownership ignores
 * the scope.
 * </p>
 *
 * {@snippet :
 *
 * Flow.Publisher<BulkResult<UUID>> result = port.deleteAllById(ids, limits);
 * }
 *
 * @param  <I> The ID of type Comparable and Serializable.
 * @author     Malcolm Rozé
 * @since      0.9.0
 */
public interface ReactiveInputPortDeleteAllById<I extends Comparable<? super I> & Serializable> {

    /**
     * Deletes the row each identifier names.
     *
     * @param  ids    the identifiers of the rows to delete.
     * @param  limits the resolved per-request caps.
     * @return        a publisher emitting the single result.
     */
    Flow.Publisher<BulkResult<I>> deleteAllById(List<I> ids, BulkLimits limits);

    /**
     * Deletes the rows the caller may write.
     *
     * @param  scope  the acting scope; ignored by an entity without row ownership.
     * @param  ids    the identifiers of the rows to delete.
     * @param  limits the resolved per-request caps.
     * @return        a publisher emitting the single result.
     */
    default Flow.Publisher<BulkResult<I>> deleteAllById(
        final OwnershipScope scope, final List<I> ids, final BulkLimits limits) {

        return deleteAllById(ids, limits);
    }
}
