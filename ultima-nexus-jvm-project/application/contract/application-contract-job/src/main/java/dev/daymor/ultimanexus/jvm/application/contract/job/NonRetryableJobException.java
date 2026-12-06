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

/**
 * Thrown by a job handler for a failure no further attempt can change.
 *
 * <p>
 * A job failing with it is given up at once instead of being retried until
 * its attempts are spent: an input that is not what the handler accepts will
 * be rejected the same way every time, and retrying it only delays the
 * failure an operator needs to see.
 * </p>
 *
 * {@snippet :
 *
 * if (!probe.isAudio()) {
 *
 *     throw new NonRetryableJobException("The uploaded file is not audio.");
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    JobFailures#isRetryable(Throwable)
 * @since  0.9.0
 */
public class NonRetryableJobException extends RuntimeException {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * Creates the failure with its reason.
     *
     * @param message why the job cannot succeed, recorded as its last error.
     */
    public NonRetryableJobException(final String message) {

        super(message);
    }

    /**
     * Creates the failure with its reason and cause.
     *
     * @param message why the job cannot succeed, recorded as its last error.
     * @param cause   the failure that decided it.
     */
    public NonRetryableJobException(final String message, final Throwable cause) {

        super(message, cause);
    }
}
