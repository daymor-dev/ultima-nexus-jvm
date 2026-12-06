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

package dev.daymor.ultimanexus.jvm.infrastructure.ai.quota;

import java.time.Duration;
import java.util.Objects;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.application.contract.ai.AiCompletionPort;
import dev.daymor.ultimanexus.jvm.application.contract.ai.AiPrompt;
import dev.daymor.ultimanexus.jvm.application.contract.ai.AiResponse;
import dev.daymor.ultimanexus.jvm.application.contract.ai.AiStructuredPort;
import dev.daymor.ultimanexus.jvm.application.contract.ai.GovernedPort;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.CallBlocking;

/**
 * The completion and structured ports behind the quota governor.
 *
 * <p>
 * Implements the same ports as the client it wraps, so an application keeps
 * injecting {@link AiCompletionPort} and {@link AiStructuredPort}. The model of
 * the prompt passed in is ignored: the governor picks one of the chain. The
 * methods block the calling thread until the call is admitted and answered, so
 * a reactive application injects the reactive ports (which run on a worker
 * scheduler) instead of calling these from an event loop.
 * </p>
 *
 * <p>
 * The wait is bounded, quota admission included: a call that is not answered
 * within {@code ultima-nexus.call.timeout} (two minutes by default), or within the
 * timeout given to the constructor, fails with a
 * {@link dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.CallBlockingException}.
 * </p>
 *
 * {@snippet :
 *
 * AiStructuredPort port = new GovernedChatPort(calls, rawCompletion, rawStructured);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class GovernedChatPort implements AiCompletionPort, AiStructuredPort, GovernedPort {

    /** The governor-backed runner. */
    private final GovernedCalls calls;

    /** The client called for free text. */
    private final AiCompletionPort completion;

    /** The client called for typed answers. */
    private final AiStructuredPort structured;

    /** The longest a call waits, or {@code null} for the configured default. */
    private final @Nullable Duration timeout;

    /**
     * Creates the governed ports.
     *
     * @param governedCalls the governor-backed runner.
     * @param rawCompletion the client to call for free text.
     * @param rawStructured the client to call for typed answers.
     */
    public GovernedChatPort(
        final GovernedCalls governedCalls, final AiCompletionPort rawCompletion, final AiStructuredPort rawStructured) {

        this(governedCalls, rawCompletion, rawStructured, null);
    }

    /**
     * Creates the governed ports with their own call timeout.
     *
     * @param governedCalls the governor-backed runner.
     * @param rawCompletion the client to call for free text.
     * @param rawStructured the client to call for typed answers.
     * @param callTimeout   the longest one call waits, or {@code null} for {@code ultima-nexus.call.timeout}.
     */
    public GovernedChatPort(
        final GovernedCalls governedCalls, final AiCompletionPort rawCompletion, final AiStructuredPort rawStructured,
        final @Nullable Duration callTimeout) {

        this.calls = governedCalls;
        this.completion = rawCompletion;
        this.structured = rawStructured;
        this.timeout = callTimeout;
    }

    @Override
    public String complete(final AiPrompt prompt) {

        return completeWithUsage(prompt).value();
    }

    @Override
    public <T> T complete(final AiPrompt prompt, final Class<T> type) {

        return completeWithUsage(prompt, type).value();
    }

    @Override
    public AiResponse<String> completeWithUsage(final AiPrompt prompt) {

        return Objects.requireNonNull(CallBlocking.await("the AI completion",
            calls.chat(prompt, AiNeed.TEXT, String.class, completion::completeWithUsage),
            CallBlocking.orDefault(timeout)));
    }

    @Override
    public <T> AiResponse<T> completeWithUsage(final AiPrompt prompt, final Class<T> type) {

        return Objects.requireNonNull(CallBlocking.await("the structured AI completion",
            calls.chat(prompt, AiNeed.STRUCTURED, type, chosen -> structured.completeWithUsage(chosen, type)),
            CallBlocking.orDefault(timeout)));
    }

    @Override
    public <P> P ungoverned(final Class<P> port) {

        if (port == AiCompletionPort.class) {

            return port.cast(completion);
        }

        if (port == AiStructuredPort.class) {

            return port.cast(structured);
        }
        throw new IllegalArgumentException(port.getName() + " is not a port this bean governs.");
    }
}
