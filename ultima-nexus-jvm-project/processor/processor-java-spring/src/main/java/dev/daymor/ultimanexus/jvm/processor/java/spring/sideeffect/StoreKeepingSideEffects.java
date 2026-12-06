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

package dev.daymor.ultimanexus.jvm.processor.java.spring.sideeffect;

import java.util.EnumSet;
import java.util.Set;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.AdapterPlan;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.WriteSideEffectKind;
import dev.daymor.ultimanexus.jvm.processor.common.internal.Internal;

/**
 * Resolves which {@link WriteSideEffectKind store-keeping side-effects} an
 * entity declares and which collaborators they need injected into the generated
 * service.
 *
 * <p>
 * A store-keeping side-effect runs woven into the service's write overrides
 * around the persisted result — the entity keeps its relational store and the
 * side-effect (an AI enrichment, an outbound HTTP call, or a domain-event
 * publish) runs in the same write transaction. This helper reads the entity's
 * {@link AdapterPlan} once and exposes the resolved kinds so the weave and the
 * service generator agree on what to emit and what to inject.
 * </p>
 *
 * {@snippet :
 *
 * StoreKeepingSideEffects effects = StoreKeepingSideEffects.of(metadata);
 *
 * if (effects.isPresent()) {
 *
 *     // weave each kind into the service write overrides
 * }
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@Internal
public final class StoreKeepingSideEffects {

    /** The resolved side-effect kinds, in stable order. */
    private final Set<WriteSideEffectKind> kinds;

    private StoreKeepingSideEffects(final Set<WriteSideEffectKind> resolved) {

        this.kinds = resolved;
    }

    /**
     * Resolves the store-keeping side-effects declared by the entity.
     *
     * @param  metadata the resolved entity metadata.
     * @return          the resolved side-effects, possibly empty when the
     *                  entity has no store-keeping side-effect.
     */
    public static StoreKeepingSideEffects of(final EntityMetadata metadata) {

        final AdapterPlan plan = metadata.adapterPlan();
        final Set<WriteSideEffectKind> resolved = EnumSet.noneOf(WriteSideEffectKind.class);

        if (plan.hasStoreKeepingAi()) {

            resolved.add(WriteSideEffectKind.AI_ENRICH);
        }

        if (plan.hasStoreKeepingHttp()) {

            resolved.add(WriteSideEffectKind.HTTP_CALL);
        }

        if (plan.hasStoreKeepingMessaging()) {

            resolved.add(WriteSideEffectKind.MESSAGING_PUBLISH);
        }

        if (plan.hasStoreKeepingNotification()) {

            resolved.add(WriteSideEffectKind.NOTIFICATION_SEND);
        }
        return new StoreKeepingSideEffects(resolved);
    }

    /**
     * Returns whether the entity declares any store-keeping side-effect.
     *
     * @return {@code true} when at least one side-effect is present.
     */
    public boolean isPresent() {

        return !kinds.isEmpty();
    }

    /**
     * Returns whether the entity enriches its persisted writes through an AI
     * model.
     *
     * @return {@code true} when AI enrichment is present.
     */
    public boolean hasAiEnrich() {

        return kinds.contains(WriteSideEffectKind.AI_ENRICH);
    }

    /**
     * Returns whether the entity calls a downstream HTTP service on each
     * persisted write.
     *
     * @return {@code true} when an HTTP call is present.
     */
    public boolean hasHttpCall() {

        return kinds.contains(WriteSideEffectKind.HTTP_CALL);
    }

    /**
     * Returns whether the entity publishes a domain event on each persisted
     * write.
     *
     * @return {@code true} when an event publish is present.
     */
    public boolean hasMessagingPublish() {

        return kinds.contains(WriteSideEffectKind.MESSAGING_PUBLISH);
    }

    /**
     * Returns whether the entity sends a notification after each persisted
     * write commits.
     *
     * @return {@code true} when a notification send is present.
     */
    public boolean hasNotificationSend() {

        return kinds.contains(WriteSideEffectKind.NOTIFICATION_SEND);
    }
}
