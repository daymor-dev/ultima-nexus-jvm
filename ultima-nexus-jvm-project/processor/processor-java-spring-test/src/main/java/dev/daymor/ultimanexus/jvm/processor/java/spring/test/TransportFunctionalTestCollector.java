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

package dev.daymor.ultimanexus.jvm.processor.java.spring.test;

import java.util.List;

import com.squareup.javapoet.JavaFile;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.bulk.BulkConfig;
import dev.daymor.ultimanexus.jvm.processor.common.bulk.SourceBulkConfigResolver;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.functional.EntityCliFunctionalTestEmitter;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.functional.EntityMessagingFunctionalTestEmitter;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.functional.EntityReactiveMessagingFunctionalTestEmitter;
import dev.daymor.ultimanexus.jvm.processor.source.SourceType;

/**
 * Collects the functional tests of the non-HTTP input transports — the
 * message-driven and command-line surfaces.
 *
 * <p>
 * An entity driven only over a broker or the command line publishes no
 * controller, so the HTTP functional suite does not apply to it. Each of these
 * transports has its own emitter producing a transport-shaped test class; both
 * answer {@code null} when no write surface of theirs applies. Grouping them here
 * keeps the tier-dispatching orchestrator focused on the tiers.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    EntityMessagingFunctionalTestEmitter
 * @see    EntityCliFunctionalTestEmitter
 * @since  0.9.0
 */
final class TransportFunctionalTestCollector {

    private TransportFunctionalTestCollector() {

        // Not instantiable
    }

    /**
     * Adds the messaging and command-line functional tests that apply to the
     * entity.
     *
     * @param files         the collected files
     * @param element       the entity source element
     * @param metadata      the entity metadata
     * @param config        the resolved {@code @GenerateTests} block
     * @param processorName the {@code @Generated} value
     * @param round         the round's declarations, a link target is resolved
     *                      from
     */
    static void collect(
        final List<JavaFile> files, final SourceType element, final EntityMetadata metadata,
        final GenerateTestsConfig config, final String processorName, final RoundDeclarations round) {

        if (!config.functional()) {

            return;
        }
        addIfNonNull(files, messagingTest(element, metadata, config, processorName, round));
        addIfNonNull(files, EntityCliFunctionalTestEmitter.emit(metadata, processorName, config.profile()));
    }

    /**
     * Emits the messaging functional test, or {@code null} when the entity is not
     * message-driven.
     *
     * <p>
     * The blocking suites assert writes through a {@code DataSource}, which a
     * reactive-messaging entity over R2DBC does not expose, so that entity gets
     * the reactive business-action suite, which reads the table back through the
     * application's {@code DatabaseClient}.
     * </p>
     *
     * @param  element       the entity source element
     * @param  metadata      the entity metadata
     * @param  config        the resolved {@code @GenerateTests} block
     * @param  processorName the {@code @Generated} value
     * @param  round         the round's declarations
     * @return               the messaging test, or {@code null}
     */
    private static @Nullable JavaFile messagingTest(
        final SourceType element, final EntityMetadata metadata, final GenerateTestsConfig config,
        final String processorName, final RoundDeclarations round) {

        if (!metadata.adapterPlan().hasReactiveMessagingInput() && !metadata.adapterPlan().hasMessagingInput()) {

            return null;
        }
        final BulkConfig bulkConfig = SourceBulkConfigResolver.resolve(element, round.sourceEnvironment());

        if (metadata.adapterPlan().hasReactiveMessagingInput()) {

            return EntityReactiveMessagingFunctionalTestEmitter.emit(metadata, bulkConfig, processorName,
                config.profile());
        }
        return EntityMessagingFunctionalTestEmitter.emit(metadata, bulkConfig, processorName, config.profile(), round);
    }

    private static void addIfNonNull(final List<JavaFile> files, final @Nullable JavaFile file) {

        if (file != null) {

            files.add(file);
        }
    }
}
