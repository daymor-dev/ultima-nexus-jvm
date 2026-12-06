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

package dev.daymor.ultimanexus.jvm.infrastructure.frontend.htmx;

import java.util.Comparator;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

/**
 * The startup-populated registry of the generated htmx views, backing the shared
 * layout's navigation bar and the default index page.
 *
 * <p>
 * Each generated {@code {Entity}HtmxController} registers its list view here as it
 * is constructed; the shared layout and the generated index read the collected
 * entries, so a multi-entity htmx app gains cross-view navigation and a landing
 * page with no hand-written menu. Registration is keyed by path and idempotent,
 * and the returned entries are ordered by title for a stable menu.
 * </p>
 *
 * {@snippet :
 *
 * navRegistry.register("Blog Posts", "/ui/blog-posts");
 * List<HtmxNavEntry> entries = navRegistry.entries();
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class HtmxNavRegistry {

    /** The registered entries, keyed by path so registration is idempotent. */
    private final ConcurrentMap<String, HtmxNavEntry> entriesByPath = new ConcurrentHashMap<>();

    /**
     * Registers a generated view's navigation entry, replacing any prior entry for
     * the same path.
     *
     * @param title the human-readable navigation label
     * @param path  the list path the entry links to
     */
    public void register(final String title, final String path) {

        entriesByPath.put(path, new HtmxNavEntry(title, path));
    }

    /**
     * Returns the registered entries, ordered by title.
     *
     * @return the navigation entries, ordered by title and never {@code null}
     */
    public List<HtmxNavEntry> entries() {

        return entriesByPath.values().stream().sorted(Comparator.comparing(HtmxNavEntry::title)).toList();
    }
}
