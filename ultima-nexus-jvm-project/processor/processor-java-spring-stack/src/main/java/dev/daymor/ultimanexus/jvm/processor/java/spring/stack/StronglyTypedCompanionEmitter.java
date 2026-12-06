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

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.java.jpa.EntityJpaDetections;
import dev.daymor.ultimanexus.jvm.processor.java.jpa.StronglyTypedIdCompanions;
import dev.daymor.ultimanexus.jvm.processor.source.SourceElement;
import dev.daymor.ultimanexus.jvm.processor.source.SourceEnvironment;

/**
 * Emits the CRUD-stack companions for a strongly-typed identifier:
 * the JPA {@code {Entity}IdEmbeddable} wrapper record and the plain
 * {@code {Entity}Id} domain record (explicit mode only).
 *
 * <p>
 * A strongly-typed id is mapped as a single-component
 * {@code @EmbeddedId}; from the CRUD stack's perspective it behaves
 * like a single-component composite key, so the entity, controller,
 * service, ports, path-variable converter and {@code @GenerateTests}
 * suites all flow through the existing composite-key machinery. This
 * emitter only supplies the companion artefacts the composite path
 * does not pre-generate. Both companions are Java records, so they
 * are written as raw source through {@link SourceEnvironment} (JavaPoet 1.x
 * cannot model record declarations).
 * </p>
 *
 * {@snippet :
 *
 * StronglyTypedCompanionEmitter emitter = new StronglyTypedCompanionEmitter(processorName);
 *
 * emitter.writeCompanions(filer, metadata, detections);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class StronglyTypedCompanionEmitter {

    /** The canonical invoking-processor name. */
    private final String processorName;

    /**
     * Creates a new emitter.
     *
     * @param processorName the canonical processor name
     */
    StronglyTypedCompanionEmitter(final String processorName) {

        this.processorName = processorName;
    }

    /**
     * Writes the strongly-typed-identifier companions as raw source:
     * the {@code {Entity}IdEmbeddable} wrapper record (always) and the
     * plain {@code {Entity}Id} domain record (explicit
     * {@code @Id(stronglyTyped = true)} mode only).
     *
     * <p>
     * No-op for a multi-component {@code @CompositeKey} or a plain
     * identifier. In the zero-annotation strongly-typed mode the user
     * already wrote the domain record, so only the embeddable is
     * emitted.
     * </p>
     *
     * @param environment the environment the companions are written through
     * @param origin      the declaration the companions were generated from
     * @param metadata    the entity metadata
     * @param detections  the pre-resolved JPA detections
     */
    void writeCompanions(
        final SourceEnvironment environment, final SourceElement origin, final EntityMetadata metadata,
        final EntityJpaDetections detections) {

        if (!detections.compositeKey().isStronglyTyped()) {

            return;
        }
        final StronglyTypedIdCompanions.Result companions = build(metadata, detections);

        if (companions == null) {

            return;
        }
        environment.output().writeSource(companions.embeddableQualifiedName(), companions.embeddableSource(), origin);

        if (companions.domainRecordSource() != null) {

            environment.output()
                .writeSource(companions.domainRecordQualifiedName(), companions.domainRecordSource(), origin);
        }
    }

    private StronglyTypedIdCompanions.@Nullable Result build(
        final EntityMetadata metadata, final EntityJpaDetections detections) {

        final EntityJpaDetections.StronglyTypedKey key = detections.compositeKey().stronglyTyped();

        if (key == null) {

            return null;
        }

        // Emit into the package the resolved id type lives in (the source
        // package), so every consumer — entity, repository, converter,
        // model and DTO, which may sit in dto/ or persistence/ sub-packages
        // under a SPLIT / SINGLE topology — imports the same companion.
        final String companionPackage = detections.compositeKey().type().packageName();
        return StronglyTypedIdCompanions.build(companionPackage, metadata.sourceTypeName().simpleName(),
            key.detection(), key.idStrategyConfig(), processorName);
    }
}
