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

package dev.daymor.ultimanexus.jvm.application.contract.readable;

import java.lang.ref.ReferenceQueue;
import java.lang.ref.WeakReference;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.jspecify.annotations.Nullable;

/**
 * Remembers the optimistic-lock version of each domain instance a persistence adapter mapped from an entity, so the
 * response mapper can publish it.
 *
 * <p>
 * The application-layer domain type deliberately omits the version (see {@link VersionSnapshot}); only the entity
 * owns the {@code @Version} column. A client that works offline needs the version in the body of every row it reads,
 * list pages included, to send it back as {@code If-Match}. The entity mapper therefore records the version against
 * the domain instance it just built, and the response mapper of a versioned entity reads it back for the same
 * instance, with no extra query and no change to the domain type.
 * </p>
 *
 * <p>
 * Entries are keyed by <em>identity</em> and held weakly: two requests that load the same row get two instances and
 * each response carries the version its own load saw, and an entry disappears with the instance it describes.
 * </p>
 *
 * {@snippet :
 *
 * Company company = VersionLedger.record(mapper.toDomain(entity), entity.getVersion());
 *
 * Long version = VersionLedger.versionOf(company);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class VersionLedger {

    /** The versions, by the identity of the instance they describe. */
    private static final Map<IdentityKey, Long> VERSIONS = new ConcurrentHashMap<>();

    /** Receives the keys whose instance was collected. */
    private static final ReferenceQueue<Object> COLLECTED = new ReferenceQueue<>();

    private VersionLedger() {

        // Not instantiable
    }

    /**
     * Records the version of a mapped instance.
     *
     * @param  <M>     the instance type.
     * @param  model   the instance the version belongs to.
     * @param  version the version, or {@code null} when the row has none.
     * @return         the same instance, so a call can wrap a mapping expression.
     */
    public static <M> @Nullable M record(final @Nullable M model, final @Nullable Long version) {

        purge();

        if (model != null && version != null) {

            VERSIONS.put(new IdentityKey(model), version);
        }
        return model;
    }

    /**
     * Reads the version recorded for an instance.
     *
     * @param  model the instance.
     * @return       its version, or {@code null} when none was recorded.
     */
    public static @Nullable Long versionOf(final @Nullable Object model) {

        if (model == null) {

            return null;
        }
        return VERSIONS.get(new IdentityKey(model));
    }

    private static void purge() {

        Object stale = COLLECTED.poll();

        while (stale != null) {

            VERSIONS.remove(stale);
            stale = COLLECTED.poll();
        }
    }

    /** A weak key comparing the referent by identity. */
    private static final class IdentityKey extends WeakReference<Object> {

        /** The identity hash, kept because the referent may be gone when the key is removed. */
        private final int hash;

        IdentityKey(final Object referent) {

            super(referent, COLLECTED);
            this.hash = System.identityHashCode(referent);
        }

        @Override
        public int hashCode() {

            return hash;
        }

        @Override
        public boolean equals(final @Nullable Object other) {

            return this == other || other instanceof final IdentityKey key && get() != null && get() == key.get();
        }
    }
}
