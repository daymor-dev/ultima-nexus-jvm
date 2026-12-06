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

package dev.daymor.ultimanexus.jvm.processor.common.adapter;

import java.util.ArrayList;
import java.util.List;

import dev.daymor.ultimanexus.jvm.processor.source.SourceAnnotation;

/**
 * Reads a {@code @GeneratePage} annotation into a neutral
 * {@link PageDirective}, from a language-neutral source model.
 *
 * <p>
 * Entity references are carried as declared simple names rather than qualified
 * ones, because the page generator names the generated view and accessor types
 * from them and resolves their package separately.
 * </p>
 *
 * {@snippet :
 *
 * PageDirective directive = SourcePageDirectiveReader.read(annotation);
 * }
 *
 * @author Malcolm Rozé
 * @see    PageDirective
 * @since  0.9.0
 */
public final class SourcePageDirectiveReader {

    /** The {@code @GeneratePage} route attribute name. */
    private static final String ROUTE_ATTR = "route";

    /** The {@code @GeneratePage} title attribute name. */
    private static final String TITLE_ATTR = "title";

    /** The {@code @GeneratePage} content attribute name. */
    private static final String CONTENT_ATTR = "content";

    /** The {@code @GeneratePage} entities attribute name. */
    private static final String ENTITIES_ATTR = "entities";

    /** The {@code @GeneratePage} backends attribute name. */
    private static final String BACKENDS_ATTR = "backends";

    /** The {@code @ContentBlock} kind attribute name. */
    private static final String KIND_ATTR = "kind";

    /** The {@code @ContentBlock} text attribute name. */
    private static final String TEXT_ATTR = "text";

    private SourcePageDirectiveReader() {

        // Not instantiable
    }

    /**
     * Reads the {@code @GeneratePage} annotation into a neutral directive.
     *
     * @param  annotation the {@code @GeneratePage} annotation.
     * @return            the neutral directive.
     */
    public static PageDirective read(final SourceAnnotation annotation) {

        final List<PageDirective.Block> blocks = new ArrayList<>();

        for (final SourceAnnotation block: annotation.annotationArrayValue(CONTENT_ATTR)) {

            blocks.add(new PageDirective.Block(block.enumValue(KIND_ATTR).orElse(""),
                block.stringValue(TEXT_ATTR).orElse("")));
        }
        final List<String> entityRefs = new ArrayList<>();

        for (final String qualifiedName: annotation.classArrayValue(ENTITIES_ATTR)) {

            entityRefs.add(simpleName(qualifiedName));
        }
        return new PageDirective(annotation.stringValue(ROUTE_ATTR).orElse(""),
            annotation.stringValue(TITLE_ATTR).orElse(""), blocks, entityRefs,
            annotation.stringArrayValue(BACKENDS_ATTR));
    }

    private static String simpleName(final String qualifiedName) {

        final int lastDot = qualifiedName.lastIndexOf('.');

        if (lastDot < 0) {

            return qualifiedName;
        }
        return qualifiedName.substring(lastDot + 1);
    }
}
