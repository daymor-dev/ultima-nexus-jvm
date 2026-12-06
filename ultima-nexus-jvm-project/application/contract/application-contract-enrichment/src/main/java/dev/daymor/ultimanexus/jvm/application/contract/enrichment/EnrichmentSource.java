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

package dev.daymor.ultimanexus.jvm.application.contract.enrichment;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.Flow;

/**
 * Declares one value that is filled in by the AI model in the background.
 *
 * <p>
 * The application owns what only it knows: which rows lack the value, which of their fields the model may see, the
 * instructions, the typed answer, and how a valid value is stored. The engine owns the rest: batching, the quota,
 * the job queue, retries, partial answers and restart safety. A batch first reads its context once
 * ({@link #context(List)}), and everything that needs it (the instructions, the validation, the store) receives it. A
 * source is a bean; declaring it is what turns the
 * enrichment on for its value.
 * </p>
 *
 * {@snippet :
 *
 * final class TagSource implements EnrichmentSource<TrackFacts, TagVocabulary, TagAnswer, TrackTags> {
 *
 *     public EnrichmentDefinition definition() {
 *
 *         return EnrichmentDefinition.of("track-tags", 1).withFields("title", "artist");
 *     }
 *
 *     // pending, stillPending, idOf, fields, context, contextRows, instructions, items, invalid, store, rejected
 * }
 * }
 *
 * @param  <I> the row, or the projection of it, that is enriched.
 * @param  <C> the context read once per batch: the data the prompt and the validation need beyond the rows
 *             themselves, for example a vocabulary; {@link NoContext} when there is none.
 * @param  <A> the typed answer the model returns for a whole batch.
 * @param  <R> the value for one row.
 * @author     Malcolm Rozé
 * @since      0.9.0
 */
public interface EnrichmentSource<I, C, A, R> {

    /**
     * Returns the declaration.
     *
     * {@snippet :
     *
     * String name = source.definition().name();
     * }
     *
     * @return the immutable definition.
     */
    EnrichmentDefinition definition();

    /**
     * Returns the type the model's answer is parsed into.
     *
     * {@snippet :
     *
     * Class<TagAnswer> type = source.answerType();
     * }
     *
     * @return the answer type.
     */
    Class<A> answerType();

    /**
     * Reads the rows that lack a value and are not in a rejection cool-off.
     *
     * <p>
     * This is the backfill sweep. It must return the same rows until they are stored or rejected.
     * </p>
     *
     * {@snippet :
     *
     * Flow.Publisher<TrackFacts> rows = source.pending(100);
     * }
     *
     * @param  limit the most rows to emit, oldest first.
     * @return       the rows.
     */
    Flow.Publisher<I> pending(int limit);

    /**
     * Reads, among the given identifiers, the rows that still lack a value.
     *
     * <p>
     * It is what makes a job safe to run twice: a batch run again after a restart asks the model only for these.
     * </p>
     *
     * {@snippet :
     *
     * Flow.Publisher<TrackFacts> rows = source.stillPending(List.of("1", "2"));
     * }
     *
     * @param  ids the identifiers of a queued batch.
     * @return     the rows of those that still lack a value.
     */
    Flow.Publisher<I> stillPending(List<String> ids);

    /**
     * Reads, among the given identifiers, those that name a row, whether it still lacks a value or not.
     *
     * <p>
     * It is what lets an enqueue by identifier tell a row that does not exist (a typed error) from a row that is
     * already enriched (nothing to do). An identifier that cannot name a row, for example one that is not a valid key
     * of the table, is left out rather than failing the read.
     * </p>
     *
     * {@snippet :
     *
     * Flow.Publisher<String> known = source.existing(List.of("1", "2"));
     * }
     *
     * @param  ids the identifiers asked for, each matching {@code [A-Za-z0-9._:@-]{1,100}}.
     * @return     the identifiers among them that name a row, in any order.
     */
    Flow.Publisher<String> existing(List<String> ids);

    /**
     * Returns the identifier of a row, at most 100 characters.
     *
     * {@snippet :
     *
     * String id = source.idOf(row);
     * }
     *
     * @param  row the row.
     * @return     its identifier.
     */
    String idOf(I row);

    /**
     * Returns the values of a row the model may see.
     *
     * <p>
     * Every key must be one of {@link EnrichmentDefinition#fields()}; the engine refuses the batch otherwise, so a
     * field added to the row class later is never sent by accident.
     * </p>
     *
     * {@snippet :
     *
     * Map<String, String> sent = source.fields(row);
     * }
     *
     * @param  row the row.
     * @return     the allowed values by field name.
     */
    Map<String, String> fields(I row);

