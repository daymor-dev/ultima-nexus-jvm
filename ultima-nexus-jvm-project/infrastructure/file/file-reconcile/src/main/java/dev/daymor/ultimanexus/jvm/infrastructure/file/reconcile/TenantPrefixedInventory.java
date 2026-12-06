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

package dev.daymor.ultimanexus.jvm.infrastructure.file.reconcile;

import java.util.Objects;
import java.util.Optional;
import java.util.stream.Stream;

import dev.daymor.ultimanexus.jvm.application.contract.file.FileInventoryPort;
import dev.daymor.ultimanexus.jvm.application.contract.file.StoredObject;
import dev.daymor.ultimanexus.jvm.application.contract.file.TenantObjectKey;

/**
 * Shows one tenant's objects of an inventory and nothing else: a listing holds only the keys under the tenant's
 * prefix, and a lookup or a removal of any other key answers as if the object did not exist.
 *
 * <p>
 * It is what makes the reconciliation of a tenant safe: the file tables it reads belong to that tenant, so an
 * object of another tenant, or one no tenant owns, would look like an orphan. Behind this view they can neither be
 * listed nor removed.
 * </p>
 *
 * {@snippet :
 *
 * FileInventoryPort acme = new TenantPrefixedInventory(inventory, "acme");
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class TenantPrefixedInventory implements FileInventoryPort {

    /** The whole inventory. */
    private final FileInventoryPort inventory;

    /** What every visible key starts with. */
    private final String prefix;

    TenantPrefixedInventory(final FileInventoryPort inventory, final String tenant) {

        this.inventory = Objects.requireNonNull(inventory, "inventory");
        this.prefix = TenantObjectKey.prefixOf(tenant);
    }

    @Override
    public Stream<StoredObject> list(final String bucket) {

        return inventory.list(bucket).filter(object -> object.key().startsWith(prefix));
    }

    @Override
    public Optional<StoredObject> stat(final String bucket, final String key) {

        if (!key.startsWith(prefix)) {

            return Optional.empty();
        }
        return inventory.stat(bucket, key);
    }

    @Override
    public void remove(final String bucket, final String key) {

        if (key.startsWith(prefix)) {

            inventory.remove(bucket, key);
        }
    }
}
