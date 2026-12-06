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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.service.writable;

import dev.daymor.ultimanexus.jvm.application.contract.writable.WriteAttempt;
import dev.daymor.ultimanexus.jvm.application.exception.NotFoundException;

/**
 * Asks a parent's own service whether the caller may change the parent, without changing it.
 *
 * <p>
 * Editing a parent's children changes the parent's aggregate, so the caller must be allowed to update the parent: the
 * same ownership rule (a row the caller can read but not write is answered as not found) and the same write guards the
 * parent's own update goes through. A service that decides nothing
 * (no ownership, no guards) allows it. A refusal is the one the parent's update raises.
 * </p>
 *
 * {@snippet :
 *
 * ParentWriteAccess.require(checklistService, checklist);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class ParentWriteAccess {

    private ParentWriteAccess() {

        // Not instantiable
    }

    /**
     * Requires that the caller may update the parent.
     *
     * @param  <M>              the parent's model type.
     * @param  service          the parent's service.
     * @param  parent           the parent as loaded for the caller.
     * @throws RuntimeException the refusal of the parent's ownership claim or of one of its write guards.
     */
    @SuppressWarnings("unchecked")
    public static <M> void require(final Object service, final M parent) {

        if (service instanceof ServiceOwnedWrites<?> owned) {

            final ServiceOwnedWrites<M> writes = (ServiceOwnedWrites<M>) owned;

            if (!writes.writable(parent)) {

                throw new NotFoundException(writes.getModelName());
            }
        }

        if (service instanceof ServiceWriteGuarded<?, ?> guarded) {

            ((ServiceWriteGuarded<Object, M>) guarded).checkWrite(new WriteAttempt.Update<>(parent));
        }
    }
}
