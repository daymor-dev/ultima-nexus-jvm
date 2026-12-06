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

package dev.daymor.ultimanexus.jvm.test.application.port.input.bulk;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkRequest;
import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkResult;
import dev.daymor.ultimanexus.jvm.application.contract.patch.Patch;
import dev.daymor.ultimanexus.jvm.application.port.input.bulk.InputPortPatchAll;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Vendor-neutral contract for
 * {@link InputPortPatchAll} implementations.
 *
 * <p>
 * Asserts that
 * {@link InputPortPatchAll#patchAll(BulkRequest, List, dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkLimits)}
 * applies each patch document to its parallel-indexed target row
 * and returns one {@link BulkResult} outcome per input item. The
 * contract dispatches one patch per persisted target so the
 * {@code targetIds} list and {@code request.items()} share the
 * same size and ordering — the parallel-indexing invariant the
 * port documents.
 * </p>
 *
 * @param  <I> The identifier type; must be {@link Comparable} and
 *             {@link Serializable}.
 * @param  <M> The {@link Identifiable} model type returned by the
 *             port.
 * @author     Malcolm Rozé
 * @see        InputPortPatchAll
 * @since      0.9.0
 */
public interface InputPortPatchAllContract<I extends Comparable<? super I> & Serializable, M extends Identifiable<I>>
    extends InputPortBulkTestBase<I, M> {

    /**
     * Default batch size the patch-all contract dispatches when
     * no override is needed.
     */
    int DEFAULT_BATCH_SIZE = 3;

    /**
     * Returns the {@link InputPortPatchAll} implementation the
     * contract should exercise.
     *
     * @return The port under test; never {@code null}.
     */
    InputPortPatchAll<I, M> portUnderTestPatchAll();

    /**
     * Builds a patch document that should successfully apply to
     * the persisted {@code target}. Implementations typically
     * return a partial-DTO {@code MergeDtoPatch} mutating one
     * nullable scalar so the test does not need to know the
     * entity's wire format.
     *
     * @param  target A persisted model returned by
     *                {@link #persistFreshModels(int)}.
     * @return        A patch document targeting {@code target};
     *                never {@code null}.
     */
    Patch buildPatchFor(M target);

    /**
     * Asserts the port returns one {@link BulkResult} outcome per
     * patch document in the request.
     */
    @Test
    @DisplayName("Should apply each patch to its parallel-indexed target and return one outcome per item")
    default void shouldApplyEachPatchAndReturnOneOutcomePerItem() {

        // Arrange
        final List<M> persisted = persistFreshModels(DEFAULT_BATCH_SIZE);
        final List<Patch> patches = new ArrayList<>(persisted.size());
        final List<I> targetIds = new ArrayList<>(persisted.size());

        for (final M target: persisted) {

            patches.add(buildPatchFor(target));
            targetIds.add(target.getId());
        }
        final BulkRequest<Patch> request = BulkRequest.of(patches);

        // Act
        final BulkResult<M> result = portUnderTestPatchAll().patchAll(request, targetIds, defaultLimits());

        // Assert
        assertThat(result.outcomes()).hasSameSizeAs(patches);
    }
}
