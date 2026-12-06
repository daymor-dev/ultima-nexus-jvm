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

import java.util.Objects;

import org.jspecify.annotations.Nullable;

/**
 * Why a batch of a run is waiting to retry or ended failed: the key of a sentence the framework ships in English,
 * French and Japanese, and a short sanitized message.
 *
 * <p>
 * Only a failure that named its reason ({@link JobFailureReason}) has a message; any other failure is
 * {@link #UNKNOWN_KEY} with none, because the text of an arbitrary exception may hold a row or a secret. The message is
 * cut to {@link #MAX_MESSAGE} characters.
 * </p>
 *
 * {@snippet :
 *
 * RunFailure failure = RunFailure.of("[ultima-nexus.run.failure.ai-provider-unavailable] The provider is busy.");
 * }
 *
 * @param  messageKey the key of the sentence that says the reason.
 * @param  message    what the failure said about itself, or {@code null}.
 * @author            Malcolm Rozé
 * @see               RunAttempts
 * @since             0.9.0
 */
public record RunFailure(String messageKey, @Nullable String message) {

    /** The prefix of every reason key. */
    public static final String KEY_PREFIX = "ultima-nexus.run.failure.";

    /** The reason of a failure that named none. */
    public static final String UNKNOWN_KEY = KEY_PREFIX + "unknown";

    /** The longest message kept. */
    public static final int MAX_MESSAGE = 200;

    /**
     * Canonical constructor enforcing the key and the length.
     *
     * @param messageKey the key of the reason.
     * @param message    the message, or {@code null}.
     */
    public RunFailure {

        Objects.requireNonNull(messageKey, "messageKey");

        if (message != null && message.length() > MAX_MESSAGE) {

            message = message.substring(0, MAX_MESSAGE);
        }
    }

    /**
     * Reads the reason out of what a job stored as its last error.
     *
     * {@snippet :
     *
     * RunFailure failure = RunFailure.of(job.lastError());
     * }
     *
     * @param  lastError the stored text, or {@code null}.
     * @return           the reason named in it, else {@link #UNKNOWN_KEY} with no message.
     */
    public static RunFailure of(final @Nullable String lastError) {

        return JobFailures.storedReason(lastError).orElseGet(() -> new RunFailure(UNKNOWN_KEY, null));
    }
}
