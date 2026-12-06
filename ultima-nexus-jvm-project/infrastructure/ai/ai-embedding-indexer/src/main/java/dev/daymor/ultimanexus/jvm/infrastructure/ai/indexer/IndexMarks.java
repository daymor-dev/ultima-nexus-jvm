/*
 * Copyright (C) 2026 daymor.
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

package dev.daymor.ultimanexus.jvm.infrastructure.ai.indexer;

import java.util.Map;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.application.contract.embedding.EmbeddingDefinition;
import dev.daymor.ultimanexus.jvm.application.contract.embedding.EmbeddingSource;

/**
 * Compares what a row is now with what its stored vector was made from.
 *
 * <p>
 * The vector's metadata holds the collection and {@code textVersion:rowVersion}. A vector without the collection key
 * was stored before the indexer managed the collection: it is taken over and embedded again once.
 * </p>
 */
final class IndexMarks {

    private IndexMarks() {

        // Not instantiable
    }

    /**
     * The version mark a current vector of a row carries.
     *
     * @param  definition the collection.
     * @param  rowVersion the row's version.
     * @return            {@code textVersion:rowVersion}.
     */
    static String mark(final EmbeddingDefinition definition, final String rowVersion) {

        return definition.textVersion() + ":" + rowVersion;
    }

    /**
     * Classifies a row against the metadata of its stored vector, the one stored under the row's own tenant.
     *
     * @param  definition the collection.
     * @param  rowVersion the row's version.
     * @param  stored     the metadata of the stored vector, {@code null} when there is none.
     * @return            the state of the row; a vector another collection's row made is foreign, never replaced.
     */
    static State of(
        final EmbeddingDefinition definition, final String rowVersion, final @Nullable Map<String, Object> stored) {

        final State state;

        if (stored == null) {

            state = State.MISSING;
        } else {

            state = ofStored(definition, rowVersion, stored);
        }
        return state;
    }

    private static State ofStored(
        final EmbeddingDefinition definition, final String rowVersion, final Map<String, Object> stored) {

        final Object collection = stored.get(EmbeddingSource.COLLECTION_KEY);
        State state = State.STALE;

        if (collection != null && !definition.name().equals(String.valueOf(collection))) {

            state = State.FOREIGN;
        } else if (collection != null
            && mark(definition, rowVersion).equals(String.valueOf(stored.get(EmbeddingSource.VERSION_KEY)))) {

            state = State.CURRENT;
        }
        return state;
    }

    /** The state of a live row. */
    enum State {

        /** The vector matches the current text version and row version. */
        CURRENT,

        /** The vector was made from an older text or row version, or before the indexer managed the collection. */
        STALE,

        /** The row has no vector. */
        MISSING,

        /** The identifier holds a vector of another collection. */
        FOREIGN;

        /**
         * Whether the row needs embedding.
         *
         * @return {@code true} for a stale or missing row.
         */
        boolean pending() {

            return this == STALE || this == MISSING;
        }
    }
}
