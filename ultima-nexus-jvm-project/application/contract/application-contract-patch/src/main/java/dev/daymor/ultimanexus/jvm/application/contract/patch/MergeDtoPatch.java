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

package dev.daymor.ultimanexus.jvm.application.contract.patch;

import java.util.Objects;

import dev.daymor.ultimanexus.jvm.annotation.PatchStrategy;

/**
 * Partial-DTO patch carrier. Wire format:
 * {@code application/json}.
 *
 * <p>
 * Wraps a partially-populated domain model where {@code null}
 * fields signal "no change" (or "delete", depending on the
 * entity's
 * {@link dev.daymor.ultimanexus.jvm.annotation.MergeNullSemantic}
 * policy). This is the framework's historical PATCH carrier and
 * the default for every entity that does not declare
 * {@link dev.daymor.ultimanexus.jvm.annotation.Patch#allowed()}
 * explicitly.
 * </p>
 *
 * <p>
 * The wrapped {@code partial} is treated as deeply immutable by
 * the framework once handed off; defensive copying is the
 * responsibility of the deserialiser at the web boundary (every
 * supported serializer — Jackson, DSL-JSON — already produces a
 * fresh instance per request). The record itself only validates
 * non-null.
 * </p>
 *
 * {@snippet :
 *
 * Company partial = Company.builder().name("Acme Renamed").build();
 *
 * MergeDtoPatch<Company> patch = MergeDtoPatch.of(partial);
 * }
 *
 * @param  <M>     the domain-model type carried by the patch.
 * @param  partial the partially-populated model.
 * @author         Malcolm Rozé
 * @see            Patch
 * @see            PatchApplier#applyMergeDto(Object, Object)
 * @since          0.9.0
 */
public record MergeDtoPatch<M>(M partial) implements Patch {

    /**
     * Canonical constructor performing null validation.
     */
    public MergeDtoPatch {

        Objects.requireNonNull(partial, "partial");
    }

    /**
     * Wraps the given partial model in a {@code MergeDtoPatch}.
     *
     * @param  <M>     the model type.
     * @param  partial the partially-populated model.
     * @return         a new {@code MergeDtoPatch} carrying the
     *                 given partial.
     */
    public static <M> MergeDtoPatch<M> of(final M partial) {

        return new MergeDtoPatch<>(partial);
    }

    /**
     * {@inheritDoc}
     *
     * <p>
     * Always returns {@link PatchStrategy#MERGE_DTO}.
     * </p>
     */
    @Override
    public PatchStrategy strategy() {

        return PatchStrategy.MERGE_DTO;
    }

    /**
     * {@inheritDoc}
     *
     * <p>
     * Returns {@code false} unconditionally — emptiness is a
     * shape-of-the-wrapped-model concern that the contract layer
     * cannot inspect generically. The {@link PatchApplier} for the
     * concrete entity is responsible for short-circuiting when the
     * partial carries no non-null fields.
     * </p>
     */
    @Override
    public boolean isEmpty() {

        return false;
    }
}
