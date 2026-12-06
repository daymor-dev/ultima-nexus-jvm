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

package dev.daymor.ultimanexus.jvm.processor.java.spring.file;

import com.squareup.javapoet.ClassName;

import dev.daymor.ultimanexus.jvm.processor.common.internal.Internal;

/**
 * Centralised {@link ClassName} constants for the framework's
 * vendor-neutral file-storage types and the Spring multipart / streaming
 * types emitted into a generated file sub-resource controller.
 *
 * <p>
 * Mirrors the {@code SpringHttpClassNames} convention: the file controller
 * generator references these constants rather than inlining
 * {@code ClassName.get(package, name)} string pairs.
 * </p>
 *
 * {@snippet :
 * FieldSpec.builder(SpringFileClassNames.FILE_STORAGE_PORT, "fileStoragePort").build();
 * }
 *
 * @author Malcolm Rozé
 * @see    "dev.daymor.ultimanexus.jvm.application.contract.file.FileStoragePort"
 * @since  0.9.0
 */
@Internal
@SuppressWarnings("PMD.DataClass")
public final class SpringFileClassNames {

    /** {@code FileStoragePort} — the store / retrieve / delete seam injected into the controller. */
    public static final ClassName FILE_STORAGE_PORT = ClassName.get(Packages.CONTRACT_FILE, "FileStoragePort");

    /** {@code FileStorageRequest} — the vendor-neutral streamed upload carrier. */
    public static final ClassName FILE_STORAGE_REQUEST = ClassName.get(Packages.CONTRACT_FILE, "FileStorageRequest");

    /** The neutral upload content-type and size gate. */
    public static final ClassName FILE_UPLOAD_LIMITS = ClassName.get(Packages.CONTRACT_FILE, "FileUploadLimits");

    /** The ledger counting the files that share each stored object. */
    public static final ClassName CONTENT_BLOBS = ClassName.get(Packages.CONTRACT_FILE, "ContentBlobs");

    /** The relational ledger of a deduplicating attachment. */
    public static final ClassName JDBC_CONTENT_BLOBS
        = ClassName.get("dev.daymor.ultimanexus.jvm.infrastructure.file.dedupe", "JdbcContentBlobs");

    /** The holder of the tenant the unit of work acts for. */
    public static final ClassName TENANT_CONTEXT
        = ClassName.get("dev.daymor.ultimanexus.jvm.application.contract.tenancy", "TenantContext");

    /** The named-parameter JDBC operations the ledger runs its statements through. */
    public static final ClassName JDBC_OPERATIONS
        = ClassName.get("org.springframework.jdbc.core.namedparam", "NamedParameterJdbcOperations");

    /** Where an upload's bytes ended up once stored by content, and their checksum. */
    public static final ClassName STORED_CONTENT = ClassName.get(Packages.CONTRACT_FILE, "StoredContent");

    /** {@code FileRef} — the vendor-neutral stored-object handle. */
    public static final ClassName FILE_REF = ClassName.get(Packages.CONTRACT_FILE, "FileRef");

    /** The {@code StoredFile} listing contract. */
    public static final ClassName STORED_FILE = ClassName.get(Packages.CONTRACT_FILE, "StoredFile");

    /** {@code FileContent} — the vendor-neutral streamed download carrier. */
    public static final ClassName FILE_CONTENT = ClassName.get(Packages.CONTRACT_FILE, "FileContent");

    /** {@code FileStorageException} — the vendor-neutral file-storage failure. */
    public static final ClassName FILE_STORAGE_EXCEPTION
        = ClassName.get(Packages.CONTRACT_FILE, "FileStorageException");

    /** {@code MultipartFile} — the Spring multipart upload part. */
    public static final ClassName MULTIPART_FILE = ClassName.get(Packages.SPRING_MULTIPART, "MultipartFile");

    /** {@code RequestPart} — binds a multipart part to a controller parameter. */
    public static final ClassName REQUEST_PART = ClassName.get(Packages.SPRING_WEB_BIND, "RequestPart");

