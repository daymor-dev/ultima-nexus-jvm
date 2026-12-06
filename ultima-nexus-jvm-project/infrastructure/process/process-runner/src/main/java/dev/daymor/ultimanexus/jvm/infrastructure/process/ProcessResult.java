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

/**
 * What a program that ran to the end left behind: how it exited, and what it printed.
 *
 * {@snippet :
 *
 * ProcessResult result = runner.run(List.of("ffmpeg", "-version"), workDirectory);
 *
 * if (!result.succeeded()) {
 *
 *     throw new IllegalStateException("ffmpeg failed: " + result.diagnosticsTail(400));
 * }
 * }
 *
 * @param  exitStatus  the program's exit status; {@code 0} is success.
 * @param  output      everything it wrote to its standard output.
 * @param  diagnostics everything it wrote to its standard error.
 * @author             Malcolm Rozé
 * @since              0.9.0
 */
public record ProcessResult(int exitStatus, String output, String diagnostics) {

    /** Marks a tail that had its beginning cut off. */
    private static final String CUT = "…";

    /**
     * Whether the program reported success.
     *
     * {@snippet :
     *
     * boolean converted = result.succeeded();
     * }
     *
     * @return whether the exit status is {@code 0}.
     */
    public boolean succeeded() {

        return exitStatus == 0;
    }

    /**
     * The end of the diagnostics, bounded.
     *
     * <p>
     * The end rather than the start, because a program such as ffmpeg prints the reason it gave up last. A
     * tail that was cut starts with an ellipsis, one character beyond the bound.
     * </p>
     *
     * {@snippet :
     *
     * String reason = result.diagnosticsTail(400);
     * }
     *
     * @param  maxLength how many characters of the diagnostics to keep at most.
     * @return           the diagnostics without surrounding whitespace, cut to their last {@code maxLength}
     *                   characters.
     */
    public String diagnosticsTail(final int maxLength) {

        final String trimmed = diagnostics.strip();

        if (trimmed.length() <= maxLength) {

            return trimmed;
        }

        return CUT + trimmed.substring(trimmed.length() - maxLength);
    }
}
