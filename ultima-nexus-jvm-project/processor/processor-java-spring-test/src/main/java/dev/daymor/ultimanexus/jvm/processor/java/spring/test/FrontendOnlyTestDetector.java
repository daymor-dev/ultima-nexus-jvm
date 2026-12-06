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

import java.util.Optional;

import dev.daymor.ultimanexus.jvm.processor.common.adapter.AdapterPlan;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.DefaultPersistence;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.SourceAdapterPlanReader;
import dev.daymor.ultimanexus.jvm.processor.source.SourceEnvironment;
import dev.daymor.ultimanexus.jvm.processor.source.SourceType;

/**
 * Detects the standalone-frontend (multi-repo) topology for the test processor and
 * selects the matching adapter-plan resolution.
 *
 * <p>
 * A frontend-only entity carries {@code @GenerateClient} or
 * {@code @GenerateFrontend}, declares no {@code @GenerateStack}, and is not nested
 * under a {@code @GenerateApplication}. It generates its typed client and views but
 * no backend of its own, so its adapter plan is read <em>present-only</em> — no
 * conventional REST input or JPA output is synthesised. The generated suite then
 * mirrors the generated application: the frontend tiers only, with no HTTP-driven
 * functional/performance tier and no persistence slice.
 * </p>
 *
 * {@snippet :
 *
 * AdapterPlan plan = FrontendOnlyTestDetector.resolveAdapterPlan(typeElement, environment);
 * }
 *
 * @author Malcolm Rozé
 * @see    TestEntityMetadataResolver
 * @since  0.9.0
 */
final class FrontendOnlyTestDetector {

    /** The {@code @GenerateStack} FQN — its presence routes to the full stack path. */
    private static final String STACK_FQN = "dev.daymor.ultimanexus.jvm.annotation.GenerateStack";

    /** The {@code @GenerateApplication} FQN — an enclosing one defers to the application path. */
    private static final String APPLICATION_FQN = "dev.daymor.ultimanexus.jvm.annotation.GenerateApplication";

    /** The {@code @GenerateClient} FQN — a frontend-only trigger. */
    private static final String CLIENT_FQN = "dev.daymor.ultimanexus.jvm.annotation.GenerateClient";

    /** The {@code @GenerateFrontend} FQN — a frontend-only trigger. */
    private static final String FRONTEND_FQN = "dev.daymor.ultimanexus.jvm.annotation.GenerateFrontend";

    private FrontendOnlyTestDetector() {

        // Not instantiable
    }

    /**
     * Returns whether the entity drives the standalone-frontend (multi-repo)
     * topology.
     *
     * @param  typeElement the entity type element
     * @return             {@code true} when the entity is frontend-only
     */
    static boolean isFrontendOnly(final SourceType typeElement) {

        if (typeElement.hasAnnotation(STACK_FQN) || isUnderApplication(typeElement)) {

            return false;
        }
        return typeElement.hasAnnotation(CLIENT_FQN) || typeElement.hasAnnotation(FRONTEND_FQN);
    }

    /**
     * Returns whether the declaration asks for server-rendered views of its entity.
     *
     * @param  typeElement the declaration
     * @return             {@code true} when it carries {@code @GenerateFrontend}
     */
    static boolean declaresViews(final SourceType typeElement) {

        return typeElement.hasAnnotation(FRONTEND_FQN);
    }

    /**
     * Resolves the adapter plan for an entity, reading a frontend-only entity
     * present-only so no REST/persistence default is synthesised and only the
     * frontend tiers are generated. Every other entity keeps the conventional
     * REST input default and the stack's own persistence default, so the
     * generated suites test the same adapters the application generates.
     *
     * @param  typeElement the entity type element
     * @param  environment the source environment carrying the build's options
     * @return             the resolved adapter plan
     */
    static AdapterPlan resolveAdapterPlan(final SourceType typeElement, final SourceEnvironment environment) {

        if (isFrontendOnly(typeElement)) {

            return SourceAdapterPlanReader.resolvePresentOnly(typeElement);
        }
        return SourceAdapterPlanReader.resolve(typeElement, DefaultPersistence.from(environment.options()));
    }

    private static boolean isUnderApplication(final SourceType typeElement) {

        Optional<SourceType> enclosing = typeElement.enclosingType();

        while (enclosing.isPresent()) {

            if (enclosing.get().hasAnnotation(APPLICATION_FQN)) {

                return true;
            }
            enclosing = enclosing.get().enclosingType();
        }
        return false;
    }
}
