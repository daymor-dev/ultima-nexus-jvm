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
import java.util.EnumSet;
import java.util.List;

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.annotation.ExportFormat;
import dev.daymor.ultimanexus.jvm.processor.common.client.ClientOperationDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.client.ClientOperationKind;
import dev.daymor.ultimanexus.jvm.processor.common.export.ExportConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link ClientExportPlanner}, verifying that each declared
 * export format contributes one typed-client download method and that an
 * entity without {@code @Export} contributes none.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ClientExportPlannerTest {

    private static ExportConfig config(final ExportFormat... formats) {

        return new ExportConfig(true, EnumSet.copyOf(List.of(formats)), List.of(), "", -1);
    }

    private static List<ClientOperationDescriptor> plan(final ExportConfig exportConfig) {

        final List<ClientOperationDescriptor> operations = new ArrayList<>();
        ClientExportPlanner.plan(operations, exportConfig);
        return operations;
    }

    @Test
    void shouldPlanNoOperationWhenExportDisabled() {

        assertThat(plan(ExportConfig.disabled())).isEmpty();
    }

    @Test
    void shouldPlanOneDownloadPerDeclaredFormat() {

        final List<ClientOperationDescriptor> operations = plan(config(ExportFormat.CSV, ExportFormat.EXCEL));

        assertThat(operations).extracting(ClientOperationDescriptor::methodName)
            .containsExactlyInAnyOrder("exportCsv", "exportXlsx");
    }

    @Test
    void shouldTargetTheGeneratedExportEndpoint() {

        final List<ClientOperationDescriptor> operations = plan(config(ExportFormat.CSV));

        assertThat(operations).singleElement().satisfies(operation -> {

            assertThat(operation.pathTemplate()).isEqualTo("/export.csv");
            assertThat(operation.method()).isEqualTo("GET");
            assertThat(operation.pathParameters()).isEmpty();
            assertThat(operation.requestBodyType()).isNull();
        });
    }

    @Test
    void shouldReturnTheNeutralFileCarrier() {

        final List<ClientOperationDescriptor> operations = plan(config(ExportFormat.PDF));

        assertThat(operations).singleElement().satisfies(operation -> {

            assertThat(operation.methodName()).isEqualTo("exportPdf");
            assertThat(operation.responseType()).isEqualTo(ClientClassNames.CLIENT_FILE);
            assertThat(operation.elementType()).as("a download is a single file, never a collection").isNull();
        });
    }

    // Marked so a client that cannot decode a file, the multiplatform one, streams it instead.
    @Test
    void shouldPlanTheExportAsStreamedDownload() {

        final List<ClientOperationDescriptor> operations = plan(config(ExportFormat.CSV));

        assertThat(operations).extracting(ClientOperationDescriptor::kind)
            .containsExactly(ClientOperationKind.DOWNLOAD);
    }
}