    /** {@code GetMapping} — maps a GET endpoint. */
    public static final ClassName GET_MAPPING = ClassName.get(Packages.SPRING_WEB_BIND, "GetMapping");

    /** {@code PostMapping} — maps a POST endpoint. */
    public static final ClassName POST_MAPPING = ClassName.get(Packages.SPRING_WEB_BIND, "PostMapping");

    /** {@code DeleteMapping} — maps a DELETE endpoint. */
    public static final ClassName DELETE_MAPPING = ClassName.get(Packages.SPRING_WEB_BIND, "DeleteMapping");

    /** {@code PathVariable} — binds a path variable to a controller parameter. */
    public static final ClassName PATH_VARIABLE = ClassName.get(Packages.SPRING_WEB_BIND, "PathVariable");

    /** {@code AttachmentFileTables} — says where an attachment's storage keys are recorded. */
    public static final ClassName ATTACHMENT_FILE_TABLES
        = ClassName.get(Packages.CONTRACT_FILE, "AttachmentFileTables");

    /** {@code FileKeyTable} — one table holding storage keys. */
    public static final ClassName FILE_KEY_TABLE = ClassName.get(Packages.CONTRACT_FILE, "FileKeyTable");

    /** {@code RestController} — marks the generated file controller. */
    public static final ClassName REST_CONTROLLER = ClassName.get(Packages.SPRING_WEB_BIND, "RestController");

    /** {@code RequestMapping} — sets the file controller base path. */
    public static final ClassName REQUEST_MAPPING = ClassName.get(Packages.SPRING_WEB_BIND, "RequestMapping");

    /** {@code ResponseEntity} — the HTTP response wrapper each endpoint returns. */
    public static final ClassName RESPONSE_ENTITY = ClassName.get(Packages.SPRING_HTTP, "ResponseEntity");

    /** {@code HttpStatus} — the status enum used for error responses. */
    public static final ClassName HTTP_STATUS = ClassName.get(Packages.SPRING_HTTP, "HttpStatus");

    /** {@code HttpHeaders} — the header constants (Content-Disposition, ...). */
    public static final ClassName HTTP_HEADERS = ClassName.get(Packages.SPRING_HTTP, "HttpHeaders");

    /** {@code MediaType} — the content-type wrapper for the download response. */
    public static final ClassName MEDIA_TYPE = ClassName.get(Packages.SPRING_HTTP, "MediaType");

    /** {@code InputStreamResource} — streams a download body without heap buffering. */
    public static final ClassName INPUT_STREAM_RESOURCE = ClassName.get(Packages.SPRING_CORE_IO, "InputStreamResource");

    /** The nested builder a header-only response is composed through. */
    public static final ClassName RESPONSE_ENTITY_BODY_BUILDER = RESPONSE_ENTITY.nestedClass("BodyBuilder");

    /** The neutral byte-range carrier a ranged download resolves to. */
    public static final ClassName BYTE_RANGE = ClassName.get(Packages.CONTRACT_FILE, "ByteRange");

    /** The failure raised when a requested range lies outside the object. */
    public static final ClassName RANGE_UNSATISFIABLE
        = ClassName.get(Packages.APPLICATION_EXCEPTION, "RangeNotSatisfiableException");

    /** The range-request helper translating the inbound header and building Content-Range. */
    public static final ClassName RANGE_REQUEST_SUPPORT
        = ClassName.get(Packages.SPRING_WEB_ADAPTER, "RangeRequestSupport");

    /** The helper building the Content-Disposition header of a download. */
    public static final ClassName CONTENT_DISPOSITION_SUPPORT
        = ClassName.get(Packages.SPRING_WEB_ADAPTER, "ContentDispositionSupport");

    /** The Spring annotation binding a request header to a parameter. */
    public static final ClassName REQUEST_HEADER = ClassName.get(Packages.SPRING_WEB_BIND, "RequestHeader");

