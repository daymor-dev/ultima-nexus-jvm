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

package dev.daymor.ultimanexus.jvm.processor.common.projection;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * Resolved per-entity projection-codegen configuration extracted
 * from {@code @Queryable(projections = {...})}.
 *
 * <p>
 * Holds the entity's package and simple name plus one
 * {@link ProjectionDescriptor} per listed projection. Generators
 * consult {@link #enabled()} to decide whether to emit the
 * projection surface for an entity and iterate {@link #projections()}
 * to emit a repository / service / adapter / controller method
 * pair and an endpoint pair per descriptor. Resolved only when
 * the entity carries a non-empty {@code projections} attribute;
 * for entities that don't, callers fall back to {@link #disabled()},
 * which has no descriptors and short-circuits every
 * projection-codegen branch.
 * </p>
 *
 * {@snippet :
 *
 * ProjectionConfig disabled = ProjectionConfig.disabled();
 *
 * ProjectionConfig config = new ProjectionConfig("com.example", "Company", List.of(summaryDescriptor));
 *
 * if (config.enabled()) {
 *
 *     for (ProjectionDescriptor d: config.projections()) {
 *
 *         // emit the per-projection stack
 *     }
 * }
 * }
 *
 * @param  packageName      the entity's package (where generated
 *                          projection companions land).
 * @param  entitySimpleName the simple name of the source entity
 *                          type ({@code "Company"}).
 * @param  projections      one descriptor per listed projection;
 *                          defensively copied; empty when no
 *                          projections are configured.
 * @author                  Malcolm Rozé
 * @since                   0.9.0
 */
public record ProjectionConfig(String packageName, String entitySimpleName, List<ProjectionDescriptor> projections) {

    /** Marker value of {@link #disabled()}. */
    private static final ProjectionConfig DISABLED = new ProjectionConfig("", "", List.of());

    /**
     * Canonical constructor performing null validation and
     * defensively copying {@code projections}.
     */
    public ProjectionConfig {

        Objects.requireNonNull(packageName, "packageName");
        Objects.requireNonNull(entitySimpleName, "entitySimpleName");
        Objects.requireNonNull(projections, "projections");
        projections = Collections.unmodifiableList(new ArrayList<>(projections));
    }

    /**
     * Returns the disabled projection configuration. Use this
     * when {@code @Queryable} is absent or its {@code projections}
     * attribute is empty.
     *
     * @return a configuration with no descriptors and empty names.
     */
    public static ProjectionConfig disabled() {

        return DISABLED;
    }

    /**
     * Returns whether the entity opts into projection codegen
     * (i.e. lists at least one projection).
     *
     * @return {@code true} when {@link #projections()} is
     *         non-empty.
     */
    public boolean enabled() {

        return !projections.isEmpty();
    }

    /**
     * Returns the generated-entity class simple name:
     * {@code {entitySimpleName}Entity}.
     *
     * @return the entity class simple name.
     */
    public String entityClassSimpleName() {

        return entitySimpleName + "Entity";
    }
}
