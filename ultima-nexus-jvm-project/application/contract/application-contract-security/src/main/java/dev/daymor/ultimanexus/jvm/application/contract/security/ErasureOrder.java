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

package dev.daymor.ultimanexus.jvm.application.contract.security;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

/**
 * Orders erasers so every entity is erased before the entities it precedes.
 *
 * <p>
 * An owned entity referencing another owned entity must lose its rows first or the
 * foreign key refuses the second erasure. The order is a topological sort of the
 * declared {@code precedes} edges, stable for entities with no edge between them;
 * a cycle is a configuration error and is reported by name, never silently broken.
 * An entity naming itself is not a cycle: rows of one entity referencing each other
 * are the eraser's concern, not an ordering between entities.
 * </p>
 *
 * {@snippet :
 *
 * List<OwnedEntityEraser> ordered
 *     = ErasureOrder.of(erasers, OwnedEntityEraser::entityName, OwnedEntityEraser::precedes);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class ErasureOrder {

    private ErasureOrder() {

        // Not instantiable
    }

    /**
     * Sorts the erasers.
     *
     * @param  <T>                   the eraser type.
     * @param  erasers               the erasers in registration order.
     * @param  name                  reads an eraser's entity name.
     * @param  after                 reads the entities an eraser must precede.
     * @return                       the erasers, each before every entity it precedes.
     * @throws IllegalStateException when the declared edges form a cycle.
     */
    public static <
        T> List<T> of(final Iterable<T> erasers, final Function<T, String> name, final Function<T, Set<String>> after) {

        final Map<String, T> byName = new LinkedHashMap<>();

        for (final T eraser: erasers) {

            byName.put(name.apply(eraser), eraser);
        }
        final List<T> ordered = new ArrayList<>(byName.size());
        final Set<String> done = new LinkedHashSet<>();
        final Set<String> visiting = new LinkedHashSet<>();

        for (final String entity: byName.keySet()) {

            visit(entity, byName, after, done, visiting, ordered);
        }
        return List.copyOf(ordered);
    }

    // Depth-first over the reversed edges: an entity is placed only once everything that precedes it is.
    private static <T> void visit(
        final String entity, final Map<String, T> byName, final Function<T, Set<String>> after, final Set<String> done,
        final Set<String> visiting, final List<T> ordered) {

        if (done.contains(entity)) {

            return;
        }

        if (!visiting.add(entity)) {

            throw new IllegalStateException("Owner erasure has a cycle through "
                + visiting
                + ": entities referencing each other cannot be erased in an order the foreign keys accept.");
        }

        for (final Map.Entry<String, T> candidate: byName.entrySet()) {

            if (!candidate.getKey().equals(entity) && after.apply(candidate.getValue()).contains(entity)) {

                visit(candidate.getKey(), byName, after, done, visiting, ordered);
            }
        }
        visiting.remove(entity);
        done.add(entity);
        ordered.add(byName.get(entity));
    }
}
