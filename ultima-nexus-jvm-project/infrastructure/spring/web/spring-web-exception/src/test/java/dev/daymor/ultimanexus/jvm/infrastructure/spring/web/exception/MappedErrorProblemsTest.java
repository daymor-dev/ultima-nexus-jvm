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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.web.exception;

import org.junit.jupiter.api.Test;
import org.springframework.http.ProblemDetail;

import dev.daymor.ultimanexus.jvm.application.exception.ErrorMapping;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Proves a failure whose class carries {@link ErrorMapping} becomes the problem the mapping prescribes, with the
 * mapped wording and never the exception's own message.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class MappedErrorProblemsTest {

    /** The status of the mapping. */
    private static final int UNPROCESSABLE = 422;

    /** The code of the mapping. */
    private static final String CODE = "no_matching_tracks";

    /** The wording of the mapping. */
    private static final String WORDING = "No tracks matched.";

    /** What the exception carries and must not leak. */
    private static final String INTERNAL = "jdbc:postgresql://db-3/tracks refused";

    @Test
    void shouldBuildTheProblemTheMappingPrescribes() {

        final ProblemDetail problem = MappedErrorProblems.classify(new NoMatch()).orElseThrow();

        assertThat(problem.getStatus()).isEqualTo(UNPROCESSABLE);
        assertThat(problem.getTitle()).isEqualTo(CODE);
        assertThat(problem.getProperties()).containsEntry("code", CODE);
        assertThat(problem.getDetail()).isEqualTo(WORDING).doesNotContain("jdbc");
    }

    @Test
    void shouldBeEmptyWhenTheClassCarriesNoMapping() {

        assertThat(MappedErrorProblems.classify(new IllegalStateException(INTERNAL))).isEmpty();
    }

    @ErrorMapping(status = UNPROCESSABLE, code = CODE, message = WORDING)
    private static final class NoMatch extends RuntimeException {

        private static final long serialVersionUID = 1L;

        NoMatch() {

            super(INTERNAL);
        }
    }
}
