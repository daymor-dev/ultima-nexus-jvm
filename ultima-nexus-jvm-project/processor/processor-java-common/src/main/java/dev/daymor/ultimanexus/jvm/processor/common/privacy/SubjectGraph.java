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

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.processor.source.SourceType;

/**
 * Every entity a data subject's rows can be reached through.
 *
 * <p>
 * The graph is what a privacy request is answered from: an access export
 * reads each entity in it, and an erasure clears each one. It is resolved
 * once per compilation round from the entity universe, by walking outward
 * from the subject entity through every reference that leads back to it.
 * </p>
 *
 * <p>
 * Completeness is the property that matters. An entity missing from the
 * graph is personal data an export omits and an erasure leaves behind —
 * a silent compliance failure rather than a visible one. The scanner
 * therefore reports what it could not resolve instead of dropping it, and
 * the generators fail the build on an unresolved reference.
 * </p>
 *
 * {@snippet :
 * SubjectGraph graph = SubjectGraphScanner.scan(entities, environment);
 *
 * for (SubjectReference reference: graph.references()) {
 *
 *     // emit the read and erase statements for this entity
 * }
 * }
 *
 * @param  subject    the data-subject entity, or {@code null} when the
 *                    application declares none.
 * @param  references every path from a personal-data entity to the
 *                    subject, ordered by increasing depth — unmodifiable.
 * @param  unresolved references the scanner could not resolve, which the
 *                    generators report as errors — unmodifiable.
 * @author            Malcolm Rozé
 * @see               SubjectGraphScanner
 * @since             0.9.0
 */
public record SubjectGraph(
    @Nullable SourceType subject, List<SubjectReference> references, List<UnresolvedReference> unresolved) {

    /**
     * Creates a graph, defensively copying both lists in their resolved
     * order.
     *
     * @param subject    the data-subject entity, or {@code null}.
     * @param references the resolved paths to the subject.
     * @param unresolved the references that could not be resolved.
     */
    public SubjectGraph {

        Objects.requireNonNull(references, "references");
        Objects.requireNonNull(unresolved, "unresolved");
        // Depth order decides the order an erasure clears entities in — dependents before the subject they
        // reference — so it must survive the copy.
        references = Collections.unmodifiableList(new ArrayList<>(references));
        unresolved = Collections.unmodifiableList(new ArrayList<>(unresolved));
    }

    /**
     * The graph of an application that declares no data subject.
     *
     * @return the empty graph.
     */
    public static SubjectGraph empty() {

        return new SubjectGraph(null, List.of(), List.of());
    }

    /**
     * Returns whether the application declares a data subject.
     *
     * @return {@code true} when a subject entity was found.
     */
    public boolean hasSubject() {

        return subject != null;
    }

    /**
     * Returns the simple name of the data-subject entity.
     *
     * @return the subject's simple name, or the empty string when the
     *         application declares none.
     */
    public String subjectName() {

        final SourceType current = subject;

        if (current == null) {

            return "";
        }
        return current.simpleName();
    }

    /**
     * Returns the references grouped by the entity that holds them, in
     * the order an erasure must clear them.
     *
     * <p>
     * Deeper entities come first: a row that references another must be
     * cleared before the row it points at, or a hard delete fails on the
     * constraint between them.
     * </p>
     *
     * <p>
     * Grouping is keyed by the owner's qualified name rather than the
     * declaration object: a source backend may hand out a fresh wrapper per
     * lookup, and neither backend defines value equality, so grouping on the
     * declaration itself would split one entity's references across several
     * entries.
     * </p>
     *
     * @return the references by owning entity, iteration-stable.
     */
    public Map<SourceType, List<SubjectReference>> referencesByOwner() {

        final Map<String,
            List<SubjectReference>> byName = references.stream()
                .collect(Collectors.groupingBy(reference -> reference.owner().qualifiedName(), LinkedHashMap::new,
                    Collectors.toList()));
        final Map<SourceType, List<SubjectReference>> byOwner = new LinkedHashMap<>(byName.size());

        for (final List<SubjectReference> group: byName.values()) {

            byOwner.put(group.getFirst().owner(), group);
        }
        return Collections.unmodifiableMap(byOwner);
    }
}
