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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.export;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.Iterator;
import java.util.List;
import java.util.UUID;
import java.util.function.Function;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.web.servlet.mvc.method.annotation.StreamingResponseBody;

import dev.daymor.ultimanexus.jvm.annotation.ExportFormat;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.FetchPlan;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.FindAllQuery;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.OffsetPageRequest;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.Order;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.Page;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.PageRequest;
import dev.daymor.ultimanexus.jvm.application.port.output.export.ExportColumn;
import dev.daymor.ultimanexus.jvm.application.port.output.export.ExportPort;
import dev.daymor.ultimanexus.jvm.application.port.output.export.ExportRow;
import dev.daymor.ultimanexus.jvm.application.port.output.export.ExportValues;
import dev.daymor.ultimanexus.jvm.application.port.output.export.PagedExportRows;
import dev.daymor.ultimanexus.jvm.application.port.output.pagination.OutputPortFindAll;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link MvcControllerExport}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class MvcControllerExportTest {

    /** The property name of the unrestricted column. */
    private static final String NAME = "name";

    /** The header label of the unrestricted column. */
    private static final String NAME_HEADER = "Name";

    /** A company name written into a showcase row. */
    private static final String COMPANY = "Acme";

    /** The HTTP status a successful export returns. */
    private static final int OK_STATUS = 200;

    /** The page size the showcase query requests. */
    private static final int PAGE_SIZE = 50;

    @Test
    void shouldStreamWithFileContentTypeAndDownloadDisposition() throws IOException {

        final ResponseEntity<StreamingResponseBody> response = controller().export(ExportFormat.CSV, query());

        assertThat(response.getStatusCode().value()).isEqualTo(OK_STATUS);
        assertThat(response.getHeaders().getContentType()).isNotNull();
        assertThat(response.getHeaders().getContentType().toString()).contains("text/csv");
        assertThat(response.getHeaders().getFirst(HttpHeaders.CONTENT_DISPOSITION))
            .isEqualTo("attachment; filename=\"export.csv\"");
    }

    @Test
    void shouldStreamTheRowsThroughTheSelectedPort() throws IOException {

        final ResponseEntity<StreamingResponseBody> response = controller().export(ExportFormat.CSV, query());

        final ByteArrayOutputStream output = new ByteArrayOutputStream();
        response.getBody().writeTo(output);

        assertThat(new String(output.toByteArray(), StandardCharsets.UTF_8)).contains(NAME_HEADER).contains(COMPANY);
    }

    private static ExportController controller() {

        return new ExportController();
    }

    private static FindAllQuery<Company> query() {

        return new FindAllQuery<>(new OffsetPageRequest(1, PAGE_SIZE, false), Order.unsorted(), FetchPlan.empty());
    }

    /**
     * A minimal entity exported by the test controller.
     *
     * @param id   the identifier.
     * @param name the company name.
     */
    private record Company(UUID id, String name) implements Identifiable<UUID> {

        @Override
        public UUID getId() {

            return id;
        }

        @Override
        public int compareTo(final Identifiable<UUID> other) {

            return id.compareTo(other.getId());
        }
    }

    /** A single-page read side returning one showcase company. */
    private static final class SinglePageSource implements OutputPortFindAll<UUID, Company> {

        @Override
        public Page<Company> findAll(final FindAllQuery<Company> findAllQuery) {

            return new OnePage(List.of(new Company(UUID.randomUUID(), COMPANY)), findAllQuery.request());
        }
    }

    /**
     * A one-page result with no next page.
     *
     * @param content the page's rows.
     * @param request the request this page answers.
     */
    private record OnePage(List<Company> content, PageRequest request) implements Page<Company> {

        @Override
        public <R> Page<R> map(final Function<? super Company, ? extends R> mapper) {

            throw new UnsupportedOperationException("Not used by the export walk.");
        }

        @Override
        public boolean hasNext() {

            return false;
        }

        @Override
        public boolean hasPrevious() {

            return false;
        }

        @Override
        public PageRequest pageRequest() {

            return request;
        }

        @Override
        public PageRequest nextPageRequest() {

            return request;
        }

        @Override
        public PageRequest previousPageRequest() {

            return request;
        }

        @Override
        public boolean hasTotals() {

            return false;
        }

        @Override
        public long totalElements() {

            return content.size();
        }

        @Override
        public long totalPages() {

            return 1;
        }
    }

    /** A CSV port writing the header and each row's single cell. */
    private static final class CsvPort implements ExportPort {

        @Override
        public ExportFormat format() {

            return ExportFormat.CSV;
        }

        @Override
        public String contentType() {

            return "text/csv;charset=UTF-8";
        }

        @Override
        public String fileExtension() {

            return "csv";
        }

        @Override
        public void write(final List<ExportColumn> columns, final Iterator<ExportRow> rows, final OutputStream output)
            throws IOException {

            output.write((columns.getFirst().header() + '\n').getBytes(StandardCharsets.UTF_8));

            while (rows.hasNext()) {

                final ExportRow row = rows.next();
                final String cell = ExportValues.render(columns.getFirst(), row.value(columns.getFirst().property()));
                output.write((cell + '\n').getBytes(StandardCharsets.UTF_8));
            }
        }
    }

    /** The test controller wiring the single-page source through the CSV port. */
    private static final class ExportController implements MvcControllerExport<UUID, Company> {

        @Override
        public ExportPort exportPort(final ExportFormat format) {

            return new CsvPort();
        }

        @Override
        public List<ExportColumn> exportColumns() {

            return List.of(ExportColumn.visible(NAME, NAME_HEADER));
        }

        @Override
        public PagedExportRows<UUID, Company> exportRows(final FindAllQuery<Company> query) {

            final Function<Company, ExportRow> mapper = company -> property -> {

                if (NAME.equals(property)) {

                    return company.name();
                }
                return null;
            };
            return new PagedExportRows<>(new SinglePageSource(), query, mapper);
        }
    }
}
