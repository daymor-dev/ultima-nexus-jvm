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

import java.util.Set;
import java.util.concurrent.Flow;

/**
 * The reactive peer of {@link OwnedEntityEraser}: erases the owner's rows of one
 * {@code @OwnedBy} entity and emits how many went.
 *
 * <p>
 * Nothing runs until the publisher is subscribed, and it joins the transaction of
 * the subscription it is composed into, so the caller wraps the whole erasure in
 * one reactive transaction.
 * </p>
 *
 * {@snippet :
 *
 * Flow.Publisher<Long> removed = eraser.erase("alice");
 * }
 *
 * @author Malcolm Rozé
 * @see    ReactiveOwnedDataErasure
 * @since  0.9.0
 */
public interface ReactiveOwnedEntityEraser {

    /**
     * The simple name of the entity this eraser covers.
     *
     * @return the entity's simple name.
     */
    String entityName();

    /**
     * The owned entities whose rows may only be erased after this entity's.
     *
     * @return the simple names of the entities this one must be erased before.
     */
    default Set<String> precedes() {

        return Set.of();
    }

    /**
     * Erases the owner's rows of this entity.
     *
     * @param  owner the owner value the rows carry.
     * @return       a publisher emitting how many rows were erased, once.
     */
    Flow.Publisher<Long> erase(Object owner);
}
