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

import java.util.EnumSet;
import java.util.List;

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.annotation.ExportFormat;
import dev.daymor.ultimanexus.jvm.processor.common.export.ExportConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link FrontendExportActions}, verifying that each declared
 * export format becomes a neutral download action pointing at the generated
 * endpoint.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class FrontendExportActionsTest {

    /** The REST path the download actions resolve against, under the API prefix. */
    private static final String BASE = "/companies";

    private static ExportConfig config(final ExportFormat... formats) {

        return new ExportConfig(true, EnumSet.copyOf(List.of(formats)), List.of(), "", -1);
    }

    @Test
    void shouldOfferNoExtensionWhenExportDisabled() {

        assertThat(FrontendExportActions.extensions(ExportConfig.disabled())).isEmpty();
    }

    @Test
    void shouldMapEachFormatToItsFileExtension() {

        assertThat(FrontendExportActions.extensions(config(ExportFormat.CSV, ExportFormat.EXCEL, ExportFormat.PDF)))
            .containsExactlyInAnyOrder("csv", "xlsx", "pdf");
    }

    @Test
    void shouldRenderAnEmptyLiteralWhenExportDisabled() {

        // A standalone CodeBlock.toString() inlines fully-qualified names; the
        // emitted file imports them. Assert the shape, not the qualification.
        assertThat(FrontendExportActions.literal(ExportConfig.disabled(), BASE).toString()).endsWith("List.of()");
    }

    @Test
    void shouldRenderOneDownloadActionPerFormat() {

        final String literal = FrontendExportActions.literal(config(ExportFormat.CSV), BASE).toString();

        assertThat(literal).as("a download resolves to the EXPORT kind and the generated endpoint")
            .contains("UiActionKind.EXPORT")
            .contains("apiPrefix + \"/companies/export.csv\"")
            .contains("\"Export CSV\"");
    }

    @Test
    void shouldRenderDownloadThatNeitherNavigatesNorConfirms() {

        final String literal = FrontendExportActions.literal(config(ExportFormat.CSV), BASE).toString();

        assertThat(literal).as("a download names no operation and needs no confirmation").endsWith("null, false))");
    }
}
