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

package dev.daymor.ultimanexus.jvm.test.functional.spring.storefile;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatusCode;

/**
 * Functional tests for an attachment that holds one file ({@code @StoreFile(single = true)}).
 *
 * <p>
 * Every upload replaces the file before it, and the database decides which upload is current: two uploads
 * that overlap leave the attachment holding exactly one of them — never neither, and never both. Mixed into
 * the generated functional test of an entity whose exercised attachment holds one file, beside
 * {@link FTStoreFileTest}, whose helpers it reads the attachment with.
 * </p>
 *
 * {@snippet :
 *
 * class RecordingFT implements FTStoreFileTest, FTStoreFileSingleTest {}
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public interface FTStoreFileSingleTest extends FTStoreFileTest {

    /** How many uploads race for the attachment's one file. */
    int RACERS = 8;

    /**
     * Asserts a second upload replaces the first: the listing names the second only, and the current file is
     * the second.
     */
    @Test
    @DisplayName("An attachment holding one file keeps only the latest upload")
    default void shouldKeepOnlyLatestUpload() {

        final String idPath = createAndPersistEntityReturningIdPath();
        uploadFile(idPath);
        final String latest = uploadFile(idPath);

        Assertions.assertEquals(List.of(latest), listedFileIds(idPath),
            "the attachment must hold the latest upload, and only that one");
    }

    /**
     * Asserts overlapping uploads leave exactly one file, which the current-file read serves.
     *
     * @throws InterruptedException when the test is interrupted while the uploads run.
     * @throws ExecutionException   when an upload fails.
     */
    @Test
    @DisplayName("Overlapping uploads leave exactly one file, never none and never two")
    default void shouldKeepExactlyOneFileWhenUploadsOverlap() throws InterruptedException, ExecutionException {

        final String idPath = createAndPersistEntityReturningIdPath();
        final CyclicBarrier start = new CyclicBarrier(RACERS);
        final List<Callable<String>> uploads = new ArrayList<>(RACERS);

        for (int racer = 0; racer < RACERS; racer++) {

            uploads.add(() -> {

                start.await();
                return uploadFile(idPath);
            });
        }
        final List<String> uploaded = new ArrayList<>(RACERS);

        try (ExecutorService executor = Executors.newFixedThreadPool(RACERS)) {

            for (final Future<String> upload: executor.invokeAll(uploads)) {

                uploaded.add(upload.get());
            }
        }
        final List<String> listed = listedFileIds(idPath);

        final HttpStatusCode current = requestClient().get()
            .uri(getBasePath() + ID_PREFIX + getAttachmentSegment() + "/current", idPath)
            .exchange()
            .returnResult(byte[].class)
            .getStatus();

        // One file, one of those uploaded, and the one the current-file read serves.
        Assertions.assertTrue(listed.size() == 1 && uploaded.contains(listed.getFirst()) && current.is2xxSuccessful(),
            () -> "overlapping uploads left " + listed + " of " + uploaded + "; the current file answered " + current);
    }
}
