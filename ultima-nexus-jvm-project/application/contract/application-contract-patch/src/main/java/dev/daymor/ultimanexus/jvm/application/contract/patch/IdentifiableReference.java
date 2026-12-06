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

/**
 * A related row identified by its id alone.
 *
 * <p>
 * A patch that swaps a foreign key names the new target by id, and the
 * only thing the swap writes is that id. On a store with an identity map
 * the applier resolves a managed reference and reads the id back off it;
 * on a store without one there is nothing to resolve, and this carries
 * the id in the same shape so both paths read it the same way.
 * </p>
 *
 * {@snippet :
 *
 * IdentifiableReference<UUID> reference = new IdentifiableReference<>(UUID.randomUUID());
 *
 * UUID id = reference.getId();
 * }
 *
 * @param  <I> The id type.
 * @param  id  The related row's id.
 * @author     Malcolm Rozé
 * @see        PatchApplier
 * @since      0.9.0
 */
public record IdentifiableReference<I>(I id) {

    /**
     * Returns the related row's id.
     *
     * <p>
     * Named as an accessor rather than used as the record component so a
     * caller reads a resolved reference the same way whichever store
     * produced it.
     * </p>
     *
     * @return the id, never {@code null}.
     */
    public I getId() {

        return id;
    }
}
