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

package dev.daymor.ultimanexus.jvm.infrastructure.export.csv;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Flow;
import java.util.concurrent.SubmissionPublisher;

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.annotation.ExportFormat;
import dev.daymor.ultimanexus.jvm.application.port.output.export.ExportColumn;
import dev.daymor.ultimanexus.jvm.application.port.output.export.ExportRow;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link ReactiveCsvExportPort}, verifying that the reactive
 * peer renders byte-identical output to the blocking port and honours the
 * subscriber's demand.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ReactiveCsvExportPortTest {

    /** The name column both fixtures render. */
    private static final String NAME = "name";

    /** The header the name column carries. */
    private static final String NAME_HEADER = "Name";

    /** The header chunk plus one chunk per row of the two-row fixture. */
    private static final int HEADER_PLUS_TWO_ROWS = 3;

    /** The record separator RFC 4180 mandates. */
    private static final String EOL = "\r\n";

    /** The first company name the fixtures render. */
    private static final String ACME = "Acme";

    /** The second company name the fixtures render. */
    private static final String GLOBEX = "Globex";

    private static List<ExportColumn> columns() {

        return List.of(new ExportColumn(NAME, NAME_HEADER, null));
    }

    private static ExportRow row(final String value) {

        final Map<String, Object> values = Map.of(NAME, value);
        return values::get;
    }

    private static String render(final ReactiveCsvExportPort port, final List<String> values) {

        final CollectingSubscriber collector = new CollectingSubscriber();

        try (SubmissionPublisher<ExportRow> rows = new SubmissionPublisher<>()) {

            port.write(columns(), rows).subscribe(collector);

            for (final String value: values) {

                rows.submit(row(value));
            }
        }
        collector.awaitCompletion();
        return collector.text();
    }

    private static String blockingRender(final List<String> values) throws IOException {

        final List<ExportRow> rows = new ArrayList<>();

        for (final String value: values) {

            rows.add(row(value));
        }
        final ByteArrayOutputStream out = new ByteArrayOutputStream();
        new CsvExportPort().write(columns(), rows.iterator(), out);
        return out.toString(StandardCharsets.UTF_8);
    }

    @Test
    void shouldDeclareTheCsvFormatAndItsMediaType() {

        final ReactiveCsvExportPort port = new ReactiveCsvExportPort();

        assertThat(port.format()).isEqualTo(ExportFormat.CSV);
        assertThat(port.contentType()).isEqualTo("text/csv;charset=UTF-8");
        assertThat(port.fileExtension()).isEqualTo("csv");
    }

    @Test
    void shouldRenderTheHeaderAndEveryRow() {

        final String document = render(new ReactiveCsvExportPort(',', false), List.of(ACME, GLOBEX));

        assertThat(document).isEqualTo(NAME_HEADER + EOL + ACME + EOL + GLOBEX + EOL);
    }

    @Test
    void shouldRenderByteIdenticalOutputToTheBlockingPort() throws IOException {

        final List<String> values = List.of(ACME, "with,comma", "with\"quote");

        assertThat(render(new ReactiveCsvExportPort(), values)).isEqualTo(blockingRender(values));
    }

    @Test
    void shouldStillRenderTheHeaderWhenNoRowIsEmitted() {

        final String document = render(new ReactiveCsvExportPort(',', false), List.of());

        assertThat(document).as("an empty result set is a header-only document").isEqualTo(NAME_HEADER + EOL);
    }

    @Test
    void shouldPrefixTheByteOrderMarkWhenRequested() {

        final String document = render(new ReactiveCsvExportPort(',', true), List.of(ACME));

        assertThat(document).startsWith(String.valueOf(CsvLines.BYTE_ORDER_MARK));
    }

    @Test
    void shouldEmitTheHeaderAsItsOwnChunkThenOnePerRow() {

        final CollectingSubscriber collector = new CollectingSubscriber();

        try (SubmissionPublisher<ExportRow> rows = new SubmissionPublisher<>()) {

            new ReactiveCsvExportPort(',', false).write(columns(), rows).subscribe(collector);
            rows.submit(row(ACME));
            rows.submit(row(GLOBEX));
        }
        collector.awaitCompletion();

        assertThat(collector.chunks()).as("the header is concatenated ahead of the rows, so each row is one chunk")
            .hasSize(HEADER_PLUS_TWO_ROWS);
    }

    /** Collects the emitted chunks so a test can assert the whole document. */
    private static final class CollectingSubscriber implements Flow.Subscriber<byte[]> {

        /** The chunks received, in order. */
        private final List<byte[]> received = new ArrayList<>();

        /** Released once the stream terminates. */
        private final CountDownLatch done = new CountDownLatch(1);

        @Override
        public void onSubscribe(final Flow.Subscription subscription) {

            subscription.request(Long.MAX_VALUE);
        }

        @Override
        public void onNext(final byte[] chunk) {

            received.add(chunk.clone());
        }

        @Override
        public void onError(final Throwable throwable) {

            done.countDown();
        }

        @Override
        public void onComplete() {

            done.countDown();
        }

        void awaitCompletion() {

            try {

                done.await();
            } catch (final InterruptedException interrupted) {

                Thread.currentThread().interrupt();
            }
        }

        List<byte[]> chunks() {

            return List.copyOf(received);
        }

        String text() {

            final ByteArrayOutputStream joined = new ByteArrayOutputStream();

            for (final byte[] chunk: received) {

                joined.writeBytes(chunk);
            }
            return joined.toString(StandardCharsets.UTF_8);
        }
    }
}
