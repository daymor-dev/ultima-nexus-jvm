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

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.application.contract.file.FileKeyTable;

/**
 * One row of a file table, as a reconciliation reads it.
 *
 * @param  table   the table the row was read from.
 * @param  id      the row's identity as text.
 * @param  ownerId the owner's identity as text, or {@code null} when the table has no owner column or the row none.
 * @param  key     the storage key the row records, or {@code null} when it records none (a row of a deduplicating
 *                 attachment keeps its key in the ledger of shared objects).
 * @author         Malcolm Rozé
 * @see            StoredFileReferences
 * @since          0.9.0
 */
public record FileKeyRow(FileKeyTable table, String id, @Nullable String ownerId, @Nullable String key) {}
