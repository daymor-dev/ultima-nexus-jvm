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

package dev.daymor.ultimanexus.jvm.adapter.input.web.hateoas;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Vendor-neutral container for hypermedia links a
 * {@link LinkContribution} attaches to an entity response.
 *
 * <p>
 * A bag carries a list of {@link LinkEntry} records; the Spring
 * MVC infrastructure layer translates each entry into the active
 * hypermedia format (HAL, HAL-FORMS, etc.) at serialization
 * time. The bag preserves insertion order so contributors can
 * rely on a deterministic rendering — important when multiple
 * contributions write related links the client expects in
 * sequence.
 * </p>
 *
 * <p>
 * Entries are deduplicated by relation name on insertion: the
 * last write wins. Contributors can therefore compose freely
 * without coordinating relation namespaces, and downstream
 * decorators can override an upstream contribution by emitting
 * the same relation again.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class LinkBag {

    /** Shared empty-bag instance returned by {@link #empty()} and by builders that received no entries. */
    private static final LinkBag EMPTY_BAG = new LinkBag(Collections.emptyList());

    /** Insertion-ordered, unmodifiable view of the entries this bag carries. */
    private final List<LinkEntry> linkEntries;

    private LinkBag(final List<LinkEntry> entries) {

        this.linkEntries = Collections.unmodifiableList(entries);
    }

    /**
     * Returns a shared empty bag instance — the canonical "no
     * contribution" return value for {@link LinkContribution}.
     *
     * @return A non-{@code null} empty bag.
     */
    public static LinkBag empty() {

        return EMPTY_BAG;
    }

    /**
     * Returns a builder for assembling a bag fluently.
     *
     * @return A fresh builder; never {@code null}.
     */
    public static Builder builder() {

        return new Builder();
    }

    /**
     * Returns this bag's entries in insertion order.
     *
     * @return An unmodifiable list of entries.
     */
    public List<LinkEntry> entries() {

        return linkEntries;
    }

    /**
     * Returns {@code true} when this bag carries no entries.
     *
     * @return {@code true} for an empty bag.
     */
    public boolean isEmpty() {

        return linkEntries.isEmpty();
    }

    /**
     * A single hypermedia link expressed in the framework's
     * vendor-neutral form: a relation name and the absolute URL
     * the relation points to.
     *
     * @param relation The IANA or domain-specific relation name
     *                 (e.g. {@code "self"}, {@code "next"},
     *                 {@code "company"}).
     * @param href     The absolute URL the relation resolves to.
     */
    public record LinkEntry(String relation, String href) {

        /**
         * Canonical constructor — rejects {@code null} or blank
         * components so the bag never carries an unrenderable entry.
         *
         * @param relation Relation name; must be non-null and non-blank.
         * @param href     Target URL; must be non-null and non-blank.
         */
        public LinkEntry {

            Objects.requireNonNull(relation, "relation");
            Objects.requireNonNull(href, "href");

            if (relation.isBlank()) {

                throw new IllegalArgumentException("relation must not be blank");
            }

            if (href.isBlank()) {

                throw new IllegalArgumentException("href must not be blank");
            }
        }
    }

    /**
     * Fluent assembler for a {@link LinkBag}. Not thread-safe;
     * intended for use within a single request-handling thread.
     */
    public static final class Builder {

        /** Accumulator preserving insertion order; later writes for the same relation overwrite earlier ones. */
        private final Map<String, LinkEntry> byRelation = new LinkedHashMap<>();

        private Builder() {

            // Created via LinkBag.builder()
        }

        /**
         * Adds (or replaces, by relation name) a single link.
         *
         * @param  relation The relation name.
         * @param  href     The absolute URL.
         * @return          This builder for chaining.
         */
        public Builder add(final String relation, final String href) {

            final LinkEntry entry = new LinkEntry(relation, href);
            byRelation.put(entry.relation(), entry);
            return this;
        }

        /**
         * Builds the immutable bag.
         *
         * @return A new {@link LinkBag}; reuses the shared empty
         *         instance when no entries were added.
         */
        public LinkBag build() {

            if (byRelation.isEmpty()) {

                return EMPTY_BAG;
            }
            return new LinkBag(new ArrayList<>(byRelation.values()));
        }
    }
}
