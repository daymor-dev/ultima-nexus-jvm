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

package dev.daymor.ultimanexus.jvm.processor.common.extract;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import com.squareup.javapoet.ClassName;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.processor.common.VersionedTarget;
import dev.daymor.ultimanexus.jvm.processor.common.spi.EntityGenerationExtensions;
import dev.daymor.ultimanexus.jvm.processor.source.SourceProperty;
import dev.daymor.ultimanexus.jvm.processor.source.SourceType;

/**
 * Finds the versioned entities a relationship reaches: its target, and every entity the target relates to, and so on.
 *
 * <p>
 * The walk follows to-one and to-many relationships alike and visits each type once, so a cycle of entities ends it.
 * </p>
 *
 * {@snippet :
 *
 * List<VersionedTarget> reach = VersionedReach.of(targetType, extensions);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class VersionedReach {

    private VersionedReach() {

        // Not instantiable
    }

    /**
     * Returns the versioned entities reachable from a relationship's target, the target included.
     *
     * @param  target     the relationship's target type.
     * @param  extensions the entity-generation extensions.
     * @return            the versioned entities, in discovery order, each once.
     */
    static List<VersionedTarget> of(final SourceType target, final EntityGenerationExtensions extensions) {

        final List<VersionedTarget> reached = new ArrayList<>();
        final Set<String> visited = new HashSet<>();
        visit(target, extensions, visited, reached);
        return List.copyOf(reached);
    }

    private static void visit(
        final SourceType type, final EntityGenerationExtensions extensions, final Set<String> visited,
        final List<VersionedTarget> reached) {

        if (!visited.add(type.binaryName())) {

            return;
        }

        if (SourceEntityFlagReader.isVersionedOnTarget(type)) {

            reached.add(versionedTarget(type));
        }

        for (final SourceProperty property: type.properties()) {

            SourceRelationshipInferenceEngine.targetOf(property, extensions)
                .ifPresent(next -> visit(next, extensions, visited, reached));
        }
    }

    private static VersionedTarget versionedTarget(final SourceType type) {

        final ClassName entity = SourceEntityTypeNameResolver.resolve(type);
        final @Nullable ClassName domain = SourceEntityTypeNameResolver.resolveDomainType(type);
        final ClassName model;

        if (SourceEntityTypeNameResolver.resolveEntityMapper(type) == null) {

            model = entity;
        } else if (domain == null) {

            model = type.className();
        } else {

            model = domain;
        }
        return new VersionedTarget(type.className(), entity, model);
    }
}
