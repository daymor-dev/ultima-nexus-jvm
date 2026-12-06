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

import org.jspecify.annotations.Nullable;

/**
 * Implemented by a job failure that names why it happened in a word a screen can translate.
 *
 * <p>
 * The reason key (for example {@code ultima-nexus.run.failure.ai-provider-unavailable}) is stored with the job's last
 * error, so a run that follows the job reports it without the application's data: the key and the failure's own
 * message, which must therefore never carry a row, an identifier or a secret. A failure without it is reported as
 * {@link RunFailure#UNKNOWN_KEY}.
 * </p>
 *
 * {@snippet :
 *
 * String key = JobFailures.reasonKey(failure).orElse(RunFailure.UNKNOWN_KEY);
 * }
 *
 * @author Malcolm Rozé
 * @see    ReasonedJobException
 * @see    JobFailures#reasonKey(Throwable)
 * @since  0.9.0
 */
public interface JobFailureReason {

    /**
     * Returns the key of the reason.
     *
     * {@snippet :
     *
     * String key = failure.reasonKey();
     * }
     *
     * @return a key starting with {@link RunFailure#KEY_PREFIX}, or {@code null} for none.
     */
    @Nullable
    String reasonKey();
}
