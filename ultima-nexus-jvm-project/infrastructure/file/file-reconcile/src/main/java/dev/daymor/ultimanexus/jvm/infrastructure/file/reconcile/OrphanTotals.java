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

/**
 * What the orphans of a reconciliation add up to.
 *
 * @param  found   how many orphans were found.
 * @param  bytes   the bytes they occupy.
 * @param  deleted how many were removed.
 * @param  changed how many changed before they could be removed and were left in place.
 * @param  failed  how many could not be removed.
 * @author         Malcolm Rozé
 * @see            ReconcileSummary
 * @since          0.9.0
 */
public record OrphanTotals(long found, long bytes, long deleted, long changed, long failed) {}
