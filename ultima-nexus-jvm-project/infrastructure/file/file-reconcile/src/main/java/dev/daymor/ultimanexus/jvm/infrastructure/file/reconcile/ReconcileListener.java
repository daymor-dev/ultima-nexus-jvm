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
 * Receives what a reconciliation finds, as it finds it, so no report is ever held in memory.
 *
 * <p>
 * Every orphan and refusal is delivered before the first dangling row: a report with two sections can be written
 * in one pass.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    FileReconciler
 * @since  0.9.0
 */
public interface ReconcileListener {

    /**
     * Receives a stored file no row refers to.
     *
     * @param orphan the file and what became of it.
     */
    void orphan(Orphan orphan);

    /**
     * Receives a bucket whose orphans were not removed because its tables record no key at all.
     *
     * @param bucket the bucket.
     */
    void refused(String bucket);

    /**
     * Receives a row whose stored file does not exist.
     *
     * @param row the row.
     */
    void dangling(DanglingRow row);
}
