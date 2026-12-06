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

/** Runs the dispatched-write contract against the browser's real IndexedDB; a fresh database per test. */
class IndexedDbPendingWriteDispatchTest : PendingWriteDispatchContract() {

    override fun newQueue(): PendingWriteQueue =
        DurablePendingWriteQueue(IndexedDbSnapshotStore("un-dispatch-${uniqueSuffix()}"), "Row")
}
