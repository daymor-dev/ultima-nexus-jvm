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

package dev.daymor.ultimanexus.jvm.infrastructure.ai.enrichment;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.enrichment.EnrichmentDefinition;
import dev.daymor.ultimanexus.jvm.application.contract.enrichment.Rejection;
import dev.daymor.ultimanexus.jvm.application.contract.job.Job;
import dev.daymor.ultimanexus.jvm.application.contract.job.JobRequest;
import dev.daymor.ultimanexus.jvm.application.contract.job.JobState;
import dev.daymor.ultimanexus.jvm.application.contract.job.NonRetryableJobException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * The per-batch context: read once, used for the instructions and the validation, and the reference rows sent next to
 * the batch but never enriched.
 */
@DisplayName("EnrichmentEngine context")
class EnrichmentContextTest {

    /** The source name. */
    private static final String NAME = "genres";

    /** The instant of the tests. */
    private static final Instant NOW = Instant.parse("2026-11-03T12:00:00Z");

    /** The clock. */
    private static final Clock CLOCK = Clock.fixed(NOW, ZoneOffset.UTC);

    /** The first row. */
    private static final String FIRST = "a";

    /** The second row. */
    private static final String SECOND = "b";

    /** The third row. */
    private static final String THIRD = "c";

    /** The title of the first row. */
    private static final String ONE = "One";

    /** The title of the second row. */
    private static final String TWO = "Two";

    /** The title of the third row. */
    private static final String THREE = "Three";

    /** A batch of the first row. */
    private static final String PAYLOAD_A = "2|a";

    /** A batch of the first two rows. */
    private static final String PAYLOAD_AB = "2|a,b";

    /** A batch of three rows. */
    private static final String PAYLOAD_ABC = "2|a,b,c";

    /** A genre in the default vocabulary. */
    private static final String JAZZ = "jazz";

    /** A genre in the default vocabulary. */
    private static final String ROCK = "rock";

    /** A genre outside the default vocabulary. */
    private static final String POLKA = "polka";

    /** The reason the fake source gives for a genre outside its vocabulary. */
    private static final String NOT_IN_VOCABULARY = "not in the vocabulary";

    /** The id of a reference row. */
    private static final String KNOWN = "known1";

    /** The title of the reference row. */
    private static final String KNOWN_TITLE = "Known title";

    /** A field the source did not declare. */
    private static final String EMAIL = "email";

    /** A value that must never be sent. */
    private static final String ADDRESS = "someone@example.com";

    /** The queue. */
    private final FakeQueue queue = new FakeQueue();

    /** The source. */
    private final FakeSource source
        = new FakeSource(EnrichmentDefinition.of(NAME, 2).withFields(FakeSource.TITLE).withBatchSize(5));

    private EnrichmentEngine engine(final FakeSource declared, final ScriptedAi model) {

        return new EnrichmentEngine(List.of(declared), model, queue, () -> Mono.just(Allowance.unlimited()), CLOCK);
    }

    private EnrichmentEngine engine(final ScriptedAi model) {

        return engine(source, model);
    }

    private static Job job(final String payload) {

        return new Job("1", JobRequest.of(EnrichmentEngine.JOB_KIND, NAME, payload), JobState.RUNNING, 1, null, NOW,
            NOW);
    }

    private static ScriptedAi answering(final Answer.Tag... tags) {

        return new ScriptedAi(prompt -> Mono.just(new Answer(List.of(tags))));
    }

    @Test
    @DisplayName("should read the context once for the batch, not once per row")
    void shouldReadTheContextOnceWhenTheBatchHasSeveralRows() {

        source.row(FIRST, ONE).row(SECOND, TWO).row(THIRD, THREE);

        engine(answering(new Answer.Tag(FIRST, JAZZ))).run(job(PAYLOAD_ABC)).block();

        assertThat(source.control().readCount()).isEqualTo(1);
    }

    @Test
    @DisplayName("should not read the context when nothing in the batch is pending")
    void shouldNotReadTheContextWhenNothingIsPending() {

        engine(answering()).run(job(PAYLOAD_A)).block();

        assertThat(source.control().readCount()).isZero();
    }

