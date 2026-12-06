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

package dev.daymor.ultimanexus.jvm.application.contract.batch;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for the source-agnostic batch contracts.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class BatchContractTest {

    /** Sample job name. */
    private static final String JOB = "customerImport";

    /** Sample parameter name. */
    private static final String CHUNK = "chunk";

    /** Sample read count. */
    private static final long READ_COUNT = 10L;

    /** Sample write count. */
    private static final long WRITE_COUNT = 9L;

    @Test
    void shouldDefensivelyCopyParametersWhenBuildingRequest() {

        final Map<String, String> source = new LinkedHashMap<>();
        source.put(CHUNK, "100");
        final BatchJobRequest request = new BatchJobRequest(JOB, source);

        source.put("mutated", "later");

        assertThat(request.parameters()).containsExactly(Map.entry(CHUNK, "100"));
    }

    @Test
    void shouldRejectMutationOfRequestParameters() {

        final BatchJobRequest request = BatchJobRequest.of(JOB);

        assertThatThrownBy(() -> request.parameters().put("x", "y")).isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void shouldCarryCountsWhenBuildingResult() {

        final UUID jobId = UUID.randomUUID();
        final BatchJobResult result = new BatchJobResult(jobId, "COMPLETED", READ_COUNT, WRITE_COUNT);

        assertThat(result.jobId()).isEqualTo(jobId);
        assertThat(result.readCount()).isEqualTo(READ_COUNT);
        assertThat(result.writeCount()).isEqualTo(WRITE_COUNT);
    }
}
