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

import java.io.Serial;

/**
 * Thrown when a batch job cannot be launched or fails to run.
 *
 * <p>
 * The vendor-neutral failure the {@link BatchJobPort} raises so a caller never
 * has to catch an engine-specific exception. The active backend translates its
 * own errors — an unknown job name, a launch rejection, an engine failure —
 * into this type.
 * </p>
 *
 * {@snippet :
 *
 * try {
 *
 *     batchJobPort.run(request);
 * } catch (BatchJobException exception) {
 *
 *     log.error(exception.getMessage());
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    BatchJobPort
 * @since  0.9.0
 */
public class BatchJobException extends RuntimeException {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * Creates an exception with the given message.
     *
     * @param message the detail message.
     */
    public BatchJobException(final String message) {

        super(message);
    }

    /**
     * Creates an exception with the given message and cause.
     *
     * @param message the detail message.
     * @param cause   the underlying cause.
     */
    public BatchJobException(final String message, final Throwable cause) {

        super(message, cause);
    }
}
