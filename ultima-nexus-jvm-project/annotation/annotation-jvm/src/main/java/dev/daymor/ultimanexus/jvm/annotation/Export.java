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

package dev.daymor.ultimanexus.jvm.annotation;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Exposes on-demand download endpoints for an entity's rows.
 *
 * <p>
 * {@code @Export} generates one endpoint per requested format that
 * applies the same filter, projection, and sort as the list endpoint
 * and streams the matching rows back with the format's content type and
 * a download disposition. Rows are written as they are read, so the
 * response never materialises whole in memory and an export of any size
 * stays bounded.
 * </p>
 *
 * <p>
 * This is the request-time sibling of a batch export job: use
 * {@code @Export} for "download what I am looking at now", and a batch
 * job for a scheduled or restartable bulk extract.
 * </p>
 *
 * <p>
 * An export is a read of the same data the list endpoint returns, so it
 * is subject to the same access rules: a field the caller may not read
 * is masked or omitted in the file exactly as it is in the API
 * response.
 * </p>
 *
 * {@snippet :
 * @GenerateStack
 * @PersistJpa
 * @Queryable(filterable = true)
 * @Export(formats = {
 *     ExportFormat.CSV, ExportFormat.EXCEL
 * })
 * public record Invoice(@Nullable UUID id, String reference, BigDecimal total) {}
 *
 * // GET /invoices/export.csv?total.gte=100
 * }
 *
 * @author Malcolm Rozé
 * @see    ExportFormat
 * @see    Queryable
 * @since  0.9.0
 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.CLASS)
public @interface Export {

    /**
     * The formats an endpoint is generated for.
     *
     * @return the export formats.
     */
    ExportFormat[] formats() default ExportFormat.CSV;

    /**
     * The fields written to the file, in order. Empty exports every
     * field the caller is allowed to read.
     *
     * @return the exported field names.
     */
    String[] fields() default {};

    /**
     * The downloaded file's base name, without extension. Empty derives
     * it from the entity name.
     *
     * @return the download file name.
     */
    String fileName() default "";

    /**
     * The greatest number of rows a single export may write, guarding
     * an unbounded export from becoming a denial of service.
     * Non-positive leaves the export unbounded.
     *
     * @return the maximum exported row count.
     */
    long maxRows() default -1;
}
