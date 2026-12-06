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

package dev.daymor.ultimanexus.jvm.processor.java.spring.stack;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;

import dev.daymor.ultimanexus.jvm.annotation.ExportFormat;
import dev.daymor.ultimanexus.jvm.processor.common.export.ExportConfig;
import dev.daymor.ultimanexus.jvm.processor.common.internal.Internal;

/**
 * Renders an entity's {@code @Export} formats as the neutral UI actions a
 * generated frontend offers.
 *
 * <p>
 * Both frontend backends resolve a download the same way — through
 * {@code UiActionKind.EXPORT} — so the formats are turned into neutral
 * actions once here rather than shaped separately per backend. An entity
 * with no {@code @Export} yields no actions and the views render exactly as
 * before.
 * </p>
 *
 * {@snippet :
 *
 * CodeBlock actions = FrontendExportActions.literal(exportConfig, "/companies");
 * }
 *
 * @author Malcolm Rozé
 * @see    ExportConfig
 * @since  0.9.0
 */
@Internal
public final class FrontendExportActions {

    /** The prefix of every generated download control's label. */
    private static final String LABEL_PREFIX = "Export ";

    private FrontendExportActions() {

        // Not instantiable
    }

    /**
     * Returns the file extensions the entity offers, in declaration order.
     *
     * @param  exportConfig the resolved export configuration.
     * @return              the extensions, empty when no export is declared.
     */
    public static List<String> extensions(final ExportConfig exportConfig) {

        if (!exportConfig.isEnabled()) {

            return List.of();
        }
        final List<String> extensions = new ArrayList<>();

        for (final ExportFormat format: exportConfig.formats()) {

            extensions.add(extension(format));
        }
        return extensions;
    }

    /**
     * Renders the download actions as a {@code List.of(...)} literal.
     *
     * @param  exportConfig the resolved export configuration.
     * @param  restPath     the entity's REST path; the download resolves
     *                      against it under the API prefix the generated view
     *                      holds, where the export endpoint is mounted.
     * @return              the literal, {@code List.of()} when no export is
     *                      declared.
     */
    public static CodeBlock literal(final ExportConfig exportConfig, final String restPath) {

        final CodeBlock.Builder literal = CodeBlock.builder().add("$T.of(", ClassName.get(List.class));
        final List<String> extensions = extensions(exportConfig);

        for (int i = 0; i < extensions.size(); i++) {

            if (i > 0) {

                literal.add(", ");
            }
            literal.add(action(extensions.get(i), restPath));
        }
        return literal.add(")").build();
    }

    private static CodeBlock action(final String extension, final String restPath) {

        // Locale.ROOT: the emitted label must not vary with the build machine's
        // locale — a Turkish default uppercases 'i' to a dotted 'İ'.
        return CodeBlock.of("new $T($S, $T.EXPORT, $L, null, false)", FrontendClassNames.UI_ACTION,
            LABEL_PREFIX + extension.toUpperCase(Locale.ROOT), FrontendClassNames.UI_ACTION_KIND,
            FrontendApiPrefix.resource(restPath + "/export." + extension));
    }

    private static String extension(final ExportFormat format) {

        return switch (format) {

            case CSV -> "csv";
            case EXCEL -> "xlsx";
            case PDF -> "pdf";
        };
    }
}
