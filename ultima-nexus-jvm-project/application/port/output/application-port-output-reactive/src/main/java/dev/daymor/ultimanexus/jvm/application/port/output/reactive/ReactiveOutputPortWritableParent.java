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

package dev.daymor.ultimanexus.jvm.application.port.output.reactive;

import java.util.concurrent.Flow;

import dev.daymor.ultimanexus.jvm.application.contract.security.OwnershipScope;

/**
 * Reactive output port answering whether the caller may write the parent an owned
 * child points at.
 *
 * <p>
 * An entity declared through {@code @OwnedThrough} has no owner of its own: it
 * is writable exactly when its parent is. Creating, replacing or patching such
 * a child can name any parent in its body, so the use case asks this port —
 * implemented by the child's persistence adapter, which knows where the parent
 * lives — whether the caller's writable rows contain that parent. A parent the
 * caller may not write, and a parent that does not exist, are the same answer:
 * {@code false}.
 * </p>
 *
 * {@snippet :
 *
 * Flow.Publisher<Boolean> writable = outputPort.parentWritable(scope, playlistId);
 * }
 *
 * @author Malcolm Rozé
 * @see    ReactiveOutputPortWriteByIdOwned
 * @since  0.9.0
 */
public interface ReactiveOutputPortWritableParent {

    /**
     * Whether the caller's writable rows contain the parent.
     *
     * @param  scope    The rows the caller may reach, resolved by the caller; the
     *                  writable part of it decides.
     * @param  parentId The identifier the child's body names as its parent.
     * @return          A publisher emitting {@code true} when the parent exists
     *                  and the caller may write it, {@code false} otherwise.
     */
    Flow.Publisher<Boolean> parentWritable(OwnershipScope scope, Object parentId);
}
