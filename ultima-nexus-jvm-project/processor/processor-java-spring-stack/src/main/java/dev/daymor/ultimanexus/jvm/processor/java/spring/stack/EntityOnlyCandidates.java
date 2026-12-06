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
import java.util.EnumSet;
import java.util.List;

import javax.annotation.processing.RoundEnvironment;
import javax.lang.model.element.TypeElement;
import javax.lang.model.util.Elements;

import dev.daymor.ultimanexus.jvm.processor.common.adapter.AdapterPlan;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.InputAdapterKind;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.OutputAdapterKind;
import dev.daymor.ultimanexus.jvm.processor.common.element.ElementInspector;
import dev.daymor.ultimanexus.jvm.processor.common.resolve.SourceTriggerBundles;
import dev.daymor.ultimanexus.jvm.processor.common.resolve.TriggeredTypes;
import dev.daymor.ultimanexus.jvm.processor.java.spring.EntityMetadataReader;
import dev.daymor.ultimanexus.jvm.processor.source.SourceEnvironment;
import dev.daymor.ultimanexus.jvm.processor.source.SourceType;
import dev.daymor.ultimanexus.jvm.processor.source.javac.JavacSourceType;

/**
 * Collects the entities of a processing round that are mapped to a table
 * without a stack: types carrying {@code @GenerateEntity} but no
 * {@code @GenerateStack}.
 *
 * <p>
 * Such a type gets a JPA entity from the entity processor and nothing else —
 * no service, no transport — so the stack path never sees it. Its table is as
 * real as any other, though: the application reads and writes it through
 * relationships and inheritance, and a migration that omits it fails the
 * application's schema validation at start-up. Collecting these types lets
 * the one migration accumulator of the compilation register them through the
 * same entry point as every stack entity. A type carrying
 * {@code @GenerateStack} is registered by the stack path, and a type enclosed
 * in a {@code @GenerateApplication} container by the application processor.
 * </p>
 *
 * {@snippet :
 *
 * for (TypeElement entity: EntityOnlyCandidates.collect(roundEnv, elementUtils)) {
 *
 *     registerTables(entity, EntityOnlyCandidates.PLAN, EntityOnlyCandidates.configOf(entity));
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    FrontendOnlyCandidates
 * @since  0.9.0
 */
final class EntityOnlyCandidates {

    /**
     * The adapters of an entity-only type: persisted through JPA, reachable
     * from no transport.
     */
    static final AdapterPlan PLAN
        = new AdapterPlan(EnumSet.noneOf(InputAdapterKind.class), EnumSet.of(OutputAdapterKind.JPA));

    /** The annotation package. */
    private static final String ANNOTATION_PACKAGE = "dev.daymor.ultimanexus.jvm.annotation";

    /** The {@code @GenerateEntity} FQN — the trigger collected here. */
    private static final String ENTITY_ANNOTATION = ANNOTATION_PACKAGE + ".GenerateEntity";

    /** The attribute of {@code @GenerateEntity} holding the entity configuration. */
    private static final String CONFIG_ATTR = "value";

    /** The {@code @GenerateStack} FQN — its presence routes to the full stack path. */
    private static final String STACK_ANNOTATION = ANNOTATION_PACKAGE + ".GenerateStack";

    /** The {@code @GenerateApplication} FQN — an enclosing one defers to the application processor. */
    private static final String APPLICATION_ANNOTATION = ANNOTATION_PACKAGE + ".GenerateApplication";

    private EntityOnlyCandidates() {

        // Not instantiable
    }

    /**
     * Collects the round's entity-only types.
     *
     * @param  roundEnv     the current processing round.
     * @param  elementUtils the element utility resolving the trigger annotation.
     * @return              the entity-only types, never {@code null}.
     */
    static List<TypeElement> collect(final RoundEnvironment roundEnv, final Elements elementUtils) {

        final TypeElement annotationType = elementUtils.getTypeElement(ENTITY_ANNOTATION);

        if (annotationType == null) {

            return List.of();
        }
        final List<TypeElement> candidates = new ArrayList<>();

        for (final TypeElement typeElement: TriggeredTypes.annotatedWith(roundEnv, elementUtils, annotationType)) {

            if (isCandidate(typeElement)) {

                candidates.add(typeElement);
            }
        }
        return candidates;
    }

    /**
     * Returns the declaration of an entity-only type: the naming and capabilities of its {@code @GenerateEntity}, and
     * a plan that routes it to the persistent entity alone.
     *
     * @param  source      the entity-only type.
     * @param  environment the host compiler services.
     * @return             the declaration.
     */
    static
        EntityMetadataReader.Declaration declarationOf(final SourceType source, final SourceEnvironment environment) {

        return EntityMetadataReader
            .declarationOf(source, ENTITY_ANNOTATION, CONFIG_ATTR, "@GenerateEntity", environment)
            .withAdapters(planned -> PLAN);
    }

    private static boolean isCandidate(final TypeElement typeElement) {

        final JavacSourceType source = new JavacSourceType(typeElement);

        return !ElementInspector.isGenerated(source)
            && !SourceTriggerBundles.carries(source, STACK_ANNOTATION)
            && !isEnclosedInApplication(typeElement);
    }

    private static boolean isEnclosedInApplication(final TypeElement typeElement) {

        return typeElement.getEnclosingElement() instanceof final TypeElement enclosing
            && SourceTriggerBundles.carries(new JavacSourceType(enclosing), APPLICATION_ANNOTATION);
    }
}
