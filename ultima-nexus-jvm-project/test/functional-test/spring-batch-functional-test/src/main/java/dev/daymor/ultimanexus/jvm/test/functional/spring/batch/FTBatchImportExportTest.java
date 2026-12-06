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

package dev.daymor.ultimanexus.jvm.test.functional.spring.batch;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.Duration;

import org.awaitility.Awaitility;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;

import dev.daymor.ultimanexus.jvm.test.functional.spring.FTTestBase;

/**
 * Verifies the {@code @BatchImport(CSV)} / {@code @BatchExport(CSV)} file batch
 * jobs of an entity: a multipart CSV upload launches the import job off the
 * request thread, the import run completes, the imported rows become readable,
 * and the export run completes too.
 *
 * <p>
 * The generator emits two triggers under the parent path — {@code POST
 * {basePath}/batch/{importJob}} to upload a multipart CSV (returning
 * {@code 202 Accepted} with a job-status {@code Location}) and {@code POST
 * {basePath}/batch/{exportJob}} to launch the export. This suite uploads a CSV,
 * polls the import job's status resource until the batch run reports
 * {@code COMPLETED}, confirms the rows are readable through the CRUD list
 * endpoint, then triggers the export and awaits its run completing too. A run
 * that failed still launches successfully, so the run's own exit status is what
 * is asserted. The rows cross the vendor-neutral file-storage seam.
 * </p>
 *
 * {@snippet :
 * import org.springframework.boot.test.context.SpringBootTest;
 *
 * @SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
 * @AutoConfigureRestTestClient
 * @Import(PostgresContainerTestConfig.class)
 * class WaybillFT implements FTBatchImportExportTest {
 *
 *     @Override
 *     public String getImportJobPath() {
 *
 *         return "waybillimport";
 *     }
 *
 *     @Override
 *     public String getBatchCsvBody() {
 *
 *         return "reference,carrier\nWB-1,DHL\nWB-2,UPS";
 *     }
 *
 *     // ... other template methods inherited from FTTestBase
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    FTTestBase
 * @since  0.9.0
 */
public interface FTBatchImportExportTest extends FTTestBase {

    /** The batch sub-path segment appended to the base path. */
    String BATCH = BatchJobRuns.BATCH;

    /** The multipart part name the import endpoint reads the CSV from. */
    String FILE_PART = "file";

    /** The uploaded CSV's filename. */
    String CSV_FILENAME = "batch-import.csv";

    /** The async-job status location prefix a trigger response points to. */
    String ASYNC_JOBS_PATH = "/async/jobs/";

    /** The maximum time to await an async batch job reaching a terminal state. */
    Duration BATCH_JOB_TIMEOUT = BatchJobRuns.BATCH_JOB_TIMEOUT;

    /**
     * Returns the import job's path segment appended after
     * {@code {basePath}/batch/} (e.g. {@code "waybillimport"}).
     *
     * @return the import job path segment
     */
    String getImportJobPath();

    /**
     * Returns the export job's path segment appended after
     * {@code {basePath}/batch/} (e.g. {@code "waybillexport"}).
     *
     * @return the export job path segment
     */
    String getExportJobPath();

    /**
     * Returns the CSV payload uploaded by the import — a header row derived from
     * the entity's scalar fields plus at least one data row.
     *
     * @return the CSV body
     */
    String getBatchCsvBody();

    /**
     * Returns a substring the imported rows carry, so the list-back assertion can
     * confirm the CSV landed (e.g. a reference value present in
     * {@link #getBatchCsvBody()}).
     *
     * @return a substring present in an imported row's list representation
     */
    String getImportedRowMarker();

    /**
     * Asserts a CSV import run completes, the imported rows become readable, and
     * the export run completes too.
     */
    @Test
    @DisplayName("A CSV batch import completes, the rows list back, and the export completes")
    default void shouldImportCsvThroughBatchJobThenExport() {

        final String importJob = triggerImport();
        BatchJobRuns.awaitCompleted(requestClient(), importJob);

        Awaitility.await().atMost(BATCH_JOB_TIMEOUT).until(() -> listBody().contains(getImportedRowMarker()));

        final String exportJob = BatchJobRuns.trigger(requestClient(), getBasePath(), getExportJobPath());
        BatchJobRuns.awaitCompleted(requestClient(), exportJob);

        Assertions.assertTrue(importJob.contains(ASYNC_JOBS_PATH) && exportJob.contains(ASYNC_JOBS_PATH),
            () -> "batch triggers did not return async job locations: import=" + importJob + " export=" + exportJob);
    }

    /**
     * Uploads {@link #getBatchCsvBody()} as a multipart CSV to the import trigger
     * and returns the async job-status location.
     *
     * @return the import job-status location
     */
    private String triggerImport() {

        final HttpHeaders partHeaders = new HttpHeaders();
        partHeaders.setContentType(MediaType.TEXT_PLAIN);
        partHeaders.setContentDisposition(ContentDisposition.formData().name(FILE_PART).filename(CSV_FILENAME).build());
        final HttpEntity<ByteArrayResource> filePart
            = new HttpEntity<>(new ByteArrayResource(getBatchCsvBody().getBytes(StandardCharsets.UTF_8)), partHeaders);
        final MultiValueMap<String, HttpEntity<?>> parts = new LinkedMultiValueMap<>();
        parts.add(FILE_PART, filePart);

        final URI location = requestClient().post()
            .uri(getBasePath() + BATCH + getImportJobPath())
            .contentType(MediaType.MULTIPART_FORM_DATA)
            .body(parts)
            .exchange()
            .expectStatus()
            .isAccepted()
            .returnResult(Void.class)
            .getResponseHeaders()
            .getLocation();

        if (location == null) {

            throw new AssertionError("batch import must return an async job Location");
        }
        return location.toString();
    }

    /**
     * Lists the entity collection and returns the response body as text.
     *
     * @return the list response body, or {@code ""} when empty
     */
    private String listBody() {

        final byte[] body = requestClient().get()
            .uri(getBasePath())
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .returnResult()
            .getResponseBody();

        if (body == null) {

            return "";
        }
        return new String(body, StandardCharsets.UTF_8);
    }
}
