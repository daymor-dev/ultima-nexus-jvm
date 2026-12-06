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

package dev.daymor.ultimanexus.kmp.client

import kotlinx.serialization.Serializable

/**
 * One input of a row in an ordered-children editor, as the server describes it.
 *
 * The multiplatform mirror of the server's own editor contract, written by hand for the reason [KmpStoredFile] is: the
 * shape is the same for every entity, so a generated copy per entity would only multiply an identical class.
 *
 * @property name the child's property name, the key of the value in a row.
 * @property label what the input is labelled.
 * @property required whether a row cannot be stored without a value.
 */
@Serializable public data class KmpChildField(val name: String, val label: String, val required: Boolean = false)

/**
 * One child in an ordered-children editor: a stored one, or one about to be added.
 *
 * The values are text keyed by the input's name, because the server turns them into the property's type when the list
 * is stored. A row's place in the list is its order.
 *
 * ```kotlin
 * val existing = KmpChildRow(id = "a1", values = mapOf("title" to "Dune"))
 * val added = KmpChildRow(values = mapOf("title" to "Emma"))
 * ```
 *
 * @property id the stored child's identifier, or `null` for a child not stored yet.
 * @property values the text of each input, by property name.
 */
@Serializable public data class KmpChildRow(val id: String? = null, val values: Map<String, String> = emptyMap())

/**
 * An ordered-children editor as the server answers it: the collection, the inputs of a row and the children in order.
 *
 * Both the read of a parent's children and the answer to storing the list carry it, so a client shows what the server
 * kept rather than what it sent.
 *
 * @property name the parent's collection property name.
 * @property label the heading the editor is shown under.
 * @property fields the inputs of a row, in the order they are shown.
 * @property rows the children, in order.
 */
@Serializable
public data class KmpChildEditor(
    val name: String,
    val label: String,
    val fields: List<KmpChildField> = emptyList(),
    val rows: List<KmpChildRow> = emptyList(),
)
