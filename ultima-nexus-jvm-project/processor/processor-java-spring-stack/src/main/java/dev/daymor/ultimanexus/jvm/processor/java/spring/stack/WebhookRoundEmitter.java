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

package dev.daymor.ultimanexus.jvm.processor.java.spring.stack;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import dev.daymor.ultimanexus.jvm.processor.common.adapter.DefaultPersistence;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.PersistPhase;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.SourceAdapterPlanReader;
import dev.daymor.ultimanexus.jvm.processor.common.resolve.RestPathResolver;
import dev.daymor.ultimanexus.jvm.processor.common.webhook.WebhookSubscribableConfig;
import dev.daymor.ultimanexus.jvm.processor.common.webhook.WebhookSubscribableConfigReader;
import dev.daymor.ultimanexus.jvm.processor.source.SourceEnvironment;
import dev.daymor.ultimanexus.jvm.processor.source.SourceType;

/**
 * Emits the managed-webhook artefacts for one processing round.
 *
 * <p>
 * Each subscribable entity gets its own registry controller, and the round as
 * a whole gets one configuration naming every subscribable entity. Both are
 * needed for the feature to work: without the controller nobody can
 * subscribe, and without the configuration nothing is ever delivered.
 * </p>
 *
 * {@snippet :
 *
 * new WebhookRoundEmitter(environment, "proc.Name").emit(roundSources);
 * }
 *
 * @author Malcolm Rozé
 * @see    WebhookControllerClassGenerator
 * @since  0.9.0
 */
final class WebhookRoundEmitter {

    /** The processing environment artefacts are written through. */
    private final SourceEnvironment environment;

    /** The canonical processor name forwarded to {@code @Generated}. */
    private final String processorName;

    /**
     * Creates an emitter for one processing round.
     *
     * @param environment   the host compiler services artefacts are written through.
     * @param processorName the canonical processor name.
     */
    WebhookRoundEmitter(final SourceEnvironment environment, final String processorName) {

        this.environment = Objects.requireNonNull(environment, "environment");
        this.processorName = Objects.requireNonNull(processorName, "processorName");
    }

    /**
     * Emits the registry controllers and the bridge configuration.
     *
     * @param roundEntities the entities seen in this round.
     */
    void emit(final List<? extends SourceType> roundEntities) {

        if (PersistPhase.from(environment.options()) == PersistPhase.MIGRATIONS) {

            // The migrations phase only emits schema; the webhook artefacts are application code.
            return;
        }
        final List<SourceType> subscribable = new ArrayList<>();

        for (final SourceType entity: roundEntities) {

            if (WebhookSubscribableConfigReader.resolve(entity, environment).enabled()) {

                subscribable.add(entity);
            }
        }

        if (subscribable.isEmpty()) {

            return;
        }
        final boolean reactive = isReactive(subscribable, DefaultPersistence.from(environment.options()));
        final List<String> names = new ArrayList<>(subscribable.size());

        for (final SourceType entity: subscribable) {

            names.add(entity.simpleName());
            emitController(entity, entity.simpleName(), reactive);
        }
        final SourceType anchor = subscribable.getFirst();
        environment.output()
            .write(new WebhookBridgeConfigGenerator(anchor.packageName(), names, processorName).generate(), anchor);
    }

    private void emitController(final SourceType entity, final String simpleName, final boolean reactive) {

        final WebhookSubscribableConfig config = WebhookSubscribableConfigReader.resolve(entity, environment);
        environment.output()
            .write(new WebhookControllerClassGenerator(entity.packageName(), simpleName, pathOf(config, entity),
                reactive, processorName).generate(), entity);
    }

    private static boolean isReactive(final List<? extends SourceType> entities, final DefaultPersistence persistence) {

        for (final SourceType entity: entities) {

            if (SourceAdapterPlanReader.resolve(entity, persistence).isReactive()) {

                return true;
            }
        }
        return false;
    }

    private static String pathOf(final WebhookSubscribableConfig config, final SourceType entity) {

        if (!config.path().isEmpty()) {

            return config.path();
        }
        return RestPathResolver.resolve(entity, entity.simpleName());
    }
}
