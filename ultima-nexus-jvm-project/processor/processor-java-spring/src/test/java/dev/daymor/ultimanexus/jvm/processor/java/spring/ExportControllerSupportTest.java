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

package dev.daymor.ultimanexus.jvm.processor.java.spring;

import java.util.EnumSet;
import java.util.List;

import com.squareup.javapoet.JavaFile;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.annotation.ExportFormat;
import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.SourceKind;
import dev.daymor.ultimanexus.jvm.processor.common.async.AsyncConfig;
import dev.daymor.ultimanexus.jvm.processor.common.bulk.BulkConfig;
import dev.daymor.ultimanexus.jvm.processor.common.export.ExportConfig;
import dev.daymor.ultimanexus.jvm.processor.common.openapi.ApiInfoConfig;
import dev.daymor.ultimanexus.jvm.processor.common.openapi.ApiSecurityConfig;
import dev.daymor.ultimanexus.jvm.processor.java.spring.ControllerClassGenerator.OnTheFlyMode;
import dev.daymor.ultimanexus.jvm.processor.java.spring.ControllerClassGenerator.WeaveOptions;
import dev.daymor.ultimanexus.jvm.processor.java.spring.export.ExportControllerSupport;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link ExportControllerSupport}, verifying that an
 * {@code @Export}-annotated entity emits the streaming download endpoints on
 * the generated controller and that an entity without {@code @Export} is
 * left unchanged.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ExportControllerSupportTest {

    /** The export seam superinterface the controller implements. */
    private static final String EXPORT_INTERFACE = "MvcControllerExport<UUID, CompanyEntity>";

    /** The generated CSV mapping. */
    private static final String CSV_MAPPING = "@GetMapping(\"/export.csv\")";

    /** The generated Excel mapping. */
    private static final String EXCEL_MAPPING = "@GetMapping(\"/export.xlsx\")";

    @Test
    void shouldEmitExportEndpointsWhenExportEnabled() {

        final String code
            = generate(new ExportConfig(true, EnumSet.of(ExportFormat.CSV, ExportFormat.EXCEL), List.of(), "", -1));

        assertThat(code).as("implements the export seam").contains(EXPORT_INTERFACE);
        assertThat(code).as("csv endpoint").contains(CSV_MAPPING);
        assertThat(code).as("excel endpoint").contains(EXCEL_MAPPING);
        assertThat(code).as("injects the columns resolver").contains("ExportColumns exportColumns");
        assertThat(code).as("injects all export ports as a list").contains("List<ExportPort> exportPorts");
        assertThat(code).as("resolves columns against the read DTO through the resolver")
            .contains("exportColumns.resolve(")
            .contains(".class, List.of(\"name\"))");
        assertThat(code).as("walks the read side").contains("new PagedExportRows<>(exportReadPort");
    }

    @Test
    void shouldMapEachFormatToItsInjectedPort() {

        final String code = generate(new ExportConfig(true, EnumSet.of(ExportFormat.CSV), List.of(), "", -1));

        assertThat(code).as("selects the port by its declared format")
            .contains("exportPorts.stream().filter(port -> port.format() == format)");
        assertThat(code).as("delegates the mapping to the seam").contains("export(ExportFormat.CSV, query)");
        assertThat(code).as("the mapping binds the entity-typed query, never a raw Object")
            .contains("FindAllQuery<CompanyEntity> query")
            .doesNotContain("FindAllQuery<Object>");
    }

    @Test
    void shouldRenderRowMapperFromEntityGetters() {

        final String code = generate(new ExportConfig(true, EnumSet.of(ExportFormat.CSV), List.of(), "", -1));

        assertThat(code).as("maps a property to its getter").contains("case \"name\" -> model.getName()");
    }

    @Test
    void shouldRenderRowMapperFromRecordAccessorsWhenTheDomainIsTheAuthorsRecord() {

        final EntityMetadata split = GeneratorTestHelper.splitMetadata(CrudOperationSet.all(),
            List.of(GeneratorTestHelper.NAME_PROPERTY), SourceKind.RECORD);

        final String code = generate(split, new ExportConfig(true, EnumSet.of(ExportFormat.CSV), List.of(), "", -1));

        assertThat(code).as("reads the component of the author's record")
            .contains("case \"name\" -> model.name()")
            .doesNotContain("model.getName()");
    }

    @Test
    void shouldPassTheDeclaredRowCeilingToTheRowWalker() {

        final String code = generate(new ExportConfig(true, EnumSet.of(ExportFormat.CSV), List.of(), "", 10_000));

        assertThat(code).as("a declared maxRows bounds the walk at runtime")
            .contains("new PagedExportRows<>(exportReadPort, query,")
            .contains(", 10000L)");
    }

    @Test
    void shouldOmitTheRowCeilingWhenNoneDeclared() {

        final String code = generate(new ExportConfig(true, EnumSet.of(ExportFormat.CSV), List.of(), "", -1));

        assertThat(code).as("no ceiling means the unbounded constructor").doesNotContain(", -1L)");
    }

    @Test
    void shouldEmitNothingWhenExportDisabled() {

        final String code = generate(ExportConfig.disabled());

        assertThat(code).as("no export seam").doesNotContain("MvcControllerExport");
        assertThat(code).as("no export mapping").doesNotContain("/export.");
    }

    private static String generate(final ExportConfig exportConfig) {

        return generate(GeneratorTestHelper.metadata(CrudOperationSet.all(), List.of(GeneratorTestHelper.NAME_PROPERTY),
            SourceKind.RECORD), exportConfig);
    }

    private static String generate(final EntityMetadata meta, final ExportConfig exportConfig) {

        final WeaveOptions options = new WeaveOptions(BulkConfig.disabled(), OnTheFlyMode.DISABLED, false,
            ApiSecurityConfig.disabled(), ApiInfoConfig.disabled(), AsyncConfig.disabled(), exportConfig);
        final JavaFile file
            = new ControllerClassGenerator(meta, GeneratorTestHelper.PROCESSOR_NAME, false, false, false, options)
                .generate();
        return file.toString();
    }
}
