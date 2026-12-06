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
import java.util.concurrent.Flow;

/**
 * The reactive peer of {@link OwnedDataErasure}.
 *
 * <p>
 * Implemented in the reactive infrastructure, because sequencing publishers needs a
 * reactive library the neutral contract does not depend on.
 * </p>
 *
 * {@snippet :
 *
 * Flow.Publisher<Long> removed = dataErasure.eraseAll(accountId.toString());
 * }
 *
 * @author Malcolm Rozé
 * @see    ReactiveOwnedEntityEraser
 * @since  0.9.0
 */
public interface ReactiveOwnedDataErasure {

    /**
     * Erases every row the owner owns, entity after entity, in the subscriber's
     * transaction.
     *
     * @param  owner the owner value, as the ownership resolver produces it.
     * @return       a publisher emitting the total number of rows erased, once.
     */
    Flow.Publisher<Long> eraseAll(Object owner);

    /**
     * The entities this erasure covers, in the order it erases them.
     *
     * @return the entity names.
     */
    List<String> entities();
}
