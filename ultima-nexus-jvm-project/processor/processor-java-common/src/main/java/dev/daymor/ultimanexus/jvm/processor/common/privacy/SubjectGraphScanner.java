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

package dev.daymor.ultimanexus.jvm.processor.common.privacy;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.processor.source.SourceEnvironment;
import dev.daymor.ultimanexus.jvm.processor.source.SourceType;

/**
 * Resolves the complete set of entities a data subject's rows can be
 * reached through.
 *
 * <p>
 * The scan runs breadth-first outward from the subject entity: every entity
 * holding a reference to the subject is at depth 1, every entity referencing
 * one of those is at depth 2, and so on. Recording depth is what lets an
 * erasure clear rows in an order that respects the constraints between them.
 * </p>
 *
 * <p>
 * Unlike the framework's query-path index, this scan never drops a reference
 * it cannot name. A reference dropped from a filter index costs one filter;
 * a reference dropped here is personal data an erasure silently leaves
 * behind. Anything unresolvable is recorded as an
 * {@link UnresolvedReference} for the generators to fail on.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    SubjectGraph
 * @since  0.9.0
 */
// PMD reads the compiler-diagnostic error(..) calls below as unguarded logger calls.
@SuppressWarnings("PMD.GuardLogStatement")
public final class SubjectGraphScanner {

    /** How deep the reference walk may go before it is treated as a modelling error. */
    private static final int MAX_DEPTH = 10;

    private SubjectGraphScanner() {

        // Not instantiable
    }

    /**
     * Scans the round's entity universe for the data subject and every
     * entity reaching it.
     *
     * @param  entities    the round's entity types.
     * @param  environment the sink used to report a duplicate subject
     *                     declaration.
     * @return             the resolved graph — {@link SubjectGraph#empty()}
     *                     when the application declares no subject.
     */
    public static
        SubjectGraph scan(final Iterable<? extends SourceType> entities, final SourceEnvironment environment) {

        // Each declaration is wrapped once and that instance is used as the key everywhere below: a
        // backend may hand out a fresh wrapper per lookup and neither defines value equality, so
        // re-resolving a type mid-walk would make it miss its own map entry.
        final Map<SourceType, PersonalDataConfig> configs = new LinkedHashMap<>();
        SourceType subject = null;

        for (final SourceType entity: entities) {

            final PersonalDataConfig config = SourcePersonalDataConfigReader.read(entity, environment);

            if (!config.participates()) {

                continue;
            }
            configs.put(entity, config);

            if (config.subject()) {

                subject = firstSubject(subject, entity, environment);
            }
        }

        if (subject == null) {

            reportOrphanedPersonalData(configs, environment);
            return SubjectGraph.empty();
        }
        return walk(subject, configs);
    }

    private static SourceType firstSubject(
        final @Nullable SourceType current, final SourceType candidate, final SourceEnvironment environment) {

        if (current == null) {

            return candidate;
        }
        final String message = "A second entity is annotated @PersonalData(subject = true); '"
            + current.simpleName()
            + "' already is. An application answers privacy requests about one kind of data subject, because a "
            + "request names one person. Mark the other entity's fields @PersonalData without subject = true and "
            + "let a relationship reach the subject.";
        environment.error(message, candidate);
        return current;
    }

    private static void reportOrphanedPersonalData(
        final Map<SourceType, PersonalDataConfig> configs, final SourceEnvironment environment) {

        final String message = "This entity declares @PersonalData fields, but no entity is annotated "
            + "@PersonalData(subject = true). Without a data subject there is nothing to answer an access or "
            + "erasure request about, so these fields would never be exported or erased.";

        for (final Map.Entry<SourceType, PersonalDataConfig> entry: configs.entrySet()) {

            environment.error(message, entry.getKey());
        }
    }

    private static SubjectGraph walk(final SourceType subject, final Map<SourceType, PersonalDataConfig> configs) {

        final List<SubjectReference> references = new ArrayList<>();
        final Set<SourceType> reached = new LinkedHashSet<>();
        reached.add(subject);
        final Deque<DepthEntry> queue = new ArrayDeque<>();
        queue.add(new DepthEntry(subject, 0));

        while (!queue.isEmpty()) {

            final DepthEntry current = queue.removeFirst();

            if (current.depth() >= MAX_DEPTH) {

                continue;
            }
            enqueueReferrers(current, configs, reached, references, queue);
        }
        return new SubjectGraph(subject, references, unresolvedOf(configs, reached));
    }

    private static void enqueueReferrers(
        final DepthEntry current, final Map<SourceType, PersonalDataConfig> configs, final Set<SourceType> reached,
        final List<SubjectReference> references, final Deque<DepthEntry> queue) {

        for (final SourceType candidate: configs.keySet()) {

            if (reached.contains(candidate)) {

                continue;
            }
            final SubjectReference reference = referenceFrom(candidate, current, configs);

            if (reference == null) {

                continue;
            }
            references.add(reference);
            reached.add(candidate);
            queue.add(new DepthEntry(candidate, reference.depth()));
        }
    }

    // A @SubjectId key names the data subject's identifier, so it can only lead to the subject itself, one hop away.
    // It wins over a relationship to the same subject because the explicit marker is the declaration of intent.
    private static @Nullable SubjectReference referenceFrom(
        final SourceType candidate, final DepthEntry current, final Map<SourceType, PersonalDataConfig> configs) {

        final int depth = current.depth() + 1;
        final String keyField = configs.get(candidate).subjectIdField();

        if (current.depth() == 0 && keyField != null) {

            return new SubjectReference(candidate, keyField, current.entity(), depth, true);
        }
        final String fieldName = PersonalReferenceWalker.referenceTo(candidate, current.entity());

        if (fieldName == null) {

            return null;
        }
        return new SubjectReference(candidate, fieldName, current.entity(), depth);
    }

    private static List<UnresolvedReference> unresolvedOf(
        final Map<SourceType, PersonalDataConfig> configs, final Set<SourceType> reached) {

        final List<UnresolvedReference> unresolved = new ArrayList<>();

        for (final SourceType entity: configs.keySet()) {

            if (reached.contains(entity)) {

                continue;
            }
            unresolved.add(new UnresolvedReference(entity,
                "declares @PersonalData fields but holds no reference reaching the data subject, so an access "
                    + "export would omit its rows and an erasure would leave them in place"));
        }
        return unresolved;
    }

    /**
     * One entry of the breadth-first walk: an entity and how many hops it
     * sits from the subject.
     *
     * @param  entity the entity reached.
     * @param  depth  its hop count from the subject.
     * @author        Malcolm Rozé
     * @since         0.9.0
     */
    private record DepthEntry(SourceType entity, int depth) {

        // Internal pair, no behaviour beyond carrying the two fields.
    }
}