    /** {@code Repository} — the Spring Data base the generated file repository extends. */
    public static final ClassName REPOSITORY = ClassName.get(Packages.SPRING_DATA_REPOSITORY, "Repository");

    /** The file on its way into an attachment, handed to inspectors and derivations. */
    public static final ClassName UPLOADED_FILE = ClassName.get(Packages.CONTRACT_FILE, "UploadedFile");

    /** One file a derivation computed. */
    public static final ClassName DERIVED_FILE = ClassName.get(Packages.CONTRACT_FILE, "DerivedFile");

    /** {@code AttachmentStored} — the neutral announcement of a file stored for a record. */
    public static final ClassName ATTACHMENT_STORED = ClassName.get(Packages.CONTRACT_FILE, "AttachmentStored");

    /** {@code AttachmentRemoved} — the neutral announcement of a file removed from a record. */
    public static final ClassName ATTACHMENT_REMOVED = ClassName.get(Packages.CONTRACT_FILE, "AttachmentRemoved");

    /** {@code ApplicationEventPublisher} — publishes the announcement as a Spring application event. */
    public static final ClassName APPLICATION_EVENT_PUBLISHER
        = ClassName.get(Packages.SPRING_CONTEXT, "ApplicationEventPublisher");

    /** The record of one blocking attachment operation's writes, for undoing them. */
    public static final ClassName FILE_WRITES = ClassName.get(Packages.CONTRACT_FILE, "FileWrites");

    /** {@code FileDerivation} — what a generated image-renditions class implements. */
    public static final ClassName FILE_DERIVATION = ClassName.get(Packages.CONTRACT_FILE, "FileDerivation");

    /** {@code ImageRenditionPort} — the image renderer a generated image-renditions class delegates to. */
    public static final ClassName IMAGE_RENDITION_PORT = ClassName.get(Packages.CONTRACT_FILE, "ImageRenditionPort");

    /** {@code ImageRenditionSpec} — the rendition set a generated image-renditions class holds. */
    public static final ClassName IMAGE_RENDITION_SPEC = ClassName.get(Packages.CONTRACT_FILE, "ImageRenditionSpec");

    /** The entity tags of stored files, shared by every file read. */
    public static final ClassName FILE_ENTITY_TAGS = ClassName.get(Packages.SPRING_WEB_ADAPTER, "FileEntityTags");

    /** {@code @Value} — binds a generated bean's setting from the deployment's configuration. */
    public static final ClassName SPRING_VALUE = ClassName.get(Packages.SPRING_BEANS_ANNOTATION, "Value");

    /** The stereotype registering the generated attachment service as a bean. */
    public static final ClassName COMPONENT = ClassName.get(Packages.SPRING_STEREOTYPE, "Component");

    /** {@code ResponseStatusException} — thrown to reject an upload with a specific status. */
    public static final ClassName RESPONSE_STATUS_EXCEPTION
        = ClassName.get(Packages.SPRING_WEB_SERVER, "ResponseStatusException");

    /** {@code @Query} — a repository method's own SQL, here against the current-upload table. */
    public static final ClassName JPA_QUERY = ClassName.get(Packages.SPRING_DATA_JPA_REPOSITORY, Packages.QUERY);

    /** {@code @Modifying} — marks a repository query that writes. */
    public static final ClassName JPA_MODIFYING
        = ClassName.get(Packages.SPRING_DATA_JPA_REPOSITORY, Packages.MODIFYING);

    /** {@code @Query} of Spring Data JDBC — a repository method's own SQL, always native. */
    public static final ClassName JDBC_QUERY = ClassName.get(Packages.JDBC_QUERY_PACKAGE, Packages.QUERY);

    /** {@code @Modifying} of Spring Data JDBC — marks a repository query that writes. */
    public static final ClassName JDBC_MODIFYING = ClassName.get(Packages.JDBC_QUERY_PACKAGE, Packages.MODIFYING);

