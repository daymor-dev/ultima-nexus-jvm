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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.web.exception;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;

import dev.daymor.ultimanexus.jvm.application.contract.file.FileStorageException;
import dev.daymor.ultimanexus.jvm.application.contract.file.StoredObjectNotFoundException;
import dev.daymor.ultimanexus.jvm.application.exception.SafeMessage;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link MissingStoredObjectProblems}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class MissingStoredObjectProblemsTest {

    /** The store detail that must never reach the caller. */
    private static final String STORE_DETAIL = "Object not found (bucket 'private-bucket', key 'a/b/c')";

    private static StoredObjectNotFoundException missing() {

        return new StoredObjectNotFoundException(STORE_DETAIL, new IllegalStateException("gone"));
    }

    @Test
    void shouldAnswerNotFoundWhenObjectIsMissing() {

        final ProblemDetail problem = MissingStoredObjectProblems.classify(missing()).orElseThrow();

        assertThat(problem.getStatus()).isEqualTo(HttpStatus.NOT_FOUND.value());
    }

    @Test
    void shouldCarryTheFrameworkNotFoundBodyWhenObjectIsMissing() {

        final ProblemDetail problem = MissingStoredObjectProblems.classify(missing()).orElseThrow();

        assertThat(problem.getDetail()).isEqualTo(SafeMessage.NOT_FOUND);
        assertThat(problem.getTitle()).isEqualTo(SafeMessage.NOT_FOUND_CODE);
    }

    @Test
    void shouldAnswerNotFoundWhenMissingObjectIsWrapped() {

        final RuntimeException wrapped = new IllegalStateException("proxy", missing());

        assertThat(MissingStoredObjectProblems.classify(wrapped)).isPresent();
    }

    @Test
    void shouldLeaveOtherStorageFailuresUnclassified() {

        assertThat(MissingStoredObjectProblems.classify(new FileStorageException("Failed to read object"))).isEmpty();
    }

    @Test
    void shouldBeReachedFromTheUnhandledFailureClassifier() {

        assertThat(UnhandledFailureProblems.classify(missing())).isPresent();
    }
}
