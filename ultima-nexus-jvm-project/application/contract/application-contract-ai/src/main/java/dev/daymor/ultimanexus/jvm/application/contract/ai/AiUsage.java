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

/**
 * Token counts a provider reports for one call.
 *
 * <p>
 * A count the provider did not report is {@code 0}; {@link #NONE} is the whole
 * record for a backend that reports no usage at all. Callers that govern a
 * quota should treat {@code 0} as "unknown" and fall back to their own
 * estimate.
 * </p>
 *
 * {@snippet :
 *
 * AiResponse<String> answer = port.completeWithUsage(prompt);
 *
 * long spent = answer.usage().totalTokens();
 * }
 *
 * @param  promptTokens     tokens in the request.
 * @param  completionTokens tokens in the answer.
 * @param  totalTokens      tokens billed for the call.
 * @author                  Malcolm Rozé
 * @see                     AiResponse
 * @since                   0.9.0
 */
public record AiUsage(int promptTokens, int completionTokens, int totalTokens) {

    /** The usage of a backend that reports none. */
    public static final AiUsage NONE = new AiUsage(0, 0, 0);

    /**
     * Rejects negative counts.
     */
    public AiUsage {

        if (promptTokens < 0 || completionTokens < 0 || totalTokens < 0) {

            throw new IllegalArgumentException("token counts must not be negative");
        }
    }

    /**
     * Creates a usage whose total is the sum of both parts.
     *
     * @param  promptTokens     tokens in the request.
     * @param  completionTokens tokens in the answer.
     * @return                  the usage.
     */
    public static AiUsage of(final int promptTokens, final int completionTokens) {

        return new AiUsage(promptTokens, completionTokens, promptTokens + completionTokens);
    }
}
