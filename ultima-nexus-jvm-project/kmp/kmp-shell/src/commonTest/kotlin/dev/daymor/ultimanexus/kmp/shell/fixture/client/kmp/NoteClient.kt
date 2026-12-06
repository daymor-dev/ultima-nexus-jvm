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

package dev.daymor.ultimanexus.kmp.shell.fixture.client.kmp

import dev.daymor.ultimanexus.kmp.client.KmpClientTransport

/**
 * Stands in for a generated client, so the checked-in composition root compiles against the same names a generated one
 * does: a constructor over the transport and the logical service.
 *
 * @property transport how requests are sent.
 */
class NoteClient(val transport: KmpClientTransport) {

    companion object {

        /** The logical service of the client. */
        const val SERVICE: String = "note"
    }
}
