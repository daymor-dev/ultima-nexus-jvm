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

package dev.daymor.ultimanexus.jvm.configuration.spring.file;

import java.util.Optional;
import java.util.stream.Stream;

import dev.daymor.ultimanexus.jvm.application.contract.file.FileInventoryPort;
import dev.daymor.ultimanexus.jvm.application.contract.file.FileStorageException;
import dev.daymor.ultimanexus.jvm.application.contract.file.StoredObject;

/**
 * The inventory of a backend that cannot list its objects: every call says so instead of pretending the store is empty.
 *
 * {@snippet :
 *
 * FileInventoryPort inventory = new UnsupportedInventory();
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class UnsupportedInventory implements FileInventoryPort {

    /** Why every call fails. */
    private static final String REASON = "The active file-storage backend cannot list its objects, so files "
        + "reconcile cannot run. Make the FileStoragePort (or ReactiveFileStoragePort) bean also implement "
        + "FileInventorySource, or declare a FileInventoryPort bean.";

    @Override
    public Stream<StoredObject> list(final String bucket) {

        throw new FileStorageException(REASON);
    }

    @Override
    public Optional<StoredObject> stat(final String bucket, final String key) {

        throw new FileStorageException(REASON);
    }

    @Override
    public void remove(final String bucket, final String key) {

        throw new FileStorageException(REASON);
    }
}
