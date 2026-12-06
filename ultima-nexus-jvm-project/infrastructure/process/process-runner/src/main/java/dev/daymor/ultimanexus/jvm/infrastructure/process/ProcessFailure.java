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

package dev.daymor.ultimanexus.jvm.infrastructure.process;

import java.io.Serial;

/**
 * Signals that a program could not be run to the end, and why.
 *
 * <p>
 * A program that ran and exited unsuccessfully is not a failure of this kind: it is a {@link ProcessResult}
 * whose caller decides what the exit means. This is for the run itself going wrong, which a caller has to
 * tell apart — a program not installed is the deployment's fault, one that outlived its timeout is the
 * input's — so the {@link Reason} is carried as a value rather than left in the text.
 * </p>
 *
 * {@snippet :
 *
 * try {
 *
 *     ProcessResult result = runner.run(command, workDirectory);
 * } catch (ProcessFailure failure) {
 *
 *     boolean deploymentsFault = failure.reason() == ProcessFailure.Reason.NOT_STARTED;
 * }
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class ProcessFailure extends RuntimeException {

    /** Fixed rather than generated: this is never serialised, but a {@code Throwable} is serializable. */
    @Serial
    private static final long serialVersionUID = 1L;

    /** What went wrong. */
    private final Reason failureReason;

    /**
     * Creates the failure.
     *
     * @param reason  what went wrong.
     * @param message what went wrong, in a sentence naming the program.
     * @param cause   the underlying failure.
     */
    public ProcessFailure(final Reason reason, final String message, final Throwable cause) {

        super(message, cause);
        this.failureReason = reason;
    }

    /**
     * Creates the failure when nothing underlies it but the run itself.
     *
     * @param reason  what went wrong.
     * @param message what went wrong, in a sentence naming the program.
     */
    public ProcessFailure(final Reason reason, final String message) {

        super(message);
        this.failureReason = reason;
    }

    /**
     * What went wrong.
     *
     * {@snippet :
     *
     * boolean deploymentsFault = failure.reason() == ProcessFailure.Reason.NOT_STARTED;
     * }
     *
     * @return the reason.
     */
    public Reason reason() {

        return failureReason;
    }

    /**
     * The ways a run can fail to reach the end, or reach it refusing its input.
     *
     * @author Malcolm Rozé
     * @since  0.9.0
     */
    public enum Reason {

        /** The program could not be started — almost always one not installed where it was named. */
        NOT_STARTED,

        /** The program outlived the timeout and was killed. */
        TIMED_OUT,

        /** The waiting thread was interrupted; the program was killed and the interrupt flag is set again. */
        INTERRUPTED,

        /** A file the run collects its output in could not be created, read, or handed to the program. */
        WORKING_FILES,

        /** The program ran to the end and reported, by its exit status, that it could not do its work. */
        REFUSED
    }
}
