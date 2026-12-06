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

import java.util.List;

/**
 * Writes a reconciliation's findings as they arrive.
 *
 * @author Malcolm Rozé
 * @see    ReportFormat
 * @since  0.9.0
 */
public interface ReportWriter extends ReconcileListener {

    /**
     * Writes the start of the report.
     *
     * @param options what the reconciliation was asked to do.
     * @param buckets the buckets it covers.
     */
    void begin(ReconcileOptions options, List<String> buckets);

    /**
     * Writes the end of the report.
     *
     * @param summary the totals.
     */
    void finish(ReconcileSummary summary);
}