    /** {@code @Param} — binds a repository method parameter to a named query parameter. */
    public static final ClassName DATA_PARAM = ClassName.get(Packages.SPRING_DATA_REPOSITORY + ".query", "Param");

    /** {@code @Transactional} — the one transaction moving an owner's current upload. */
    public static final ClassName TRANSACTIONAL
        = ClassName.get("org.springframework.transaction.annotation", "Transactional");

    /** {@code UnsupportedFileTypeException} — how a derivation refuses a file it cannot read. */
    public static final ClassName UNSUPPORTED_FILE_TYPE
        = ClassName.get(Packages.APPLICATION_EXCEPTION, "UnsupportedFileTypeException");

    /** {@code JobHandler} — what a blocking background derivation is registered with the job queue as. */
    public static final ClassName JOB_HANDLER = ClassName.get(Packages.CONTRACT_JOB, "JobHandler");

    /** {@code ReactiveJobHandler} — the reactive peer of {@link #JOB_HANDLER}. */
    public static final ClassName REACTIVE_JOB_HANDLER = ClassName.get(Packages.CONTRACT_JOB, "ReactiveJobHandler");

    /** {@code JobDefinition} — how the jobs of a background derivation's kind are run. */
    public static final ClassName JOB_DEFINITION = ClassName.get(Packages.CONTRACT_JOB, "JobDefinition");

    /** {@code JobKeyPolicy} — whether a newer job for a key supersedes the waiting ones. */
    public static final ClassName JOB_KEY_POLICY = ClassName.get(Packages.CONTRACT_JOB, "JobKeyPolicy");

    /** {@code JobRequest} — what an upload enqueues to have its derived files computed later. */
    public static final ClassName JOB_REQUEST = ClassName.get(Packages.CONTRACT_JOB, "JobRequest");

    /** {@code Job} — one claimed background derivation. */
    public static final ClassName JOB = ClassName.get(Packages.CONTRACT_JOB, "Job");

    /** {@code JobStatus} — what a client reads about a background derivation. */
    public static final ClassName JOB_STATUS = ClassName.get(Packages.CONTRACT_JOB, "JobStatus");

    /** {@code JobQueuePort} — the blocking queue an upload schedules its derivations on. */
    public static final ClassName JOB_QUEUE_PORT = ClassName.get(Packages.CONTRACT_JOB, "JobQueuePort");

    /** {@code ReactiveJobQueuePort} — the reactive peer of {@link #JOB_QUEUE_PORT}. */
    public static final ClassName REACTIVE_JOB_QUEUE_PORT
        = ClassName.get(Packages.CONTRACT_JOB, "ReactiveJobQueuePort");

    /** {@code NonRetryableJobException} — a derivation refusal no retry can change. */
    public static final ClassName NON_RETRYABLE_JOB = ClassName.get(Packages.CONTRACT_JOB, "NonRetryableJobException");

    /** {@code JobDefinitionTuning} — adjusts a generated handler's job definition from configuration. */
    public static final ClassName JOB_DEFINITION_TUNING = ClassName.get(Packages.CONTRACT_JOB, "JobDefinitionTuning");

    /** {@code ObjectProvider} — how a generated handler asks for the optional tuning bean. */
    public static final ClassName OBJECT_PROVIDER
        = ClassName.get("org.springframework.beans.factory", "ObjectProvider");

    /** {@code DerivedFiles} — releases and checks the result of a derivation as a whole. */
    public static final ClassName DERIVED_FILES = ClassName.get(Packages.CONTRACT_FILE, "DerivedFiles");

    /** {@code DerivedFileBatch} — the files of several derivations of one upload, released together. */
    public static final ClassName DERIVED_FILE_BATCH = ClassName.get(Packages.CONTRACT_FILE, "DerivedFileBatch");

    /** {@code DerivedFilesStored} — the announcement of the files a background derivation stored. */
    public static final ClassName DERIVED_FILES_STORED = ClassName.get(Packages.CONTRACT_FILE, "DerivedFilesStored");

