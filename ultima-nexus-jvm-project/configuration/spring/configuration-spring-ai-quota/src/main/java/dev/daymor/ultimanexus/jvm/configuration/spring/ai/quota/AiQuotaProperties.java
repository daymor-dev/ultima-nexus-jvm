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

package dev.daymor.ultimanexus.jvm.configuration.spring.ai.quota;

import java.time.Duration;
import java.time.ZoneId;
import java.util.List;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

import dev.daymor.ultimanexus.jvm.infrastructure.ai.quota.ModelLimits;
import dev.daymor.ultimanexus.jvm.infrastructure.ai.quota.QuotaPolicy;

/**
 * The quota governor settings, bound from {@code ultima-nexus.ai.quota.*}.
 *
 * <p>
 * The chain is tried in order, so the best free model goes first and the largest daily budget last. The defaults
 * are the free-tier figures of a Gemini account measured on 2026-10-11; a provider publishes no free-tier numbers
 * elsewhere than the account's own console, so an application lists its own models under
 * {@code ultima-nexus.ai.quota.chat-models[n]} (a listed chain replaces the default one as a whole).
 * </p>
 *
 * {@snippet lang=properties :
 * ultima-nexus.ai.quota.enabled=true
 * ultima-nexus.ai.quota.reset-zone=America/Los_Angeles
 * ultima-nexus.ai.quota.chat-models[0].id=gemini-3.5-flash-lite
 * ultima-nexus.ai.quota.chat-models[0].rpm=15
 * ultima-nexus.ai.quota.chat-models[0].rpd=500
 * ultima-nexus.ai.quota.embedding.model=gemini-embedding-2
 * }
 *
 * @param  enabled      whether the governor wraps the application's AI ports; defaults to {@code false}.
 * @param  chatModels   the chain, best first; empty means the default Gemini chain.
 * @param  embedding    the single embedding model and its limits; vectors of different models are never
 *                      comparable.
 * @param  safetyMargin the fraction of each limit the governor spends.
 * @param  maxWait      the longest a call waits for a request slot of one model before the chain moves on.
 * @param  backoff      the first block after a minute-level 429 without a retry hint, doubled per repeat.
 * @param  resetZone    the zone whose midnight resets the daily counts.
 * @author              Malcolm Rozé
 * @since               0.9.0
 */
@ConfigurationProperties("ultima-nexus.ai.quota")
public record AiQuotaProperties(
    @DefaultValue("false") boolean enabled, @DefaultValue List<ChatModel> chatModels,
    @DefaultValue EmbeddingModel embedding, @DefaultValue("0.9") double safetyMargin,
    @DefaultValue("PT15S") Duration maxWait, @DefaultValue("PT1M") Duration backoff,
    @DefaultValue(DEFAULT_ZONE) ZoneId resetZone) {

    /** The embedding model of the default settings. */
    public static final String DEFAULT_EMBEDDING_MODEL = "gemini-embedding-2";

    /** The zone of the Gemini daily reset. */
    public static final String DEFAULT_ZONE = "America/Los_Angeles";

    /** Requests a minute of the newest lite models. */
    private static final int LITE_RPM = 15;

    /** Requests a day of the newest lite models. */
    private static final int LITE_RPD = 500;

    /** Requests a minute of the older lite model. */
    private static final int OLD_LITE_RPM = 10;

    /** Requests a minute of the full Flash models. */
    private static final int SLOW_RPM = 5;

    /** Requests a day of the full Flash models. */
    private static final int SLOW_RPD = 20;

    /** Tokens a minute of the Gemini models. */
    private static final long BIG_TPM = 250_000L;

    /** Requests a minute of the Gemma models. */
    private static final int GEMMA_RPM = 30;

    /** Tokens a minute of the Gemma models. */
    private static final long GEMMA_TPM = 16_000L;

    /** Requests a day of the Gemma models. */
    private static final int GEMMA_RPD = 14_400;

    /**
     * Turns the settings into the governor's rules.
     *
     * {@snippet :
     *
     * QuotaPolicy policy = properties.toPolicy();
     * }
     *
     * @return the policy.
     */
    public QuotaPolicy toPolicy() {

        final List<ModelLimits> chain;

        if (chatModels.isEmpty()) {

            chain = defaultChain();
        } else {

            chain = chatModels.stream().map(ChatModel::toLimits).toList();
        }

        return new QuotaPolicy(chain,
            new ModelLimits(embedding.model(), embedding.rpm(), embedding.tpm(), embedding.rpd(), true, true, false),
            safetyMargin, maxWait, backoff, resetZone);
    }

    /**
     * The default Gemini chain, best free model first, Gemma last. Gemma is plain text only: measured on 2026-10-11 it
     * answers a structured request with reasoning prose that never parses, so it is flagged without structured output
     * and structured calls skip it.
     *
     * {@snippet :
     *
     * List<ModelLimits> chain = AiQuotaProperties.defaultChain();
     * }
     *
     * @return the default chain.
     */
    public static List<ModelLimits> defaultChain() {

        return List.of(gemini("gemini-3.5-flash-lite", LITE_RPM, LITE_RPD),
            gemini("gemini-3.1-flash-lite", LITE_RPM, LITE_RPD),
            gemini("gemini-2.5-flash-lite", OLD_LITE_RPM, SLOW_RPD), gemini("gemini-3.8-flash", SLOW_RPM, SLOW_RPD),
            gemini("gemini-3.7-flash", SLOW_RPM, SLOW_RPD), gemini("gemini-3.6-flash", SLOW_RPM, SLOW_RPD),
            gemini("gemini-3.5-flash", SLOW_RPM, SLOW_RPD), gemini("gemini-3-flash-preview", SLOW_RPM, SLOW_RPD),
            gemini("gemini-2.5-flash", SLOW_RPM, SLOW_RPD),
            new ModelLimits("gemma-4-31b-it", GEMMA_RPM, GEMMA_TPM, GEMMA_RPD, false, false, true),
            new ModelLimits("gemma-4-26b-a4b-it", GEMMA_RPM, GEMMA_TPM, GEMMA_RPD, false, false, true));
    }

    private static ModelLimits gemini(final String id, final int rpm, final int rpd) {

        return new ModelLimits(id, rpm, BIG_TPM, rpd, true, true, false);
    }

    /**
     * One chat model of the chain.
     *
     * @param id               the provider's model id.
     * @param rpm              requests per minute.
     * @param tpm              tokens per minute.
     * @param rpd              requests per day.
     * @param structuredOutput whether the model can answer structured requests.
     * @param systemPrompt     whether the model accepts a system prompt.
     * @param strictParse      whether an unparsable answer is asked again once.
     */
    public record ChatModel(
        String id, @DefaultValue("5") int rpm, @DefaultValue("250000") long tpm, @DefaultValue("20") int rpd,
        @DefaultValue("true") boolean structuredOutput, @DefaultValue("true") boolean systemPrompt,
        @DefaultValue("false") boolean strictParse) {

        ModelLimits toLimits() {

            return new ModelLimits(id, rpm, tpm, rpd, structuredOutput, systemPrompt, strictParse);
        }
    }

    /**
     * The embedding model and its limits.
     *
     * @param model the single embedding model.
     * @param rpm   requests per minute.
     * @param tpm   tokens per minute.
     * @param rpd   requests per day.
     */
    public record EmbeddingModel(
        @DefaultValue(DEFAULT_EMBEDDING_MODEL) String model, @DefaultValue("100") int rpm,
        @DefaultValue("30000") long tpm, @DefaultValue("1000") int rpd) {}
}
