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

package dev.daymor.ultimanexus.jvm.example.spring.crud.annotation;

import java.util.List;
import java.util.Set;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.annotation.GenerateEntity;

/**
 * Blog article with auto-detected
 * {@code @ElementCollection} mappings for its simple value
 * collections — a zero-annotation showcase of
 * element-collection detection.
 *
 * <p>
 * The generator emits:
 * </p>
 * <ul>
 * <li>{@code @ElementCollection @CollectionTable(name =
 * "article_tags", joinColumns = @JoinColumn(name =
 * "article_id")) @Column(name = "tag", nullable = false)} for
 * the {@code tags} component — {@code Set<String>} → composite
 * PK, element-wise DML.</li>
 * <li>The same plus {@code @OrderColumn(name =
 * "sections_order")} for the {@code sections} component —
 * {@code List<String>} preserves declaration order without
 * falling into Hibernate's "delete-all, re-insert-all" bag
 * trap.</li>
 * <li>{@code @Enumerated(STRING)} on the {@code states}
 * component's value column because its element type is the
 * {@link State} enum.</li>
 * </ul>
 *
 * @param  id       the generated identifier
 * @param  title    the article title
 * @param  tags     unordered tag labels
 * @param  sections ordered section headings
 * @param  states   publication lifecycle states
 * @author          Malcolm Rozé
 * @since           0.9.0
 */
@GenerateEntity
public record Article(
    @Nullable UUID id, String title, Set<String> tags, List<String> sections, Set<Article.State> states) {

    /** Publication lifecycle state for an {@link Article}. */
    public enum State {

        /** Work in progress — not yet visible to readers. */
        DRAFT,

        /** Live and visible. */
        PUBLISHED,

        /** Retired from the feed but preserved for the record. */
        ARCHIVED
    }
}