    /**
     * Reads the context of a batch, once, before the prompt is built.
     *
     * <p>
     * It is where data the prompt and the validation depend on is read, for example the tags that exist in the
     * library. It must emit exactly one value; an error, or no value, fails the attempt without calling the model (an
     * error is retried with the job's backoff, no value is a defect of the source and is not retried).
     * </p>
     *
     * {@snippet :
     *
     * Flow.Publisher<TagVocabulary> vocabulary = source.context(rows);
     * }
     *
     * @param  rows the rows of the batch, those that still lack a value.
     * @return      a publisher emitting the context.
     */
    Flow.Publisher<C> context(List<I> rows);

    /**
     * Returns the reference rows the model sees next to the batch, for example the artists already known.
     *
     * <p>
     * They are sent under the same rules as the batch rows: only the declared fields, escaped, each value cut to
     * {@link EnrichmentDefinition#maxFieldChars()}, at most {@link EnrichmentDefinition#maxContextRows()} rows and
     * {@link EnrichmentDefinition#maxContextChars()} characters, with the rest left out. They are context only: the
     * model is told not to answer for them, an answer for one is dropped, and they are never validated, stored or
     * reported.
     * </p>
     *
     * {@snippet :
     *
     * List<ArtistRow> known = source.contextRows(context);
     * }
     *
     * @param  context the context of the batch.
     * @return         the reference rows, empty when there are none.
     */
    List<I> contextRows(C context);

    /**
     * Returns the instructions of the prompt for a batch.
     *
     * {@snippet :
     *
     * String system = source.instructions(context);
     * }
     *
     * @param  context the context of the batch.
     * @return         the instructions; the engine appends its own rules for the untrusted data block.
     */
    String instructions(C context);

    /**
     * Splits a batch answer into one value per row.
     *
     * {@snippet :
     *
     * List<EnrichedItem<TrackTags>> items = source.items(answer);
     * }
     *
     * @param  answer the parsed answer.
     * @return        the values with the identifiers the model gave.
     */
    List<EnrichedItem<R>> items(A answer);

    /**
     * Validates a value the model gave for a row.
     *
     * <p>
     * The provider does not enforce lengths, ranges or vocabularies; this is where they are checked.
     * </p>
     *
     * {@snippet :
     *
     * Optional<String> problem = source.invalid(context, row, value);
     * }
     *
     * @param  context the context of the batch.
     * @param  row     the row.
     * @param  value   the value.
     * @return         the reason it is unacceptable, empty when it is acceptable.
     */
    Optional<String> invalid(C context, I row, R value);

    /**
     * Stores a valid value and marks the row as no longer pending.
     *
     * <p>
     * It must be an upsert keyed by the row: after an interrupted run the engine may store a row twice.
     * </p>
     *
     * {@snippet :
     *
     * Flow.Publisher<Void> done = source.store(context, row, value, stamp);
     * }
     *
     * @param  context the context of the batch.
     * @param  row     the row.
     * @param  value   the valid value.
     * @param  stamp   the model, prompt version and instant to store beside the value.
     * @return         a publisher completing when the value is stored.
     */
    Flow.Publisher<Void> store(C context, I row, R value, EnrichmentStamp stamp);

    /**
     * Records the rows that got no stored value, so {@link #pending(int)} leaves them alone for a while.
     *
     * {@snippet :
     *
     * Flow.Publisher<Void> done = source.rejected(List.of(new Rejection("1", Rejection.Reason.UNANSWERED, "")));
     * }
     *
     * @param  rejections the rows and why; never empty.
     * @return            a publisher completing when they are recorded.
     */
    Flow.Publisher<Void> rejected(List<Rejection> rejections);

    /**
     * Returns what lets the AI redo rows that already have a value, empty when the source does not offer it.
     *
     * <p>
     * A source that returns a {@link Reprocessing} accepts an explicit {@link ReprocessRequest}; one that does not
     * has such a request refused with {@link EnrichmentRequestException.Reason#NOT_REPROCESSABLE}, never silently
     * ignored.
     * </p>
     *
     * {@snippet :
     *
     * Optional<Reprocessing<TrackFacts>> reprocessing = source.reprocessing();
     * }
     *
     * @return the reprocessing, empty by default.
     */
    default Optional<Reprocessing<I>> reprocessing() {

        return Optional.empty();
    }
}