    @Test
    @DisplayName("should build the instructions from the context")
    void shouldBuildTheInstructionsFromTheContext() {

        source.row(FIRST, ONE);
        source.control().accepting(JAZZ, ROCK);
        final ScriptedAi model = answering(new Answer.Tag(FIRST, JAZZ));

        engine(model).run(job(PAYLOAD_A)).block();

        assertThat(model.prompts().get(0).system()).startsWith("Pick a genre from: jazz, rock")
            .endsWith(PromptBuilder.RULES);
    }

    @Test
    @DisplayName("should validate with the context of the batch, not with a fixed list")
    void shouldValidateWithTheContextWhenTheVocabularyChanges() {

        source.row(FIRST, ONE).row(SECOND, TWO);
        source.control().accepting(POLKA);

        engine(answering(new Answer.Tag(FIRST, POLKA), new Answer.Tag(SECOND, JAZZ))).run(job(PAYLOAD_AB)).block();

        assertThat(source.stored()).containsOnlyKeys(FIRST);
        assertThat(source.rejections())
            .containsExactly(new Rejection(SECOND, Rejection.Reason.INVALID, NOT_IN_VOCABULARY));
    }

    @Test
    @DisplayName("should fail the attempt, retryably and without calling the model, when the context step fails")
    void shouldFailTheAttemptWhenTheContextFails() {

        source.row(FIRST, ONE);
        source.control().failing(new IllegalStateException("database down"));
        final ScriptedAi model = answering(new Answer.Tag(FIRST, JAZZ));

        assertThatThrownBy(() -> engine(model).run(job(PAYLOAD_A)).block()).isInstanceOf(IllegalStateException.class)
            .isNotInstanceOf(NonRetryableJobException.class);
        assertThat(model.prompts()).isEmpty();
        assertThat(source.stored()).isEmpty();
        assertThat(source.rejections()).isEmpty();
    }

    @Test
    @DisplayName("should refuse a source whose context step emits nothing, not retryably")
    void shouldRefuseSourceWhoseContextIsEmpty() {

        source.row(FIRST, ONE);
        source.control().silent();
        final ScriptedAi model = answering(new Answer.Tag(FIRST, JAZZ));

        assertThatThrownBy(() -> engine(model).run(job(PAYLOAD_A)).block())
            .isInstanceOf(NonRetryableJobException.class);
        assertThat(model.prompts()).isEmpty();
    }

    @Test
    @DisplayName("should send the reference rows after the heading, and never enrich, store or report them")
    void shouldSendReferenceRowsButNeverEnrichThem() {

        source.row(FIRST, ONE);
        source.control().reference(KNOWN, KNOWN_TITLE);
        final ScriptedAi model = answering(new Answer.Tag(FIRST, JAZZ), new Answer.Tag(KNOWN, ROCK));

        engine(model).run(job(PAYLOAD_A)).block();

        assertThat(model.prompts().get(0).user()).contains(PromptBuilder.REFERENCE_HEADING)
            .contains("{\"id\":\"known1\",\"title\":\"Known title\"}");
        assertThat(model.prompts().get(0).system()).contains("REFERENCE");
        assertThat(source.stored()).containsOnlyKeys(FIRST);
        assertThat(source.rejections()).isEmpty();
    }

    @Test
    @DisplayName("should refuse an undeclared field on a reference row and send nothing")
    void shouldSendNothingWhenReferenceRowOffersUndeclaredField() {

        final FakeSource leaky = new FakeSource(EnrichmentDefinition.of(NAME, 2).withFields(FakeSource.TITLE)) {

            @Override
            public Map<String, String> fields(final String row) {

                if (row.startsWith("known")) {

                    return Map.of(TITLE, "T", EMAIL, ADDRESS);
                }
                return super.fields(row);
            }
        };
        leaky.row(FIRST, ONE);
        leaky.control().reference(KNOWN, "Known");
        final ScriptedAi model = answering(new Answer.Tag(FIRST, JAZZ));
        final EnrichmentEngine leaking
            = new EnrichmentEngine(List.of(leaky), model, queue, () -> Mono.just(Allowance.unlimited()), CLOCK);

        assertThatThrownBy(() -> leaking.run(job(PAYLOAD_A)).block()).isInstanceOf(NonRetryableJobException.class);
        assertThat(model.prompts()).isEmpty();
    }
}
