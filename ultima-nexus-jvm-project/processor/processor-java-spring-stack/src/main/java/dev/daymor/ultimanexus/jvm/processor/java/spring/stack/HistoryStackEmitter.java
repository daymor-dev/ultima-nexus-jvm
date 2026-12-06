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

import java.util.List;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.JavaFile;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.AdapterPlan;
import dev.daymor.ultimanexus.jvm.processor.common.history.HistoryConfig;
import dev.daymor.ultimanexus.jvm.processor.common.security.SecurityConfig;

/**
 * Emits the audit-trail backend artefacts for an audited entity — the
 * contribution registering it as audited, and the history controller
 * (blocking or reactive) when the trail is also published over HTTP.
 *
 * <p>
 * Extracted from {@code StackGenerators} so the trail-recording decision —
 * an entity that keeps a trail without exposing it still contributes, so
 * its revisions are recorded and remain readable in-process — lives in one
 * focused place, and so the reactive-versus-blocking controller choice sits
 * next to it rather than inline in the stack orchestrator.
 * </p>
 *
 * {@snippet :
 *
 * HistoryStackEmitter.emit(sink, metadata, historyConfig, adapterPlan, "proc.Name");
 * }
 *
 * @author Malcolm Rozé
 * @see    HistoryControllerClassGenerator
 * @since  0.9.0
 */
final class HistoryStackEmitter {

    private HistoryStackEmitter() {

        // Not instantiable
    }

    /**
     * Appends the audit-trail artefacts for the entity when it is audited.
     *
     * @param sink          the destination list of Java files.
     * @param metadata      the entity metadata.
     * @param history       the resolved history configuration.
     * @param adapterPlan   the entity's resolved adapter plan, deciding
     *                      whether the reactive controller is emitted.
     * @param processorName the canonical processor name for
     *                      {@code @Generated}.
     */
    static void emit(
        final List<JavaFile> sink, final EntityMetadata metadata, final HistoryConfig history,
        final AdapterPlan adapterPlan, final String processorName) {

        if (!history.enabled()) {

            return;
        }
        sink.add(new AuditedEntityContributionGenerator(metadata, history.strategy(), restrictedCarrier(metadata),
            processorName).generate());

        if (!history.exposed()) {

            return;
        }

        if (!history.readRoles().isEmpty()) {

            sink.add(
                EntitySecurityContributionGenerator.generateHistory(metadata.packageName(), metadata.entitySimpleName(),
                    metadata.restPath(), metadata.dtoContext().securityConfig(), history.readRoles(), processorName));
        }

        emitRestoreSecurity(sink, metadata, history, processorName);

        if (adapterPlan.hasReactiveRestInput()) {

            sink.add(
                new ReactiveHistoryControllerClassGenerator(metadata, history.strategy(), processorName).generate());
        } else {

            sink.add(new HistoryControllerClassGenerator(metadata, history.strategy(), processorName).generate());
        }
    }

    // The restore route writes the entity and reveals its trail, so it needs a write role and a trail-read role: the
    // history's own read roles when it names some, the entity's read roles otherwise.
    private static void emitRestoreSecurity(
        final List<JavaFile> sink, final EntityMetadata metadata, final HistoryConfig history,
        final String processorName) {

        final SecurityConfig security = metadata.dtoContext().securityConfig();

        if (!security.enabled() || !new HistoryRestoreWeave(metadata, history.strategy()).applies()) {

            return;
        }

        final List<String> trailReadRoles;

        if (history.readRoles().isEmpty()) {

            trailReadRoles = security.roleMatrix().readRoles();
        } else {

            trailReadRoles = history.readRoles();
        }
        sink.add(EntitySecurityContributionGenerator.generateHistoryRestore(metadata.packageName(),
            metadata.entitySimpleName(), metadata.restPath(), security, trailReadRoles, processorName));
    }

    /**
     * Returns the type whose registered field restrictions govern what a
     * trail reader may see, or {@code null} when the entity restricts no
     * field.
     *
     * <p>
     * The restricted-field registry is keyed by DTO type, so the trail must
     * name the same response DTO the entity's own reads are filtered through
     * for the two surfaces to disclose identically.
     * </p>
     *
     * @param  metadata the entity metadata.
     * @return          the restricted-field-carrying type, or {@code null}.
     */
    @Nullable
    private static ClassName restrictedCarrier(final EntityMetadata metadata) {

        final SecurityConfig security = metadata.dtoContext().securityConfig();

        if (!security.enabled() || security.restrictedFields().isEmpty()) {

            return null;
        }
        return metadata.naming().dtoTypology().responseTypeOr(metadata.entityTypeName());
    }
}
