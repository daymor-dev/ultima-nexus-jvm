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

package dev.daymor.ultimanexus.kmp.store

/** [PendingWriteDispatchContract] against the in-memory queue. */
class InMemoryPendingWriteDispatchTest : PendingWriteDispatchContract() {
    override fun newQueue(): PendingWriteQueue = InMemoryPendingWriteQueue()
}

/** [PendingWriteDispatchContract] against the durable queue over in-memory snapshots. */
class DurablePendingWriteDispatchTest : PendingWriteDispatchContract() {
    override fun newQueue(): PendingWriteQueue = DurablePendingWriteQueue(InMemorySnapshotStore(), "Row")
}
