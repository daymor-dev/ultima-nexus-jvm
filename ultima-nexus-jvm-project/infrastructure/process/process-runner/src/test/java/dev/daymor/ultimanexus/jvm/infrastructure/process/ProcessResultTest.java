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

import java.util.List;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link ProcessResult}: what counts as success, and how much of the diagnostics is kept.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ProcessResultTest {

    /** What a program that printed nothing to its standard output left there. */
    private static final String NOTHING = "";

    /** An exit status reporting failure. */
    private static final int FAILED = 1;

    /** A bound the short diagnostic fits well within. */
    private static final int ROOMY = 100;

    /** A bound that keeps only the last words of the long diagnostic. */
    private static final int TIGHT = 10;

    @Test
    void shouldSucceedOnlyWhenTheExitStatusIsZero() {

        final List<ProcessResult> results
            = List.of(new ProcessResult(0, NOTHING, NOTHING), new ProcessResult(FAILED, NOTHING, NOTHING));

        assertThat(results).extracting(ProcessResult::succeeded).containsExactly(true, false);
    }

    @Test
    void shouldKeepTheWholeDiagnosticsStrippedWhenTheyFitTheBound() {

        final ProcessResult result = new ProcessResult(FAILED, NOTHING, "  Invalid data found  \n");

        assertThat(result.diagnosticsTail(ROOMY)).isEqualTo("Invalid data found");
    }

    /** The reason a program gave up is printed last, so the end is what is kept, marked as cut. */
    @Test
    void shouldKeepOnlyTheEndMarkedAsCutWhenTheDiagnosticsExceedTheBound() {

        final ProcessResult result = new ProcessResult(FAILED, NOTHING, "header lines, then the reason\n");

        assertThat(result.diagnosticsTail(TIGHT)).isEqualTo("…the reason");
    }
}
