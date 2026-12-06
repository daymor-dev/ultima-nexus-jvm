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

/**
 * What a command-line or message-driven patch command needs to merge a body into
 * an entity: the applier and the type its {@link PatchApplier#applyMergeDto}
 * reads the partial as.
 *
 * <p>
 * An entity with a unified or split DTO has an applier reading that DTO, not the
 * domain model, so the transport must rebuild the patch body as the DTO; an
 * entity without one reads the model itself.
 * </p>
 *
 * {@snippet :
 *
 * PatchBinding<Order> binding = new PatchBinding<>(orderPatchApplier, OrderDto.class);
 * }
 *
 * @param  <M>       the entity model type.
 * @param  applier   the per-entity patch applier.
 * @param  bodyClass the type the applier merges from.
 * @author           Malcolm Rozé
 * @since            0.9.0
 */
public record PatchBinding<M>(PatchApplier<M> applier, Class<?> bodyClass) {

    /**
     * Canonical constructor rejecting absent components.
     *
     * @param applier   the per-entity patch applier.
     * @param bodyClass the type the applier merges from.
     */
    public PatchBinding {

        Objects.requireNonNull(applier, "applier");
        Objects.requireNonNull(bodyClass, "bodyClass");
    }
}
