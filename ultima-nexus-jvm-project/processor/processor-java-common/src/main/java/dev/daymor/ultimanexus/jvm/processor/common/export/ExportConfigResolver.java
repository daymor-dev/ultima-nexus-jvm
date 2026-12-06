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

package dev.daymor.ultimanexus.jvm.processor.common.export;

import java.util.LinkedHashSet;
import java.util.Optional;
import java.util.Set;

import dev.daymor.ultimanexus.jvm.annotation.ExportFormat;
import dev.daymor.ultimanexus.jvm.processor.source.SourceAnnotation;
import dev.daymor.ultimanexus.jvm.processor.source.SourceType;

/**
 * Resolves the {@code @Export} annotation on a {@code @GenerateStack} type
 * into an {@link ExportConfig}.
 *
 * <p>
 * An entity with no {@code @Export} annotation resolves to
 * {@link ExportConfig#disabled()}. A present annotation with no listed
 * fields resolves to a configuration that exports every readable field;
 * listing fields narrows it. An empty file name leaves it to be derived,
 * and a non-positive row ceiling leaves the export unbounded.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    ExportConfig
 * @since  0.9.0
 */
public final class ExportConfigResolver {

    /** The fully-qualified name of the {@code @Export} annotation. */
    private static final String EXPORT_FQN = "dev.daymor.ultimanexus.jvm.annotation.Export";

    /** The {@code formats} attribute carrying the requested formats. */
    private static final String FORMATS_ATTR = "formats";

    /** The {@code fields} attribute carrying the exported field names. */
    private static final String FIELDS_ATTR = "fields";

    /** The {@code fileName} attribute carrying the download base name. */
    private static final String FILE_NAME_ATTR = "fileName";

    /** The {@code maxRows} attribute carrying the row ceiling. */
    private static final String MAX_ROWS_ATTR = "maxRows";

    /** The row ceiling applied when the annotation names none. */
    private static final long UNBOUNDED = -1;

    private ExportConfigResolver() {

        // Not instantiable
    }

    /**
     * Resolves the export configuration from a language-neutral declaration.
     *
     * {@snippet :
     *
     * ExportConfig config = ExportConfigResolver.resolve(sourceType);
     * }
     *
     * @param  sourceType the annotated declaration.
     * @return            the resolved configuration — never {@code null}.
     */
    public static ExportConfig resolve(final SourceType sourceType) {

        final Optional<SourceAnnotation> export = sourceType.annotation(EXPORT_FQN);

        if (export.isEmpty()) {

            return ExportConfig.disabled();
        }
        final SourceAnnotation annotation = export.get();
        final Set<ExportFormat> formats = new LinkedHashSet<>();

        for (final String name: annotation.enumArrayValue(FORMATS_ATTR)) {

            formats.add(ExportFormat.valueOf(name));
        }

        if (formats.isEmpty()) {

            formats.add(ExportFormat.CSV);
        }
        return new ExportConfig(true, formats, annotation.stringArrayValue(FIELDS_ATTR),
            annotation.stringValue(FILE_NAME_ATTR).orElse(""), annotation.longValue(MAX_ROWS_ATTR).orElse(UNBOUNDED));
    }
}
