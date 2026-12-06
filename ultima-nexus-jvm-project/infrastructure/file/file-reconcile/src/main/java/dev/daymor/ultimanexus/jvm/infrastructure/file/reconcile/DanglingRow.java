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

/**
 * A row whose stored file does not exist.
 *
 * @param  attachment the attachment whose table holds the row.
 * @param  table      the table holding the row.
 * @param  id         the row's identity.
 * @param  ownerId    the owner the file belongs to, or {@code null} when the table has no owner.
 * @param  bucket     the bucket the file should be in.
 * @param  key        the storage key the row records.
 * @author            Malcolm Rozé
 * @see               ReconcileListener
 * @since             0.9.0
 */
public record DanglingRow(
    String attachment, String table, String id, @Nullable String ownerId, String bucket, String key) {}
