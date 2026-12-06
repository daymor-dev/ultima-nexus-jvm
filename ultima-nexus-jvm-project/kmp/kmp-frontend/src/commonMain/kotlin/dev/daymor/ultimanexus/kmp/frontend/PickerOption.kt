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

package dev.daymor.ultimanexus.kmp.frontend

/**
 * One choice offered by a relationship picker.
 *
 * A to-one relationship cannot be entered as text: the value is another record's identity, so the control is a choice
 * between the records that exist. The picker shows [label] and submits [id] — which is why both travel together rather
 * than the picker holding whole records.
 *
 * Deliberately just those two. Which property of the related entity reads as its name is the application's decision: a
 * `Person` might show a full name, an `Album` its title, an `Invoice` its number. A framework picking one would be
 * wrong on most entities, so the options are supplied by the caller and this type only says what a picker needs.
 *
 * ```kotlin
 * val state = AlbumScreenState(
 *     client = albumClient,
 *     scope = scope,
 *     artistOptionsSource = { artistClient.findAll().mapNotNull { a -> a.id?.let { PickerOption(it, a.name.orEmpty()) } } },
 * )
 * ```
 *
 * @property id the related record's identifier, which is what the form submits.
 * @property label what the picker shows for it.
 */
public data class PickerOption(public val id: String, public val label: String)
