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

/**
 * An AI call that cannot be served at all: no model is configured, or no model
 * of the chain has the capability the call needs.
 *
 * <p>
 * Unlike {@link QuotaExhausted} this does not pass with time. A deployment
 * without a provider key is a normal state: the application starts and answers
 * every AI request with this refusal instead of crashing.
 * </p>
 *
 * {@snippet :
 *
 * try {
 *
 *     return structuredPort.complete(prompt, Verdict.class);
 * } catch (AiUnavailable refusal) {
 *
 *     return Verdict.UNKNOWN;
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    QuotaExhausted
 * @since  0.9.0
 */
public final class AiUnavailable extends RuntimeException {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * Creates the refusal.
     *
     * @param message what is missing.
     */
    public AiUnavailable(final String message) {

        super(message);
    }
}
