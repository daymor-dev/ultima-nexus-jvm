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

/**
 * A single navigation entry the shared htmx layout links to — a generated view's
 * human title and its list path.
 *
 * <p>
 * The generated {@code {Entity}HtmxController}s register one of these with the
 * {@link HtmxNavRegistry} at startup, and the shared layout renders the collected
 * entries as the top navigation bar, so every generated htmx page links to every
 * other generated view with no hand-written menu.
 * </p>
 *
 * {@snippet :
 *
 * HtmxNavEntry entry = new HtmxNavEntry("Blog Posts", "/ui/blog-posts");
 * }
 *
 * @param  title the human-readable navigation label
 * @param  path  the list path the entry links to (for example {@code "/ui/blog-posts"})
 * @author       Malcolm Rozé
 * @since        0.9.0
 */
public record HtmxNavEntry(String title, String path) {}
