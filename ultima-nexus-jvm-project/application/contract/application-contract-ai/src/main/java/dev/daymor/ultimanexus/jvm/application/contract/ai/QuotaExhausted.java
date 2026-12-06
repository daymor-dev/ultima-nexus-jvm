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

package dev.daymor.ultimanexus.jvm.application.contract.ai;

import java.io.Serial;
import java.time.Instant;
import java.util.Objects;

/**
 * An AI call refused before it was sent because every model that could serve
 * it has spent its quota.
 *
 * <p>
 * Thrown by a governed AI port, never by a provider: the call did not wait and
 * nothing was sent. {@link #resumeAt()} is the earliest instant any model
 * opens again, so a caller can answer {@code 503} with {@code Retry-After},
 * queue the work for that instant, or fall back to a non-AI path.
 * </p>
 *
 * {@snippet :
 *
 * try {
 *
 *     return completionPort.complete(prompt);
 * } catch (QuotaExhausted refusal) {
 *
 *     return fallback(refusal.resumeAt());
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    AiUnavailable
 * @since  0.9.0
 */
public final class QuotaExhausted extends RuntimeException {

    @Serial
    private static final long serialVersionUID = 1L;

    /** The earliest instant a call may be tried again. */
    private final Instant resumeInstant;

    /**
     * Creates the refusal.
     *
     * @param reason   why the call was refused.
     * @param resumeAt the earliest instant a call may be tried again.
     */
    public QuotaExhausted(final String reason, final Instant resumeAt) {

        super(reason + "; resumes at " + Objects.requireNonNull(resumeAt, "resumeAt"));
        this.resumeInstant = resumeAt;
    }

    /**
     * The earliest instant a call may be tried again.
     *
     * {@snippet :
     *
     * Instant retry = refusal.resumeAt();
     * }
     *
     * @return the instant.
     */
    public Instant resumeAt() {

        return resumeInstant;
    }
}
