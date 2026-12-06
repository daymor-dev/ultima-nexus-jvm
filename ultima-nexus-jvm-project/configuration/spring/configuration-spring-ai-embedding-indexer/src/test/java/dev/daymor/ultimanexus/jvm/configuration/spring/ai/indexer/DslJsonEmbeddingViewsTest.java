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

package dev.daymor.ultimanexus.jvm.configuration.spring.ai.indexer;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.application.contract.embedding.EmbeddingReprocessResult;
import dev.daymor.ultimanexus.jvm.application.contract.embedding.EmbeddingReprocessStarted;
import dev.daymor.ultimanexus.jvm.application.contract.job.RunProgress;
import dev.daymor.ultimanexus.jvm.application.contract.job.RunRef;
import dev.daymor.ultimanexus.jvm.application.contract.job.RunReport;
import dev.daymor.ultimanexus.jvm.infrastructure.ai.indexer.IndexStatus;
import dev.daymor.ultimanexus.jvm.infrastructure.ai.indexer.IndexSweep;
import dev.daymor.ultimanexus.jvm.infrastructure.dsljson.serializer.DslJsonSerializer;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Proves every answer of the embedding routes can be written by DSL-JSON, which the route tests (Jackson) cannot see.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class DslJsonEmbeddingViewsTest {

    /** The collection name. */
    private static final String NAME = "tracks";

    /** A batch size. */
    private static final int BATCH = 20;

    /** Batches per run. */
    private static final int BATCHES = 5;

    /** Characters per text. */
    private static final int CHARS = 8000;

    /** The reason of an answer that found nothing to do. */
    private static final String NOTHING_TO_DO = "\"reason\":\"NOTHING_TO_DO\"";

    /** The framework's DSL-JSON serializer, with the converters an application gets from its auto-configuration. */
    private final DslJsonSerializer serializer = new DslJsonSerializer();

    private static String runField(final RunRef run) {

        return "\"run\":{\"id\":\"" + run.id() + "\"";
    }

    private String written(final Object value) {

        return new String(serializer.serialize(value), StandardCharsets.UTF_8);
    }

    @Test
    void shouldWriteTheSweepAndStatusAnswers() {

        assertThat(written(SweepView.of(IndexSweep.paused(NAME), RunFixtures.of(0)))).contains("\"reason\":\"PAUSED\"");
        assertThat(written(new IndexStatus(NAME, BATCH, BATCHES, 1, 0))).contains("\"pending\":1");
    }

    @Test
    void shouldWriteTheRunReferenceOfTheStartAnswersAndTheProgressReport() {

        final RunRef run = RunFixtures.of(2);

        assertThat(written(SweepView.of(IndexSweep.paused(NAME), run))).contains(runField(run))
            .contains("\"kind\":\"EMBEDDING\"");
        assertThat(written(EmbeddingReprocessStarted.of(EmbeddingReprocessResult.nothingToDo(1), run)))
            .contains(NOTHING_TO_DO)
            .contains(runField(run));

        final RunReport report = RunReport.of(run, RunProgress.notNeeded(Instant.EPOCH), null, Instant.EPOCH);

        assertThat(written(report)).contains("\"state\":\"NOT_NEEDED\"")
            .contains("\"messageKey\":\"ultima-nexus.run.state.not-needed\"")
            .contains("\"batches\":{\"planned\":0,\"done\":0,\"failed\":0}")
            .contains("\"timing\":{\"startedAt\":\"1970-01-01T00:00:00Z\"");
    }

    @Test
    void shouldWriteTheReprocessAnswerAndTheCollectionListing() {

        assertThat(written(EmbeddingReprocessResult.nothingToDo(1))).contains(NOTHING_TO_DO);
        assertThat(written(Map.of("collections", List.of(new CollectionView(NAME, 1, BATCH, BATCHES, CHARS, true)))))
            .contains("\"enabled\":true");
    }
}
