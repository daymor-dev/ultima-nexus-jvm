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

package dev.daymor.ultimanexus.jvm.configuration.spring.export;

import java.util.Map;
import java.util.Optional;
import java.util.Set;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.task.TaskExecutionAutoConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.task.AsyncTaskExecutor;

import dev.daymor.ultimanexus.jvm.application.contract.security.FieldDisclosureDecisions;
import dev.daymor.ultimanexus.jvm.application.contract.security.Principal;
import dev.daymor.ultimanexus.jvm.application.contract.security.RestrictedFieldRegistry;
import dev.daymor.ultimanexus.jvm.application.contract.security.SecurityContextAccessor;
import dev.daymor.ultimanexus.jvm.application.port.output.export.BlockingReactiveExportPort;
import dev.daymor.ultimanexus.jvm.application.port.output.export.ExportColumns;
import dev.daymor.ultimanexus.jvm.application.port.output.export.ExportPort;
import dev.daymor.ultimanexus.jvm.application.port.output.export.ReactiveExportPort;
import dev.daymor.ultimanexus.jvm.infrastructure.export.csv.CsvExportPort;
import dev.daymor.ultimanexus.jvm.infrastructure.export.csv.ReactiveCsvExportPort;
import dev.daymor.ultimanexus.jvm.infrastructure.export.excel.ExcelExportPort;
import dev.daymor.ultimanexus.jvm.infrastructure.export.pdf.PdfExportPort;

/**
 * Registers each {@link ExportPort} renderer that is on the classpath as a
 * bean.
 *
 * <p>
 * Every renderer bean is contributed only when its own class is present, so
 * an application ships and registers only the formats it depends on: adding
 * the CSV module registers a CSV port, adding the Excel module registers an
 * Excel port, and so on. The generated export controller injects the full
 * {@code List<ExportPort>} and selects one by {@code format()}, so it never
 * needs to know which formats an application actually offers.
 * </p>
 *
 * <p>
 * Each renderer lives in its own nested {@code @Configuration} guarded by
 * {@link ConditionalOnClass}: the class condition must isolate the reference
 * so the JVM never loads a renderer whose module is absent. Each bean is
 * further {@link ConditionalOnMissingBean} on its concrete type, so an
 * application declaring its own tuned renderer — a semicolon-delimited CSV,
 * a landscape PDF — replaces that default without disabling the others.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    ExportPort
 * @since  0.9.0
 */
@AutoConfiguration
public class ExportAutoConfig {

    /** The bean name of the application's shared task executor. */
    private static final String APPLICATION_TASK_EXECUTOR
        = TaskExecutionAutoConfiguration.APPLICATION_TASK_EXECUTOR_BEAN_NAME;

    /**
     * Registers the column resolver every generated export endpoint injects.
     *
     * <p>
     * The resolver decides which columns a caller may read through the
     * shared {@code FieldDisclosureDecisions} seam, so an export honours the
     * same {@code @RestrictedField} masking the JSON serializers do. When no
     * restricted-field registry is present, every field is disclosed — the
     * same fallback the serializers apply — so an application without
     * field-level security still exports.
     * </p>
     *
     * @param  registryProvider the optional restricted-field registry.
     * @param  accessorProvider the optional caller-context accessor.
     * @return                  the export column resolver.
     */
    @Bean
    @ConditionalOnMissingBean(ExportColumns.class)
    ExportColumns exportColumns(
        final ObjectProvider<RestrictedFieldRegistry> registryProvider,
        final ObjectProvider<SecurityContextAccessor> accessorProvider) {

        final RestrictedFieldRegistry emptyRegistry = dtoType -> Map.of();
        final RestrictedFieldRegistry registry = registryProvider.getIfAvailable(() -> emptyRegistry);
        final SecurityContextAccessor accessor = accessorProvider.getIfAvailable(AnonymousAccessor::new);
        return new ExportColumns(new FieldDisclosureDecisions(registry, accessor));
    }

