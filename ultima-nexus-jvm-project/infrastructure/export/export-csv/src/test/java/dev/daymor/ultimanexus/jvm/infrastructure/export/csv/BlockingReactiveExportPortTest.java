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
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Flow;
import java.util.concurrent.SubmissionPublisher;

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.application.port.output.export.BlockingReactiveExportPort;
import dev.daymor.ultimanexus.jvm.application.port.output.export.ExportColumn;
import dev.daymor.ultimanexus.jvm.application.port.output.export.ExportRow;
import dev.daymor.ultimanexus.jvm.application.port.output.export.ReactiveExportPort;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Verifies that {@link BlockingReactiveExportPort} streams the same document
 * a blocking renderer writes, using the CSV port as a stand-in for any
 * stream-writing format.
 *
 * <p>
 * The adapter spans two threads and a pipe, so it is exercised here against
 * a real renderer rather than a mock: only an end-to-end render proves the
 * handover, the chunking, and the completion signal line up.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class BlockingReactiveExportPortTest {

    /** The name column the fixtures render. */
    private static final String NAME = "name";

    /** The header the name column carries. */
    private static final String NAME_HEADER = "Name";

    private static List<ExportColumn> columns() {

        return List.of(new ExportColumn(NAME, NAME_HEADER, null));
    }

    private static ExportRow row(final String value) {

        final Map<String, Object> values = Map.of(NAME, value);
        return values::get;
    }

    private static List<String> names(final int count) {

        final List<String> values = new ArrayList<>(count);

        for (int i = 0; i < count; i++) {

            values.add("company-" + i);
        }
        return values;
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

    private static String bridgedRender(final List<String> values) throws InterruptedException {

        try (ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor()) {

            final ReactiveExportPort port = new BlockingReactiveExportPort(new CsvExportPort(), executor);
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
    }

    @Test
    void shouldExposeTheDelegateFormatAndMediaType() {

        try (ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor()) {

            final ReactiveExportPort port = new BlockingReactiveExportPort(new CsvExportPort(), executor);

            assertThat(port.format()).isEqualTo(new CsvExportPort().format());
            assertThat(port.contentType()).isEqualTo(new CsvExportPort().contentType());
            assertThat(port.fileExtension()).isEqualTo(new CsvExportPort().fileExtension());
        }
    }

    @Test
    void shouldStreamTheSameDocumentTheBlockingRendererWrites() throws IOException, InterruptedException {

        final List<String> values = names(3);

        assertThat(bridgedRender(values)).isEqualTo(blockingRender(values));
    }

    @Test
    void shouldStreamDocumentLargerThanOneChunk() throws IOException, InterruptedException {

        final List<String> values = names(2_000);

        final String bridged = bridgedRender(values);

        assertThat(bridged).as("a document spanning many chunks is reassembled intact")
            .isEqualTo(blockingRender(values));
    }

    @Test
    void shouldStillRenderTheHeaderWhenNoRowIsEmitted() throws IOException, InterruptedException {

        assertThat(bridgedRender(List.of())).isEqualTo(blockingRender(List.of()));
    }

    /** Collects the emitted chunks so a test can assert the whole document. */
    private static final class CollectingSubscriber implements Flow.Subscriber<byte[]> {

        /** The chunks received, in order. */
        private final ByteArrayOutputStream joined = new ByteArrayOutputStream();

        /** Released once the stream terminates. */
        private final CountDownLatch done = new CountDownLatch(1);

        @Override
        public void onSubscribe(final Flow.Subscription subscription) {

            subscription.request(Long.MAX_VALUE);
        }

        @Override
        public void onNext(final byte[] chunk) {

            joined.writeBytes(chunk);
        }

        @Override
        public void onError(final Throwable throwable) {

            done.countDown();
        }

        @Override
        public void onComplete() {

            done.countDown();
        }

        void awaitCompletion() throws InterruptedException {

            done.await();
        }

        String text() {

            return joined.toString(StandardCharsets.UTF_8);
        }
    }
}
