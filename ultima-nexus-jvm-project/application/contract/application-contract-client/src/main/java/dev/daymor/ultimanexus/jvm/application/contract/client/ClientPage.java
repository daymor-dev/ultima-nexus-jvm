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

package dev.daymor.ultimanexus.jvm.application.contract.client;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

import org.jspecify.annotations.Nullable;

/**
 * A vendor-neutral page of results a generated typed client returns from a
 * paginated list call.
 *
 * <p>
 * The immutable carrier holds the page {@code content} and the page
 * {@code metadata} (size, total elements, total pages, current page number),
 * decoded by the active transport from the server's paged response envelope.
 * The client exposes this neutral shape rather than a HAL {@code PagedModel} or
 * a Spring {@code Page}, so a generated client stays free of any pagination
 * library type.
 * </p>
 *
 * {@snippet :
 *
 * ClientPage<CompanyResponse> page = client.findAll(filter, 0, 20, "name,asc");
 *
 * for (CompanyResponse company: page.content()) {
 *
 *     process(company);
 * }
 * long total = page.metadata().totalElements();
 * }
 *
 * @param  <T>      the element type.
 * @param  content  the page content, in server order; never {@code null},
 *                  possibly empty.
 * @param  metadata the page metadata, or {@code null} when the response carried
 *                  none.
 * @author          Malcolm Rozé
 * @see             ClientTransport
 * @since           0.9.0
 */
public record ClientPage<T>(List<T> content, @Nullable PageMetadata metadata) {

    /**
     * Canonical constructor enforcing a non-null, defensive, order-preserving
     * copy of the content.
     *
     * @param content  the page content.
     * @param metadata the page metadata, or {@code null}.
     */
    public ClientPage {

        Objects.requireNonNull(content, "content");
        content = Collections.unmodifiableList(new ArrayList<>(content));
    }

    /**
     * The pagination metadata of a {@link ClientPage}.
     *
     * @param  size          the page size (rows per page).
     * @param  totalElements the total number of matching rows across all
     *                       pages, or {@code -1} when the server did not
     *                       compute it.
     * @param  totalPages    the total number of pages, or {@code -1} when
     *                       unknown.
     * @param  number        the zero-based index of this page.
     * @author               Malcolm Rozé
     * @since                0.9.0
     */
    public record PageMetadata(long size, long totalElements, long totalPages, long number) {}
}
