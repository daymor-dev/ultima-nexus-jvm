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

import java.util.List;

import dev.daymor.ultimanexus.jvm.processor.common.client.ClientOperationDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.client.ClientOperationKind;
import dev.daymor.ultimanexus.jvm.processor.common.client.ClientPathBase;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.NamingConventions;
import dev.daymor.ultimanexus.jvm.processor.common.export.ExportConfig;

/**
 * Plans the typed client's download methods — one per format the entity's
 * {@code @Export} declares.
 *
 * <p>
 * Each format becomes its own method rather than one method taking a format
 * argument, so a caller cannot ask for a format the entity does not serve:
 * the set of downloads is fixed at generation time and the compiler enforces
 * it. The response is the neutral {@code ClientFile}, the same carrier the
 * store-file download already returns, so a caller streams an export exactly
 * as it streams any other file.
 * </p>
 *
 * {@snippet :
 * ClientExportPlanner.plan(ops, exportConfig);
 * }
 *
 * @author Malcolm Rozé
 * @see    ExportConfig
 * @since  0.9.0
 */
final class ClientExportPlanner {

    /** The HTTP method a download issues. */
    private static final String GET = "GET";

    /** The generated method-name prefix. */
    private static final String METHOD_PREFIX = "export";

    private ClientExportPlanner() {

        // Not instantiable
    }

    /**
     * Appends one download operation per declared export format.
     *
     * @param operations   the accumulating operation list.
     * @param exportConfig the resolved export configuration.
     */
    static void plan(final List<ClientOperationDescriptor> operations, final ExportConfig exportConfig) {

        for (final String extension: FrontendExportActions.extensions(exportConfig)) {

            operations.add(new ClientOperationDescriptor(METHOD_PREFIX + NamingConventions.capitalize(extension), GET,
                "/export." + extension, List.of(), List.of(), null, ClientClassNames.CLIENT_FILE, null,
                ClientOperationKind.DOWNLOAD, ClientPathBase.ENTITY));
        }
    }
}
