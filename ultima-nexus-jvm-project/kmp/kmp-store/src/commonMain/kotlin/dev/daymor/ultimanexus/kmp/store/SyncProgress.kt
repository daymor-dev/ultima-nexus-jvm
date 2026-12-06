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

/**
 * How far a progressive pull has got.
 *
 * A screen reads this to say "412 loaded" or to show a bar while the first pages are already on screen. It is separate
 * from [SyncState] because the sync outcome is only known once the cycle ends, while this changes with every page.
 *
 * ```kotlin
 * val progress by engine.progress.collectAsState()
 * if (progress.running) Text("${progress.loaded} loaded")
 * ```
 *
 * @property loaded how many distinct rows the current or last progressive pull has written to the store.
 * @property running whether a progressive pull is in flight. After a failed pull it is false while [loaded] keeps the
 *   count reached, so a screen can say how far it got.
 */
public data class SyncProgress(val loaded: Int, val running: Boolean) {

    public companion object {

        /** Nothing has been pulled progressively yet. */
        public val Idle: SyncProgress = SyncProgress(loaded = 0, running = false)
    }
}
