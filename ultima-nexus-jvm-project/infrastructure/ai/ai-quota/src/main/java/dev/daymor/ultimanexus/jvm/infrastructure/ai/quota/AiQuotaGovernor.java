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

package dev.daymor.ultimanexus.jvm.infrastructure.ai.quota;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;

import org.jspecify.annotations.Nullable;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.ai.AiUnavailable;
import dev.daymor.ultimanexus.jvm.application.contract.ai.QuotaExhausted;

/**
 * Decides which model a call goes to, and when, so a free tier is never exceeded.
 *
 * <p>
 * Chat calls walk the configured chain in order and take the first model that is not blocked, has a minute-token
 * budget, a request slot within {@code maxWait}, a day budget under {@code rpd * safetyMargin} and the capability
 * the call needs. A model that cannot serve the call is skipped, never retried in the same pass. Only when every
 * model of the chain is out does the call fail with {@link QuotaExhausted}, resuming at the earliest instant any
 * model opens again. Embeddings never leave their one model: vectors of different models are not comparable.
 * </p>
 *
 * <p>
 * Each model has its own counters (the ledger row of model and day), its own request spacing and its own 429
 * block. A 429 below the configured daily cap means the configured limit is wrong and blocks that model to the
 * next midnight of the reset zone, with a WARN.
 * </p>
 *
 * {@snippet :
 *
 * AiQuotaGovernor governor = new AiQuotaGovernor(policy, new InMemoryAiUsageLedger(), Clock.systemUTC());
 *
 * Mono<Admission> slot = governor.admitChat(AiQuotaGovernor.estimateTokens(system, user), AiNeed.TEXT);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public class AiQuotaGovernor {

    /** How many characters count as one token. */
    private static final int CHARS_PER_TOKEN = 3;

    /** The size of a chain of one. */
    private static final int SINGLE = 1;

    /** The rules. */
    private final QuotaPolicy rules;

    /** The status reader. */
    private final QuotaReport reader;

    /** The per-model admission. */
    private final ModelAdmission admission;

    /** The counter updates. */
    private final LedgerUpdates updates;

    /** The persistent counters. */
    private final AiUsageLedger ledger;

    /** The clock. */
    private final Clock clock;

    /** The in-memory pace of each model. */
    private final RateGates gates = new RateGates();

    /**
     * Creates the governor.
     *
     * @param quotaPolicy the rules.
     * @param usageLedger the persistent counters.
     * @param timeSource  the clock; a test passes a fake one.
     */
    public AiQuotaGovernor(final QuotaPolicy quotaPolicy, final AiUsageLedger usageLedger, final Clock timeSource) {

        this.rules = quotaPolicy;
        this.ledger = usageLedger;
        this.clock = timeSource;
        this.reader = new QuotaReport(rules, ledger, clock);
        this.updates = new LedgerUpdates(rules, ledger, gates);
        this.admission = new ModelAdmission(rules, ledger, gates);
    }

    /**
     * Estimates the tokens of some texts at three characters a token, which errs towards over-counting.
     *
     * {@snippet :
     *
     * int tokens = AiQuotaGovernor.estimateTokens(system, user);
     * }
     *
     * @param  texts the texts; {@code null} entries count as nothing.
     * @return       the estimate.
     */
    public static int estimateTokens(final @Nullable String... texts) {

        long chars = 0;

        for (final String text: texts) {

            if (text != null) {

                chars += text.length();
            }
        }

        return (int) ((chars + CHARS_PER_TOKEN - 1) / CHARS_PER_TOKEN);
    }

    /**
     * Admits a chat call on the first model of the chain that can take it.
     *
     * {@snippet :
     *
     * Mono<Admission> slot = governor.admitChat(400, AiNeed.STRUCTURED);
     * }
     *
     * @param  estimatedTokens the tokens the call is expected to use.
     * @param  need            what the call needs from the model.
     * @return                 the admission naming the model, {@link AiUnavailable} when no model has the capability,
     *                         or {@link QuotaExhausted} when the chain is spent.
     */
    public Mono<Admission> admitChat(final int estimatedTokens, final AiNeed need) {

        return Mono.defer(() -> {

            final List<Candidate> candidates = rules.chain()
                .stream()
                .filter(model -> need != AiNeed.STRUCTURED || model.structuredOutput())
                .map(model -> new Candidate(model, AiKind.COMPLETION))
                .toList();

            if (candidates.isEmpty()) {

                return Mono.error(new AiUnavailable("No model of the chain can answer structured requests."));
            }

            return tryFrom(candidates, 0, estimatedTokens, clock.instant(), null);
        });
    }

    /**
     * Admits an embedding call on the single embedding model.
     *
     * {@snippet :
     *
     * Mono<Admission> slot = governor.admitEmbedding();
     * }
     *
     * @return the admission, or {@link QuotaExhausted} when that model is spent.
     */
    public Mono<Admission> admitEmbedding() {

        return Mono.defer(
            () -> tryFrom(List.of(new Candidate(rules.embedding(), AiKind.EMBEDDING)), 0, 0, clock.instant(), null));
    }

    /**
     * The rules this governor enforces.
     *
     * {@snippet :
     *
     * String embeddingModel = governor.policy().embedding().id();
     * }
     *
     * @return the rules.
     */
    public QuotaPolicy policy() {

        return rules;
    }

    private Mono<Admission> tryFrom(
        final List<Candidate> candidates, final int index, final int tokens, final Instant now,
        final @Nullable Instant earliest) {

        if (index >= candidates.size()) {

            return Mono.error(new QuotaExhausted(exhaustedReason(candidates), orElseMidnight(earliest, now)));
        }

        return admission.attempt(candidates.get(index), tokens, now).flatMap(outcome -> {

            if (outcome.admission() != null) {

                return Mono.just(outcome.admission());
            }

            return tryFrom(candidates, index + 1, tokens, now, earlier(earliest, outcome.opensAt()));
        });
    }

    private static String exhaustedReason(final List<Candidate> candidates) {

        if (candidates.size() == SINGLE) {

            return "free quota of " + candidates.getFirst().model() + " reached";
        }

        return "free quota of all " + candidates.size() + " models reached";
    }

    /**
     * Records that a call on a model succeeded, which ends that model's run of 429 answers.
     *
     * {@snippet :
     *
     * governor.succeeded(admission.model());
     * }
     *
     * @param model the model that answered.
     */
    public void succeeded(final String model) {

        gates.of(model).succeeded();
    }

    /**
     * Records a 429 from the provider and blocks the model that answered it.
     *
     * <p>
     * A day-level 429 blocks to the next midnight of the reset zone. A minute-level one blocks for the provider's
     * {@code retryAfter} hint when it gave one, else for the backoff doubled per consecutive 429.
     * </p>
     *
     * {@snippet :
     *
     * Mono<Instant> until = governor.rateLimited(model, RateLimitKind.PER_MINUTE, failure.retryAfter().orElse(null));
     * }
     *
     * @param  model      the model that was refused.
     * @param  kind       whether the provider named the day or the minute.
     * @param  retryAfter the provider's hint of when to retry, or {@code null}.
     * @return            the instant the block ends.
     */
    public
        Mono<Instant> rateLimited(final String model, final RateLimitKind kind, final @Nullable Duration retryAfter) {

        return Mono.defer(() -> updates.record(clock.instant(), model, kind, retryAfter));
    }

    /**
     * Records that the provider is overloaded or down for a model and blocks it for a short while, so the next
     * admission of the chain takes another model.
     *
     * <p>
     * The block lasts the provider's {@code retryAfter} hint when it gave one, else the policy's {@code backoff}. It is
     * not counted as a 429: the configured limits are not wrong, the provider is busy.
     * </p>
     *
     * {@snippet :
     *
     * Mono<Instant> until = governor.overloaded(model, failure.retryAfter().orElse(null));
     * }
     *
     * @param  model      the model that was unavailable.
     * @param  retryAfter the provider's hint of when to retry, or {@code null}.
     * @return            the instant the block ends.
     */
    public Mono<Instant> overloaded(final String model, final @Nullable Duration retryAfter) {

        return Mono.defer(() -> updates.overloaded(clock.instant(), model, retryAfter));
    }

    /**
     * Replaces the estimate of a finished call with the tokens the provider reported.
     *
     * <p>
     * Nothing changes when the provider reported none: the estimate stands. Only a higher figure is added to the
     * minute window (an over-estimate expires by itself within the minute); the day's count follows the real figure
     * either way.
     * </p>
     *
     * {@snippet :
     *
     * Mono<Void> settled = governor.settle(admission.model(), estimated, response.usage().totalTokens());
     * }
     *
     * @param  model     the model that answered.
     * @param  estimated the tokens counted when the call was admitted.
     * @param  actual    the tokens the provider reported; zero when it reported none.
     * @return           completes once recorded.
     */
    public Mono<Void> settle(final String model, final int estimated, final int actual) {

        return Mono.defer(() -> updates.settle(clock.instant(), model, estimated, actual));
    }

    /**
     * Reads the state of every model of the chain and of the embedding model.
     *
     * {@snippet :
     *
     * QuotaStatus status = governor.status().block();
     * }
     *
     * @return the status: used and remaining requests, blocks and resets per model.
     */
    public Mono<QuotaStatus> status() {

        return reader.status();
    }

    private static Instant earlier(final @Nullable Instant first, final Instant second) {

        if (first == null || second.isBefore(first)) {

            return second;
        }

        return first;
    }

    private Instant orElseMidnight(final @Nullable Instant earliest, final Instant now) {

        if (earliest == null) {

            return ResetCalendar.nextMidnight(now, rules.resetZone());
        }

        return earliest;
    }
}
