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

package dev.daymor.ultimanexus.jvm.processor.common.adapter;

import java.util.Objects;

/**
 * The neutral reading of an entity's {@code @GenerateClient}.
 *
 * <p>
 * Carried on {@link AdapterPlan} when a typed client is requested, this record
 * holds the logical {@code service} name the generated client's base URL is
 * configured under and the {@code basePath} the request paths are appended to —
 * mirroring {@code @GenerateClient}'s members. An empty {@code basePath} defers
 * to the entity's derived REST path, so the client targets the same resource
 * path the generated controller is mapped at.
 * </p>
 *
 * {@snippet :
 * AdapterPlan plan = SourceAdapterPlanReader.resolve(typeElement);
 * ClientDirective client = plan.clientDirective();
 *
 * if (client != null) {
 *
 *     // emit the typed client against client.service()
 * }
 * }
 *
 * @param  service  the logical service name the base URL is configured under.
 * @param  basePath the base path override, empty to use the derived REST path.
 * @param  pages    whether the multiplatform client also gets page-returning twins of its list operations.
 * @author          Malcolm Rozé
 * @see             AdapterPlan
 * @since           0.9.0
 */
public record ClientDirective(String service, String basePath, boolean pages) {

    /**
     * Canonical constructor enforcing non-null components.
     *
     * @param service  the logical service name.
     * @param basePath the base path override.
     * @param pages    whether page-returning twins of the list operations are generated.
     */
    public ClientDirective {

        Objects.requireNonNull(service, "service");
        Objects.requireNonNull(basePath, "basePath");
    }
}
