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

package dev.daymor.ultimanexus.jvm.example.spring.crud.kotlin

import dev.daymor.ultimanexus.jvm.annotation.GenerateEntity
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable
import java.util.UUID

/**
 * Entity-only Kotlin declaration, showing that `@GenerateEntity` emits the
 * persistent entity on its own, without the surrounding CRUD stack.
 *
 * Declared as an `interface` rather than a `data class`: an interface is not
 * instantiable, so the framework also emits a concrete `LedgerModel`
 * implementing it, alongside the `LedgerEntity`. A `data class` already is
 * instantiable and gets the entity only.
 *
 * @property id      The unique identifier, from `Identifiable`.
 * @property account The account the entry belongs to.
 * @property amount  The signed entry amount.
 * @author           Malcolm Rozé
 * @since            0.9.0
 */
@GenerateEntity
interface Ledger : Identifiable<UUID> {
    val account: String
    val amount: Double
}
