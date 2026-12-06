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

package dev.daymor.ultimanexus.jvm.processor.common.migration;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Predicate;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;

/**
 * Decides which migration script creates each identifier sequence.
 *
 * <p>
 * A sequence two entities draw from is created once, by the first enabled
 * entity that declares it; a subtype stored in its hierarchy root's table
 * has no script of its own, so its sequences go with the root's.
 * </p>
 *
 * {@snippet :
 *
 * List<RelationalMapping.Sequence> sequences
 *     = SequencePlacement.sequencesOf("Payment", entities, name -> true, mappings::get);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class SequencePlacement {

    private SequencePlacement() {

        // Not instantiable
    }

    /**
     * Returns the sequences the script of {@code entityName} creates.
     *
     * @param  entityName the entity whose script is being written.
     * @param  entities   every entity of the compilation, in registration
     *                    order.
     * @param  enabled    whether an entity's migration is enabled.
     * @param  mappings   each entity's relational mapping, by simple name.
     * @return            the sequences to create before that entity's table.
     */
    static List<RelationalMapping.Sequence> sequencesOf(
        final String entityName, final Collection<EntityMetadata> entities, final Predicate<String> enabled,
        final Function<String, RelationalMapping> mappings) {

        final InheritanceLayout layout = new InheritanceLayout(entities);
        final Set<String> created = new HashSet<>();
        final List<RelationalMapping.Sequence> sequences = new ArrayList<>();

        for (final EntityMetadata metadata: entities) {

            if (!enabled.test(metadata.entitySimpleName())) {

                continue;
            }
            final boolean ownsTable = entityName.equals(layout.rowOwnerOf(metadata));

            for (final RelationalMapping.Sequence sequence: mappings.apply(metadata.entitySimpleName()).sequences()) {

                if (created.add(sequence.name()) && ownsTable) {

                    sequences.add(sequence);
                }
            }
        }
        return sequences;
    }
}
