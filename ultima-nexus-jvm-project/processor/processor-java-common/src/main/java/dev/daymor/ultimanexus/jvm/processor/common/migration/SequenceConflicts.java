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
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import dev.daymor.ultimanexus.jvm.processor.source.SourceEnvironment;
import dev.daymor.ultimanexus.jvm.processor.source.SourceType;

/**
 * Finds id sequences two entities share with different increments.
 *
 * <p>
 * Entities may draw their identifiers from one sequence, but only with one
 * increment: a sequence advances by the increment it was created with, while
 * each entity reserves the block its own allocation size names from every
 * value it reads. With two sizes on one sequence, one entity's blocks overlap
 * the other's or skip values, so ids collide or the provider refuses the
 * sequence at startup. The migration can create the sequence only once, so
 * the conflict is reported at compile time, on the entity whose increment
 * differs from the first one registered.
 * </p>
 *
 * {@snippet :
 *
 * SequenceConflicts conflicts = new SequenceConflicts();
 *
 * conflicts.register("Payment", paymentType, List.of(new RelationalMapping.Sequence("id_seq_gen", 50)));
 * conflicts.register("Refund", refundType, List.of(new RelationalMapping.Sequence("id_seq_gen", 1)));
 * conflicts.report(environment);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class SequenceConflicts {

    /** The words introducing an entity's allocation size in a diagnostic. */
    private static final String USES_ALLOCATION = " uses allocationSize ";

    /** The entities drawing from each sequence, in registration order, by sequence name. */
    private final Map<String, List<Use>> uses = new LinkedHashMap<>();

    /**
     * Records the sequences an entity draws from; a later registration of the
     * same entity replaces the earlier one.
     *
     * @param entity    the entity's simple name.
     * @param source    the entity's declaration, where a conflict is reported.
     * @param sequences the sequences the entity draws its ids from.
     */
    void register(final String entity, final SourceType source, final List<RelationalMapping.Sequence> sequences) {

        uses.values().forEach(entities -> entities.removeIf(use -> use.entity().equals(entity)));
        sequences.stream()
            .map(sequence -> Map.entry(sequence.name(), new Use(entity, sequence.increment(), source)))
            .forEach(use -> uses.computeIfAbsent(use.getKey(), name -> new ArrayList<>()).add(use.getValue()));
    }

    /**
     * Reports, as a compilation error, every entity drawing from a sequence
     * with another increment than the first entity drawing from it.
     *
     * @param environment the host compiler services.
     */
    void report(final SourceEnvironment environment) {

        for (final Map.Entry<String, List<Use>> sequence: uses.entrySet()) {

            if (sequence.getValue().isEmpty()) {

                continue;
            }
            final Use first = sequence.getValue().getFirst();

            for (final Use use: sequence.getValue()) {

                if (use.increment() != first.increment()) {

                    final String message = message(sequence.getKey(), first, use);
                    final SourceType origin = use.source();
                    environment.error(message, origin);
                }
            }
        }
    }

    private static String message(final String sequence, final Use first, final Use conflicting) {

        return "Entities "
            + first.entity()
            + " and "
            + conflicting.entity()
            + " draw their ids from the same sequence '"
            + sequence
            + "' with different increments: "
            + first.entity()
            + USES_ALLOCATION
            + first.increment()
            + ", "
            + conflicting.entity()
            + USES_ALLOCATION
            + conflicting.increment()
            + ". A sequence advances by a single increment, so the two would generate colliding or skipped ids. "
            + "Give both entities the same @Id(allocationSize), or give each its own @Id(sequence).";
    }

    /**
     * One entity drawing its ids from a sequence.
     *
     * @param  entity    the entity's simple name.
     * @param  increment the allocation size it reserves per read.
     * @param  source    its declaration.
     * @author           Malcolm Rozé
     * @since            0.9.0
     */
    private record Use(String entity, long increment, SourceType source) {}
}
