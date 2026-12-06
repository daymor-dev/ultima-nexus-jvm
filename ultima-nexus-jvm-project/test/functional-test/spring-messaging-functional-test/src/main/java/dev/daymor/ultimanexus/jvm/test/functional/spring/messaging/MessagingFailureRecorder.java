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

package dev.daymor.ultimanexus.jvm.test.functional.spring.messaging;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

import org.springframework.core.NestedExceptionUtils;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageHandler;
import org.springframework.messaging.support.ErrorMessage;

/**
 * Records every failure a message consumer reports, so a functional test can
 * prove each command it sends was accepted rather than only observing that
 * nothing changed.
 *
 * <p>
 * A consumer that throws does not fail the sender: the binder retries the
 * command, then hands the exhausted failure to the application's
 * {@code errorChannel} and moves on. Without this recorder a rejected command
 * (an update whose payload lacks the target id, a refused state change) looks
 * exactly like one that changed nothing observable, so a suite asserting only
 * "one row remains" passes whether or not the command ran. The test binder
 * dispatches on the sending thread, so every failure of a command is recorded
 * before {@code send} returns.
 * </p>
 *
 * {@snippet :
 * recorder.clear();
 * input.send(MessageBuilder.withPayload(message).build(), "orderUpdate-in-0");
 * assert recorder.failures().isEmpty(): recorder.describe();
 * }
 *
 * @author Malcolm Rozé
 * @see    MessagingFailureRecorderTestConfig
 * @since  0.9.0
 */
public class MessagingFailureRecorder implements MessageHandler {

    /** The failures received so far, in arrival order. */
    private final List<Throwable> received = new CopyOnWriteArrayList<>();

    /**
     * Records the failure an {@link ErrorMessage} carries; any other message on
     * the error channel is recorded as an unexpected failure of its own.
     *
     * @param message the message published on the error channel
     */
    @Override
    public void handleMessage(final Message<?> message) {

        if (message instanceof final ErrorMessage error) {

            received.add(error.getPayload());
        } else {

            received.add(new IllegalStateException("Unexpected error-channel message: " + message));
        }
    }

    /**
     * Returns the failures recorded since the last {@link #clear()}.
     *
     * @return the recorded failures, in arrival order
     */
    public List<Throwable> failures() {

        return List.copyOf(received);
    }

    /**
     * Describes the recorded failures by their deepest cause, the message a
     * reader needs to see why a command was refused.
     *
     * @return one line per failure, or {@code "no failure"}
     */
    public String describe() {

        if (received.isEmpty()) {

            return "no failure";
        }
        final StringBuilder description = new StringBuilder();

        for (final Throwable failure: received) {

            description.append(System.lineSeparator()).append(rootCause(failure));
        }
        return description.toString();
    }

    /**
     * Clears the recorded failures, so a check observes only the failures of
     * the next command.
     */
    public void clear() {

        received.clear();
    }

    private static String rootCause(final Throwable failure) {

        final Throwable cause = NestedExceptionUtils.getMostSpecificCause(failure);

        return cause.getClass().getSimpleName() + ": " + cause.getMessage();
    }
}
