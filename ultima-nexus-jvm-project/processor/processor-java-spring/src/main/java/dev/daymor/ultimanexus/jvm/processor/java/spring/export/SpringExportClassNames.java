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

package dev.daymor.ultimanexus.jvm.processor.java.spring.export;

import com.squareup.javapoet.ClassName;

import dev.daymor.ultimanexus.jvm.processor.common.internal.Internal;

/**
 * Centralised {@link ClassName} constants for the export types emitted into
 * a generated controller.
 *
 * <p>
 * Mirrors the {@code SpringHttpClassNames} convention: the export controller
 * support references these constants rather than inlining
 * {@code ClassName.get(package, name)} string pairs.
 * </p>
 *
 * {@snippet :
 * builder.addSuperinterface(ParameterizedTypeName.get(SpringExportClassNames.MVC_CONTROLLER_EXPORT, id, model));
 * }
 *
 * @author Malcolm Rozé
 * @see    "dev.daymor.ultimanexus.jvm.application.port.output.export.ExportPort"
 * @since  0.9.0
 */
@Internal
@SuppressWarnings("PMD.DataClass")
public final class SpringExportClassNames {

    /** {@code MvcControllerExport} — the streaming export controller seam. */
    public static final ClassName MVC_CONTROLLER_EXPORT = ClassName.get(Packages.MVC_EXPORT, "MvcControllerExport");

    /** {@code ExportPort} — the vendor-neutral document renderer seam. */
    public static final ClassName EXPORT_PORT = ClassName.get(Packages.EXPORT, "ExportPort");

    /** {@code ExportColumn} — one resolved, disclosure-narrowed column. */
    public static final ClassName EXPORT_COLUMN = ClassName.get(Packages.EXPORT, "ExportColumn");

    /** {@code ExportColumns} — resolves the disclosure-narrowed column list. */
    public static final ClassName EXPORT_COLUMNS = ClassName.get(Packages.EXPORT, "ExportColumns");

    /** {@code ExportRow} — the per-property row accessor. */
    public static final ClassName EXPORT_ROW = ClassName.get(Packages.EXPORT, "ExportRow");

    /** {@code PagedExportRows} — walks the read side one page at a time. */
    public static final ClassName PAGED_EXPORT_ROWS = ClassName.get(Packages.EXPORT, "PagedExportRows");

    /** {@code ExportFormat} — the requested document-format enum. */
    public static final ClassName EXPORT_FORMAT = ClassName.get(Packages.ANNOTATION, "ExportFormat");

    /** {@code FindAllQuery} — the bound list query the export reproduces. */
    public static final ClassName FIND_ALL_QUERY = ClassName.get(Packages.PAGINATION, "FindAllQuery");

    /** {@code StreamingResponseBody} — the streamed HTTP response body. */
    public static final ClassName STREAMING_RESPONSE_BODY
        = ClassName.get(Packages.SPRING_WEB_STREAMING, "StreamingResponseBody");

    /** {@code GetMapping} — the read-endpoint request mapping. */
    public static final ClassName GET_MAPPING = ClassName.get(Packages.SPRING_WEB_BIND, "GetMapping");

    /** {@code ResponseEntity} — the download response wrapper. */
    public static final ClassName RESPONSE_ENTITY = ClassName.get(Packages.SPRING_HTTP, "ResponseEntity");

    private SpringExportClassNames() {

        // Not instantiable
    }

    /**
     * Package-name constants used by the outer class fields.
     *
     * @author Malcolm Rozé
     * @since  0.9.0
     */
    static final class Packages {

        /** The annotation package carrying {@code ExportFormat}. */
        static final String ANNOTATION = "dev.daymor.ultimanexus.jvm.annotation";

        /** The application-layer export output-port package. */
        static final String EXPORT = "dev.daymor.ultimanexus.jvm.application.port.output.export";

        /** The application-layer pagination contract package. */
        static final String PAGINATION = "dev.daymor.ultimanexus.jvm.application.contract.pagination";

        /** The Spring MVC export seam package. */
        static final String MVC_EXPORT = "dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.export";

        /** The Spring MVC streaming-response package. */
        static final String SPRING_WEB_STREAMING = "org.springframework.web.servlet.mvc.method.annotation";

        /** The Spring web request-binding annotation package. */
        static final String SPRING_WEB_BIND = "org.springframework.web.bind.annotation";

        /** The Spring HTTP package. */
        static final String SPRING_HTTP = "org.springframework.http";

        private Packages() {

            // Not instantiable
        }
    }
}
