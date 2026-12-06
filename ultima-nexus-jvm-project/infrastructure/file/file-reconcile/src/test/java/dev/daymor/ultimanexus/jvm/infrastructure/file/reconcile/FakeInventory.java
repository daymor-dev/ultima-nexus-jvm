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

package dev.daymor.ultimanexus.jvm.infrastructure.file.reconcile;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.stream.Stream;

import dev.daymor.ultimanexus.jvm.application.contract.file.FileInventoryPort;
import dev.daymor.ultimanexus.jvm.application.contract.file.FileStorageException;
import dev.daymor.ultimanexus.jvm.application.contract.file.StoredObject;

/**
 * An in-memory store that remembers what was removed and whether every listing was closed.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class FakeInventory implements FileInventoryPort {

    /** The length of every object. */
    static final long SIZE = 10L;

    /** The objects of each bucket. */
    private final Map<String, Map<String, StoredObject>> buckets = new TreeMap<>();

    /** The objects removed, as {@code bucket/key}. */
    private final List<String> removals = new ArrayList<>();

    /** The keys whose removal fails. */
    private final List<String> failing = new ArrayList<>();

    /** How many listings were opened. */
    private int opened;

    /** How many listings were closed. */
    private int closed;

    /** What runs just before an object is described, to simulate a concurrent change. */
    private Runnable hook = () -> {

    };

    FakeInventory put(final String bucket, final String key, final Instant modified) {

        buckets.computeIfAbsent(bucket, name -> new TreeMap<>()).put(key, new StoredObject(key, SIZE, modified));
        return this;
    }

    FakeInventory failRemoving(final String key) {

        failing.add(key);
        return this;
    }

    FakeInventory beforeStat(final Runnable action) {

        hook = action;
        return this;
    }

    FakeInventory removeQuietly(final String bucket, final String key) {

        buckets.getOrDefault(bucket, Map.of()).remove(key);
        return this;
    }

    List<String> removed() {

        return removals;
    }

    boolean allListingsClosed() {

        return opened == closed;
    }

    @Override
    public Stream<StoredObject> list(final String bucket) {

        opened++;
        return List.copyOf(buckets.getOrDefault(bucket, Map.of()).values()).stream().onClose(() -> closed++);
    }

    @Override
    public Optional<StoredObject> stat(final String bucket, final String key) {

        hook.run();
        return Optional.ofNullable(buckets.getOrDefault(bucket, Map.of()).get(key));
    }

    @Override
    public void remove(final String bucket, final String key) {

        if (failing.contains(key)) {

            throw new FileStorageException("cannot remove " + key);
        }
        removals.add(bucket + '/' + key);
        buckets.getOrDefault(bucket, Map.of()).remove(key);
    }
}