    /** {@code DerivationLifecycle} — the announcement of a derivation job's start, retry and giving up. */
    public static final ClassName DERIVATION_LIFECYCLE = ClassName.get(Packages.CONTRACT_FILE, "DerivationLifecycle");

    /** {@code StagedUpload} — a stored source staged on disk chunk by chunk. */
    public static final ClassName STAGED_UPLOAD = ClassName.get(Packages.CONTRACT_FILE, "StagedUpload");

    /** {@code JobFailures} — describes a failure the way the job's last error records it. */
    public static final ClassName JOB_FAILURES = ClassName.get(Packages.CONTRACT_JOB, "JobFailures");

    /** {@code NotFoundException} — the answer a row the caller cannot reach gives, the same as a missing one. */
    public static final ClassName NOT_FOUND_EXCEPTION
        = ClassName.get(Packages.APPLICATION_EXCEPTION, "NotFoundException");

    /** {@code TransitionScopes} — narrows a blocking store's reads to the rows only the owner reaches. */
    public static final ClassName TRANSITION_SCOPES = ClassName.get(Packages.CONTRACT_SECURITY, "TransitionScopes");

    private SpringFileClassNames() {

        // Not instantiable
    }

    /**
     * Package-name constants used by the outer class fields. Nested to
     * mirror the {@code SpringHttpClassNames.Packages} convention.
     *
     * @author Malcolm Rozé
     * @since  0.9.0
     */
    static final class Packages {

        /** Application-layer file-storage contract package. */
        static final String CONTRACT_FILE = "dev.daymor.ultimanexus.jvm.application.contract.file";

        /** The durable background-job contract. */
        static final String CONTRACT_JOB = "dev.daymor.ultimanexus.jvm.application.contract.job";

        /** Spring web bind-annotation package. */
        static final String SPRING_WEB_BIND = "org.springframework.web.bind.annotation";

        /** Spring multipart package. */
        static final String SPRING_MULTIPART = "org.springframework.web.multipart";

        /** Spring HTTP package. */
        static final String SPRING_HTTP = "org.springframework.http";

        /** Spring core IO package. */
        static final String SPRING_CORE_IO = "org.springframework.core.io";

        /** Spring Data repository package. */
        static final String SPRING_DATA_REPOSITORY = "org.springframework.data.repository";

        /** Spring Data JPA repository package. */
        static final String SPRING_DATA_JPA_REPOSITORY = "org.springframework.data.jpa.repository";

        /** The simple name of a Spring Data repository's {@code @Query}. */
        static final String QUERY = "Query";

        /** The simple name of a Spring Data repository's {@code @Modifying}. */
        static final String MODIFYING = "Modifying";

        /** Spring Data JDBC repository query package. */
        static final String JDBC_QUERY_PACKAGE = "org.springframework.data.jdbc.repository.query";

        /** Spring web server-error package. */
        static final String SPRING_WEB_SERVER = "org.springframework.web.server";

        /** Framework application-exception package. */
        static final String APPLICATION_EXCEPTION = "dev.daymor.ultimanexus.jvm.application.exception";

        /** Application-layer security contract package. */
        static final String CONTRACT_SECURITY = "dev.daymor.ultimanexus.jvm.application.contract.security";

        /** Spring stereotype package. */
        static final String SPRING_STEREOTYPE = "org.springframework.stereotype";

        /** Spring context package (holds {@code ApplicationEventPublisher}). */
        static final String SPRING_CONTEXT = "org.springframework.context";

        /** Spring beans factory annotation package (holds {@code Value}). */
        static final String SPRING_BEANS_ANNOTATION = "org.springframework.beans.factory.annotation";

        /** Framework Spring web-adapter package. */
        static final String SPRING_WEB_ADAPTER = "dev.daymor.ultimanexus.jvm.infrastructure.spring.web.adapter";

        private Packages() {

            // Not instantiable
        }
    }
}
