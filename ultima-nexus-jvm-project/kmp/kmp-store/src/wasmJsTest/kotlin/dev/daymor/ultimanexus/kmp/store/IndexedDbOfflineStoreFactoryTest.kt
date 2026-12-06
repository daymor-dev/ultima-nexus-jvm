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

package dev.daymor.ultimanexus.kmp.store

/** The offline-store contract, durability included, against the browser's real IndexedDB. */
class IndexedDbOfflineStoreFactoryTest : DurableOfflineStoreFactoryContract() {

    private val name = "un-offline-factory-${uniqueSuffix()}"

    override fun newFactory(): OfflineStoreFactory = SnapshotOfflineStoreFactory(IndexedDbSnapshotStore(name))

    override fun reopen(first: OfflineStoreFactory): OfflineStoreFactory =
        SnapshotOfflineStoreFactory(IndexedDbSnapshotStore(name))
}
