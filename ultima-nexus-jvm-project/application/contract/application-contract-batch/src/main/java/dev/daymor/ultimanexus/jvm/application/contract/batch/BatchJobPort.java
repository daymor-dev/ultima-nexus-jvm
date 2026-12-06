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

package dev.daymor.ultimanexus.jvm.application.contract.batch;

/**
 * Runs a named batch job, decoupled from any batch engine and any data source.
 *
 * <p>
 * The seam the generated batch-trigger endpoints call to launch a job by name.
 * The job defines its own reader and writer — a flat file, a source database, a
 * message topic, or a custom bean — so this port is source-agnostic and names
 * nothing about where data flows. The framework ships a Spring Batch backend as
 * the default implementation; an application may publish its own
 * {@code BatchJobPort} bean to run jobs on a different engine. The call is
 * synchronous — it runs the job to its terminal state and returns the
 * {@link BatchJobResult} — so a caller that wants a fire-and-return behaviour
 * wraps it in the framework's async-job machinery, which tracks the run and
 * lets a client poll its outcome.
 * </p>
 *
 * {@snippet :
 * BatchJobPort port = ...;
 *
 * BatchJobResult result = port.run(BatchJobRequest.of("customerImport"));
 * }
 *
 * @author Malcolm Rozé
 * @see    BatchJobRequest
 * @see    BatchJobResult
 * @since  0.9.0
 */
public interface BatchJobPort {

    /**
     * Runs the requested job to completion and returns its outcome.
     *
     * @param  request           the job to run, never {@code null}.
     * @return                   the terminal outcome, never {@code null}.
     * @throws BatchJobException when the job cannot be launched or fails.
     */
    BatchJobResult run(BatchJobRequest request);
}
