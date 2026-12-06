/*
 * Copyright (C) 2026 daymor.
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

package dev.daymor.ultimanexus.jvm.application.contract.file;

/**
 * Implemented by a storage backend that can also list, describe and remove the objects it holds.
 *
 * <p>
 * Kept apart from {@link FileStoragePort} and {@link ReactiveFileStoragePort} so that listing never becomes a
 * obligation of every backend: a custom backend that cannot enumerate its objects simply does not implement this,
 * and the reconciliation of the store with the database says so instead of guessing. All four shipped backends
 * (local and S3, blocking and reactive) implement it. An application whose backend cannot, or whose inventory lives
 * elsewhere, declares a {@link FileInventoryPort} bean instead.
 * </p>
 *
 * {@snippet :
 *
 * FileInventoryPort inventory = ((FileInventorySource) storagePort).inventory();
 * }
 *
 * @author Malcolm Rozé
 * @see    FileInventoryPort
 * @since  0.9.0
 */
public interface FileInventorySource {

    /**
     * Returns the inventory of the objects this backend holds.
     *
     * @return the inventory, never {@code null}.
     */
    FileInventoryPort inventory();
}
