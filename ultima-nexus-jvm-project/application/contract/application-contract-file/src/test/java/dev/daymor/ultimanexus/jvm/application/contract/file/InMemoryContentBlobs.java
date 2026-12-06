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

package dev.daymor.ultimanexus.jvm.application.contract.file;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.locks.ReentrantLock;

/**
 * A reference-counted blob ledger held in memory, answering each primitive atomically like a database
 * row would.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class InMemoryContentBlobs implements ContentBlobs {

    /** Makes each primitive atomic. */
    private final ReentrantLock monitor = new ReentrantLock();

    /** The storage key of each checksum. */
    private final Map<String, String> keys = new HashMap<>();

    /** The references held on each checksum. */
    private final Map<String, Integer> references = new HashMap<>();

    /** How many {@code acquire} calls answer {@code false} before behaving, to model a blob dropped meanwhile. */
    private int refusedAcquisitions;

    void refuseNextAcquisitions(final int count) {

        monitor.lock();

        try {

            this.refusedAcquisitions = count;
        } finally {

            monitor.unlock();
        }
    }

    int referencesTo(final String checksum) {

        monitor.lock();

        try {

            return references.getOrDefault(checksum, 0);
        } finally {

            monitor.unlock();
        }
    }

    @Override
    public boolean create(final String checksum, final String storageKey) {

        monitor.lock();

        try {

            if (keys.containsKey(checksum)) {

                return false;
            }
            keys.put(checksum, storageKey);
            references.put(checksum, 1);

            return true;
        } finally {

            monitor.unlock();
        }
    }

    @Override
    public boolean acquire(final String checksum) {

        monitor.lock();

        try {

            if (refusedAcquisitions > 0) {

                refusedAcquisitions--;

                return false;
            }

            if (!keys.containsKey(checksum)) {

                return false;
            }
            references.merge(checksum, 1, Integer::sum);

            return true;
        } finally {

            monitor.unlock();
        }
    }

    @Override
    public Optional<String> storageKeyOf(final String checksum) {

        monitor.lock();

        try {

            return Optional.ofNullable(keys.get(checksum));
        } finally {

            monitor.unlock();
        }
    }

    @Override
    public void decrement(final String checksum) {

        monitor.lock();

        try {

            references.merge(checksum, -1, Integer::sum);
        } finally {

            monitor.unlock();
        }
    }

    @Override
    public boolean dropIfUnreferenced(final String checksum) {

        monitor.lock();

        try {

            if (references.getOrDefault(checksum, 1) > 0) {

                return false;
            }
            keys.remove(checksum);
            references.remove(checksum);

            return true;
        } finally {

            monitor.unlock();
        }
    }
}
