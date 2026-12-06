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

import java.util.ArrayList;
import java.util.List;

/**
 * A listener that remembers everything it was told, in order.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class RecordingListener implements ReconcileListener {

    /** The orphans delivered. */
    private final List<Orphan> found = new ArrayList<>();

    /** The refused buckets delivered. */
    private final List<String> refusals = new ArrayList<>();

    /** The dangling rows delivered. */
    private final List<DanglingRow> rows = new ArrayList<>();

    /** The kinds of event, in the order they came. */
    private final List<String> kinds = new ArrayList<>();

    List<Orphan> orphans() {

        return found;
    }

    List<String> refusedBuckets() {

        return refusals;
    }

    List<DanglingRow> danglingRows() {

        return rows;
    }

    List<String> order() {

        return kinds;
    }

    @Override
    public void orphan(final Orphan orphan) {

        found.add(orphan);
        kinds.add("orphan");
    }

    @Override
    public void refused(final String bucket) {

        refusals.add(bucket);
        kinds.add("refused");
    }

    @Override
    public void dangling(final DanglingRow row) {

        rows.add(row);
        kinds.add("dangling");
    }
}