    /**
     * The accessor used when no application accessor is present, i.e. no
     * field-level security is on the classpath. It reports an anonymous,
     * role-less caller; the empty restricted-field registry means it is
     * never consulted, so every column is disclosed.
     *
     * @author Malcolm Rozé
     * @since  0.9.0
     */
    private static final class AnonymousAccessor implements SecurityContextAccessor {

        @Override
        public Optional<Principal> currentPrincipal() {

            return Optional.empty();
        }

        @Override
        public boolean hasRole(final String role) {

            return false;
        }

        @Override
        public Set<String> currentRoles() {

            return Set.of();
        }
    }

    /**
     * Registers the delimiter-separated CSV renderer when its module is
     * present.
     *
     * @author Malcolm Rozé
     * @since  0.9.0
     */
    @Configuration(proxyBeanMethods = false)
    @ConditionalOnClass(CsvExportPort.class)
    static class CsvExportConfiguration {

        /**
         * Contributes the CSV renderer.
         *
         * @return the CSV export port.
         */
        @Bean
        @ConditionalOnMissingBean(CsvExportPort.class)
        ExportPort csvExportPort() {

            return new CsvExportPort();
        }

        /**
         * Contributes the CSV renderer's reactive peer, which emits chunks
         * natively and so needs no render thread.
         *
         * @return the reactive CSV export port.
         */
        @Bean
        @ConditionalOnMissingBean(ReactiveCsvExportPort.class)
        ReactiveExportPort reactiveCsvExportPort() {

            return new ReactiveCsvExportPort();
        }
    }

    /**
     * Registers the Office Open XML workbook renderer when its module is
     * present.
     *
     * @author Malcolm Rozé
     * @since  0.9.0
     */
    @Configuration(proxyBeanMethods = false)
    @ConditionalOnClass(ExcelExportPort.class)
    static class ExcelExportConfiguration {

        /**
         * Contributes the Excel renderer.
         *
         * @return the Excel export port.
         */
        @Bean
        @ConditionalOnMissingBean(ExcelExportPort.class)
        ExportPort excelExportPort() {

            return new ExcelExportPort();
        }

        /**
         * Contributes the Excel renderer's reactive peer. The workbook
         * library writes into a stream, so the peer is the blocking renderer
         * driven on a virtual thread and streamed through a pipe.
         *
         * @param  taskExecutor the executor the render runs on.
         * @return              the reactive Excel export port.
         */
        @Bean
        @ConditionalOnMissingBean(name = "reactiveExcelExportPort")
        ReactiveExportPort
            reactiveExcelExportPort(@Qualifier(APPLICATION_TASK_EXECUTOR) final AsyncTaskExecutor taskExecutor) {

            return new BlockingReactiveExportPort(new ExcelExportPort(), taskExecutor);
        }
    }

    /**
     * Registers the paginated PDF renderer when its module is present.
     *
     * @author Malcolm Rozé
     * @since  0.9.0
     */
    @Configuration(proxyBeanMethods = false)
    @ConditionalOnClass(PdfExportPort.class)
    static class PdfExportConfiguration {

        /**
         * Contributes the PDF renderer.
         *
         * @return the PDF export port.
         */
        @Bean
        @ConditionalOnMissingBean(PdfExportPort.class)
        ExportPort pdfExportPort() {

            return new PdfExportPort();
        }

        /**
         * Contributes the PDF renderer's reactive peer. The document library
         * writes into a stream, so the peer is the blocking renderer driven
         * on a virtual thread and streamed through a pipe.
         *
         * @param  taskExecutor the executor the render runs on.
         * @return              the reactive PDF export port.
         */
        @Bean
        @ConditionalOnMissingBean(name = "reactivePdfExportPort")
        ReactiveExportPort
            reactivePdfExportPort(@Qualifier(APPLICATION_TASK_EXECUTOR) final AsyncTaskExecutor taskExecutor) {

            return new BlockingReactiveExportPort(new PdfExportPort(), taskExecutor);
        }
    }
}
