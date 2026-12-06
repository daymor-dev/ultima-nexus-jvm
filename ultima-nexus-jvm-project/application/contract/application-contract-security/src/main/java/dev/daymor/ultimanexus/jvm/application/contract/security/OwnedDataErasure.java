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

package dev.daymor.ultimanexus.jvm.application.contract.security;

import java.util.List;
import java.util.Objects;

/**
 * Erases everything an owner owns, across every {@code @OwnedBy} entity of the
 * application, in one call.
 *
 * <p>
 * An application's account deletion, or a right-to-erasure request, calls this one
 * bean instead of listing tables, so it cannot drift from the entities: the next
 * owned entity is erased with no change here. It joins the caller's transaction
 * (it opens none), and entities are erased in an order the foreign keys accept.
 * </p>
 *
 * <p>
 * The reactive stack has its own peer, {@link ReactiveOwnedDataErasure}.
 * </p>
 *
 * {@snippet :
 *
 * long removed = transaction.execute(status -> dataErasure.eraseAll(accountId.toString()));
 * }
 *
 * @author Malcolm Rozé
 * @see    OwnedEntityEraser
 * @since  0.9.0
 */
public final class OwnedDataErasure {

    /** The erasers in an order the foreign keys accept. */
    private final List<OwnedEntityEraser> erasers;

    /**
     * Creates the erasure over every contributed eraser.
     *
     * @param contributed the generated erasers; must not be {@code null}.
     */
    public OwnedDataErasure(final Iterable<OwnedEntityEraser> contributed) {

        this.erasers = ErasureOrder.of(Objects.requireNonNull(contributed, "contributed"),
            OwnedEntityEraser::entityName, OwnedEntityEraser::precedes);
    }

    /**
     * Erases every row the owner owns.
     *
     * @param  owner the owner value, as the ownership resolver produces it.
     * @return       how many rows were erased over all entities.
     */
    public long eraseAll(final Object owner) {

        Objects.requireNonNull(owner, "owner");
        long erased = 0;

        for (final OwnedEntityEraser eraser: erasers) {

            erased += eraser.erase(owner);
        }
        return erased;
    }

    /**
     * The entities this erasure covers, in the order it erases them.
     *
     * @return the entity names.
     */
    public List<String> entities() {

        return erasers.stream().map(OwnedEntityEraser::entityName).toList();
    }
}
