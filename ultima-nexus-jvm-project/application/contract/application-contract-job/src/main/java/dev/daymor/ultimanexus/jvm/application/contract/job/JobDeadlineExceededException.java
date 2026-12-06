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

package dev.daymor.ultimanexus.jvm.application.contract.job;

import java.io.Serial;
import java.time.Duration;

/**
 * Records that an attempt ran past its kind's deadline and was stopped.
 *
 * <p>
 * Retryable like any other failure: a deadline is usually missed because the
 * machine was busy, not because the input is impossible. The worker enforces
 * the deadline below the claim's lease, which is what makes the lease safe —
 * a live worker has always let go of a job before another one may take it.
 * </p>
 *
 * {@snippet :
 *
 * throw new JobDeadlineExceededException(Duration.ofMinutes(10));
 * }
 *
 * @author Malcolm Rozé
 * @see    JobDefinition#deadline()
 * @since  0.9.0
 */
public class JobDeadlineExceededException extends RuntimeException {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * Creates the failure for the deadline that was missed.
     *
     * @param deadline how long the attempt was allowed.
     */
    public JobDeadlineExceededException(final Duration deadline) {

        super("The job did not finish within " + deadline + " and was stopped.");
    }
}
