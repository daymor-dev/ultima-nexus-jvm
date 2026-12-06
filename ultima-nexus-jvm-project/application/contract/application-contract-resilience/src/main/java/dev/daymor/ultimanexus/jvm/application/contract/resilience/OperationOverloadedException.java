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

package dev.daymor.ultimanexus.jvm.application.contract.resilience;

import java.io.Serial;
import java.time.Duration;
import java.util.Objects;

import org.jspecify.annotations.Nullable;

/**
 * Thrown when a guarded operation cannot admit a call — the bulkhead is full
 * and no permit became available within the policy's acquire timeout, so the
 * call is shed rather than queued indefinitely.
 *
 * <p>
 * Shedding is a deliberate, healthy response to saturation: refusing work the
 * service cannot start promptly keeps latency bounded for the calls it did
 * admit, instead of letting an unbounded queue push every caller past its own
 * deadline. A transport maps this to a retryable "temporarily unavailable"
 * response — {@code 503} with a {@code Retry-After} hint over HTTP — because
 * the same call is expected to succeed once load subsides.
 * </p>
 *
 * <p>
 * The exception carries the {@link #getPolicyName() policy} that shed the call and
 * the {@link #getRetryAfter() retry hint} a transport advertises, but deliberately
 * not the operation's arguments or the caller's identity — a saturation signal
 * must be safe to log at volume.
 * </p>
 *
 * {@snippet :
 *
 * try {
 *
 *     gate.call(policy, operation);
 * } catch (OperationOverloadedException e) {
 *
 *     log.warn("shed by policy {}", e.getPolicyName());
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    ResilienceGate
 * @see    ResiliencePolicy
 * @since  0.9.0
 */
public class OperationOverloadedException extends RuntimeException {

    @Serial
    private static final long serialVersionUID = 7_314_882_005_611_940_733L;

    /** The name of the policy that shed the call. */
    private final String policyName;

    /** How long a caller should wait before retrying. */
    private final Duration retryAfter;

    /**
     * Constructs the exception for a call shed by the named policy.
     *
     * @param policyName the policy that shed the call.
     * @param retryAfter the hint a transport advertises to the caller.
     */
    public OperationOverloadedException(final String policyName, final Duration retryAfter) {

        this(policyName, retryAfter, null);
    }

    /**
     * Constructs the exception for a call shed by the named policy, keeping the
     * cause that ended the wait.
     *
     * @param policyName the policy that shed the call.
     * @param retryAfter the hint a transport advertises to the caller.
     * @param cause      what ended the wait for a permit, or {@code null} when
     *                   the acquire timeout simply expired.
     */
    public OperationOverloadedException(
        final String policyName, final Duration retryAfter, final @Nullable Throwable cause) {

        super("Operation temporarily unavailable", cause);
        this.policyName = Objects.requireNonNull(policyName, "policyName");
        this.retryAfter = Objects.requireNonNull(retryAfter, "retryAfter");
    }

    /**
     * The name of the policy whose concurrency limit shed this call.
     *
     * @return the policy name; never blank
     */
    public String getPolicyName() {

        return policyName;
    }

    /**
     * How long a caller should wait before retrying the shed call.
     *
     * @return the retry hint; never {@code null}
     */
    public Duration getRetryAfter() {

        return retryAfter;
    }
}
