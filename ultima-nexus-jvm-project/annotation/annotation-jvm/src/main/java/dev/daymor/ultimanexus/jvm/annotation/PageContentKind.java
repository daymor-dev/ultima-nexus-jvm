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

package dev.daymor.ultimanexus.jvm.annotation;

/**
 * The kind of a {@link GeneratePage.ContentBlock content block} on a declared
 * page — a heading, a paragraph, or a raw HTML fragment.
 *
 * <p>
 * Each backend renders a block for its medium: a {@link #HEADING} as a heading
 * element, a {@link #PARAGRAPH} as a paragraph, and {@link #HTML} as verbatim
 * markup.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    GeneratePage
 * @since  0.9.0
 */
public enum PageContentKind {

    /** A section heading. */
    HEADING,

    /** A paragraph of plain text. */
    PARAGRAPH,

    /** A raw HTML block inserted verbatim. */
    HTML
}
