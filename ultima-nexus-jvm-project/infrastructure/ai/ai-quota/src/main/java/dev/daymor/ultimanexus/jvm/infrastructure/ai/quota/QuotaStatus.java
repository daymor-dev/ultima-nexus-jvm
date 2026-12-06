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

import java.time.Instant;
import java.util.List;

import org.jspecify.annotations.Nullable;

/**
 * The free quota today: every model of the chat chain in order, the embedding model, and whether the whole chain
 * is spent.
 *
 * {@snippet :
 *
 * QuotaStatus status = governor.status().block();
 * }
 *
 * @param  chat      the chat chain, best model first.
 * @param  embedding the single embedding model.
 * @param  exhausted whether no chat model can take a call now.
 * @param  resumeAt  when the first chat model opens again; {@code null} while a model is available.
 * @author           Malcolm Rozé
 * @since            0.9.0
 */
public record QuotaStatus(List<ModelQuota> chat, ModelQuota embedding, boolean exhausted, @Nullable Instant resumeAt) {

    /** Keeps the list as given, immutable. */
    public QuotaStatus {

        chat = List.copyOf(chat);
    }

    /**
     * Builds the status and derives whether the chain is spent.
     *
     * {@snippet :
     *
     * QuotaStatus status = QuotaStatus.of(chain, embedding, clock.instant());
     * }
     *
     * @param  chat      the chat chain.
     * @param  embedding the embedding model.
     * @param  now       the current instant.
     * @return           the status.
     */
    public static QuotaStatus of(final List<ModelQuota> chat, final ModelQuota embedding, final Instant now) {

        final boolean spent = chat.stream().noneMatch(ModelQuota::available);
        Instant resume = null;

        if (spent) {

            resume = chat.stream().map(QuotaStatus::opensAt).min(Instant::compareTo).orElse(now);
        }

        return new QuotaStatus(chat, embedding, spent, resume);
    }

    private static Instant opensAt(final ModelQuota quota) {

        final Instant blocked = quota.blockedUntil();

        if (quota.remaining() > 0 && blocked != null && blocked.isBefore(quota.resetsAt())) {

            return blocked;
        }

        return quota.resetsAt();
    }
}
