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

import dev.daymor.ultimanexus.jvm.processor.source.SourceAnnotation;

/**
 * Reads a {@code @GenerateClient} annotation into a neutral
 * {@link ClientDirective}, from a language-neutral source model.
 *
 * <p>
 * Both attributes fall back to the empty string when unwritten, which is how a
 * defaulted service name and base path reach the client generator.
 * </p>
 *
 * {@snippet :
 *
 * ClientDirective directive = SourceClientDirectiveReader.read(annotation);
 * }
 *
 * @author Malcolm Rozé
 * @see    ClientDirective
 * @see    SourceAdapterPlanReader
 * @since  0.9.0
 */
public final class SourceClientDirectiveReader {

    /** The {@code @GenerateClient} service attribute name. */
    private static final String SERVICE_ATTR = "service";

    /** The {@code @GenerateClient} base-path attribute name. */
    private static final String BASE_PATH_ATTR = "basePath";

    /** The {@code @GenerateClient} pages attribute name. */
    private static final String PAGES_ATTR = "pages";

    private SourceClientDirectiveReader() {

        // Not instantiable
    }

    /**
     * Reads the {@code @GenerateClient} annotation into a neutral directive.
     *
     * @param  annotation the {@code @GenerateClient} annotation.
     * @return            the neutral directive.
     */
    public static ClientDirective read(final SourceAnnotation annotation) {

        return new ClientDirective(annotation.stringValue(SERVICE_ATTR).orElse(""),
            annotation.stringValue(BASE_PATH_ATTR).orElse(""), annotation.booleanValue(PAGES_ATTR).orElse(false));
    }
}
