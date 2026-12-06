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

package dev.daymor.ultimanexus.jvm.processor.java.spring.stack;

import com.squareup.javapoet.ClassName;

/**
 * Centralises the reactive file-storage, WebFlux, Reactor, and Spring Data
 * R2DBC {@link ClassName} constants the {@link ReactiveFileStorageCoordinator}
 * emits into the generated reactive file-metadata entity and reactive file
 * sub-resource controller.
 *
 * <p>
 * Following the framework's import rule for code generators, every
 * {@code (package, simple-name)} pair the reactive file generators emit lives
 * here as a named constant rather than an inline string, so the generated
 * source stays free of fully-qualified type names and its dependencies on the
 * reactive file-storage port, WebFlux, Reactor, and {@code R2dbcEntityTemplate}
 * are visible to tooling.
 * </p>
 *
 * {@snippet :
 *
 * FieldSpec port = FieldSpec.builder(ReactiveFileClassNames.REACTIVE_FILE_STORAGE_PORT, "fileStoragePort").build();
 * }
 *
 * @author Malcolm Rozé
 * @see    ReactiveFileStorageCoordinator
 * @since  0.9.0
 */
final class ReactiveFileClassNames {

    /** The application-layer file-storage contract package. */
    private static final String CONTRACT_FILE = "dev.daymor.ultimanexus.jvm.application.contract.file";

    /** The package of the R2DBC runtime. */
    private static final String R2DBC_RUNTIME = "dev.daymor.ultimanexus.jvm.infrastructure.r2dbc";

    /** The package of the tenancy contract. */
    private static final String CONTRACT_TENANCY = "dev.daymor.ultimanexus.jvm.application.contract.tenancy";

    /** The Spring web bind-annotation package. */
    private static final String WEB_BIND = "org.springframework.web.bind.annotation";

    /** The Spring HTTP package. */
    private static final String HTTP = "org.springframework.http";

    /** The JDK concurrency package. */
    private static final String JAVA_CONCURRENT = "java.util.concurrent";

    /** Framework application-exception package. */
    private static final String APPLICATION_EXCEPTION = "dev.daymor.ultimanexus.jvm.application.exception";

    /** Framework Spring web-adapter package. */
    private static final String WEB_ADAPTER = "dev.daymor.ultimanexus.jvm.infrastructure.spring.web.adapter";

    /** The Spring core codec / buffer package. */
    private static final String CORE_IO_BUFFER = "org.springframework.core.io.buffer";

    /** The Spring HTTP codec multipart package. */
    private static final String CODEC_MULTIPART = "org.springframework.http.codec.multipart";

    /** The Spring web-server error package. */
    private static final String WEB_SERVER = "org.springframework.web.server";

    /** The Spring Data R2DBC core package. */
    private static final String R2DBC_CORE = "org.springframework.data.r2dbc.core";

    /** The Spring Data relational query package. */
    private static final String RELATIONAL_QUERY = "org.springframework.data.relational.core.query";

    /** The Spring Data domain package holding {@code Sort}. */
    private static final String SPRING_DATA_DOMAIN = "org.springframework.data.domain";

    /** The Spring Data relational mapping package. */
    private static final String RELATIONAL_MAPPING = "org.springframework.data.relational.core.mapping";

    /** The Spring Data annotation package. */
    private static final String DATA_ANNOTATION = "org.springframework.data.annotation";

    /** The Reactor scheduler package. */
    private static final String REACTOR_SCHEDULER = "reactor.core.scheduler";

    /** The Spring stereotype package. */
    private static final String STEREOTYPE = "org.springframework.stereotype";

    /** The Spring R2DBC core package. */
    private static final String SPRING_R2DBC_CORE = "org.springframework.r2dbc.core";

    /** The Spring transaction package. */
    private static final String TRANSACTION = "org.springframework.transaction";

    /** The Spring reactive-transaction package. */
    private static final String TRANSACTION_REACTIVE = "org.springframework.transaction.reactive";

    /** {@code ReactiveFileStoragePort} — the non-blocking store / retrieve / delete seam. */
    static final ClassName REACTIVE_FILE_STORAGE_PORT = ClassName.get(CONTRACT_FILE, "ReactiveFileStoragePort");

    /** {@code ReactiveFileStorageRequest} — the vendor-neutral streamed upload carrier. */
    static final ClassName REACTIVE_FILE_STORAGE_REQUEST = ClassName.get(CONTRACT_FILE, "ReactiveFileStorageRequest");

    /** The neutral upload content-type and size gate. */
    static final ClassName FILE_UPLOAD_LIMITS = ClassName.get(CONTRACT_FILE, "FileUploadLimits");

    /** {@code ReactiveFileContent} — the vendor-neutral streamed download carrier. */
    static final ClassName REACTIVE_FILE_CONTENT = ClassName.get(CONTRACT_FILE, "ReactiveFileContent");

    /** {@code FileRef} — the vendor-neutral stored-object handle. */
    static final ClassName FILE_REF = ClassName.get(CONTRACT_FILE, "FileRef");

    /** The {@code StoredFile} listing contract. */
    static final ClassName STORED_FILE = ClassName.get(CONTRACT_FILE, "StoredFile");

    /** {@code FilePart} — the WebFlux multipart upload part. */
    static final ClassName FILE_PART = ClassName.get(CODEC_MULTIPART, "FilePart");

    /** {@code DataBuffer} — the reactive body buffer type. */
    static final ClassName DATA_BUFFER = ClassName.get(CORE_IO_BUFFER, "DataBuffer");

    /** {@code DataBufferUtils} — bridges a {@code DataBuffer} stream to / from bytes. */
    static final ClassName DATA_BUFFER_UTILS = ClassName.get(CORE_IO_BUFFER, "DataBufferUtils");

    /** {@code DefaultDataBufferFactory} — allocates response buffers for the download stream. */
    static final ClassName DEFAULT_DATA_BUFFER_FACTORY = ClassName.get(CORE_IO_BUFFER, "DefaultDataBufferFactory");

    /** {@code RequestPart} — binds a multipart part to a controller parameter. */
    static final ClassName REQUEST_PART = ClassName.get(WEB_BIND, "RequestPart");

    /** {@code GetMapping} — maps a GET endpoint. */
    static final ClassName GET_MAPPING = ClassName.get(WEB_BIND, "GetMapping");

    /** {@code PostMapping} — maps a POST endpoint. */
    static final ClassName POST_MAPPING = ClassName.get(WEB_BIND, "PostMapping");

    /** {@code DeleteMapping} — maps a DELETE endpoint. */
    static final ClassName DELETE_MAPPING = ClassName.get(WEB_BIND, "DeleteMapping");

    /** {@code PathVariable} — binds a path variable to a controller parameter. */
    static final ClassName PATH_VARIABLE = ClassName.get(WEB_BIND, "PathVariable");

    /** {@code RestController} — marks the generated reactive file controller. */
    static final ClassName REST_CONTROLLER = ClassName.get(WEB_BIND, "RestController");

    /** {@code RequestMapping} — sets the file controller base path. */
    static final ClassName REQUEST_MAPPING = ClassName.get(WEB_BIND, "RequestMapping");

    /** {@code ResponseEntity} — the HTTP response wrapper each endpoint returns. */
    static final ClassName RESPONSE_ENTITY = ClassName.get(HTTP, "ResponseEntity");

    /** {@code HttpStatus} — the status enum used for error responses. */
    static final ClassName HTTP_STATUS = ClassName.get(HTTP, "HttpStatus");

    /** {@code HttpHeaders} — the header constants (Content-Disposition, ...). */
    static final ClassName HTTP_HEADERS = ClassName.get(HTTP, "HttpHeaders");

    /** {@code MediaType} — the content-type wrapper for the download response. */
    static final ClassName MEDIA_TYPE = ClassName.get(HTTP, "MediaType");

    /** The JDK publisher interface the reactive port speaks. */
    static final ClassName FLOW_PUBLISHER = ClassName.get(JAVA_CONCURRENT, "Flow", "Publisher");

    /** The neutral byte-range carrier a ranged download resolves to. */
    static final ClassName BYTE_RANGE = ClassName.get(CONTRACT_FILE, "ByteRange");

    /** The failure raised when a requested range lies outside the object. */
    static final ClassName RANGE_UNSATISFIABLE = ClassName.get(APPLICATION_EXCEPTION, "RangeNotSatisfiableException");

    /** The range-request helper translating the inbound header and building Content-Range. */
    static final ClassName RANGE_REQUEST_SUPPORT = ClassName.get(WEB_ADAPTER, "RangeRequestSupport");

    /** The helper building the Content-Disposition header of a download. */
    static final ClassName CONTENT_DISPOSITION_SUPPORT = ClassName.get(WEB_ADAPTER, "ContentDispositionSupport");

    /** The Spring annotation binding a request header to a parameter. */
    static final ClassName REQUEST_HEADER = ClassName.get(WEB_BIND, "RequestHeader");

    /** {@code ResponseStatusException} — thrown to reject a request with a specific status. */
    static final ClassName RESPONSE_STATUS_EXCEPTION = ClassName.get(WEB_SERVER, "ResponseStatusException");

    /** {@code R2dbcEntityTemplate} — the reactive persistence entry point for the metadata row. */
    static final ClassName R2DBC_ENTITY_TEMPLATE = ClassName.get(R2DBC_CORE, "R2dbcEntityTemplate");

    /** {@code Query} — the Spring Data query builder. */
    static final ClassName QUERY = ClassName.get(RELATIONAL_QUERY, "Query");

    /** {@code Criteria} — the Spring Data criteria builder. */
    static final ClassName CRITERIA = ClassName.get(RELATIONAL_QUERY, "Criteria");

    /** Spring Data's {@code Sort}, giving the attachment listing a stable order. */
    static final ClassName SORT = ClassName.get(SPRING_DATA_DOMAIN, "Sort");

    /** {@code Table} — the R2DBC class-level mapping annotation. */
    static final ClassName TABLE = ClassName.get(RELATIONAL_MAPPING, "Table");

    /** {@code Column} — the R2DBC field-level mapping annotation. */
    static final ClassName COLUMN = ClassName.get(RELATIONAL_MAPPING, "Column");

    /** {@code Id} — the Spring Data primary-key annotation. */
    static final ClassName ID = ClassName.get(DATA_ANNOTATION, "Id");

    /** {@code Schedulers} — moves blocking inspection and derivation off the event loop. */
    static final ClassName SCHEDULERS = ClassName.get(REACTOR_SCHEDULER, "Schedulers");

    /** The file on its way into an attachment, handed to inspectors and derivations. */
    static final ClassName UPLOADED_FILE = ClassName.get(CONTRACT_FILE, "UploadedFile");

    /** One file a derivation computed. */
    static final ClassName DERIVED_FILE = ClassName.get(CONTRACT_FILE, "DerivedFile");

    /** The record of one non-blocking attachment operation's writes, for undoing them. */
    static final ClassName ATTACHMENT_WRITE_LOG = ClassName.get(CONTRACT_FILE, "AttachmentWriteLog");

    /** {@code DatabaseClient} — runs the statements moving an owner's current upload. */
    static final ClassName DATABASE_CLIENT = ClassName.get(SPRING_R2DBC_CORE, "DatabaseClient");

    /** {@code ReactiveTransactionManager} — the transaction the current upload moves in. */
    static final ClassName REACTIVE_TRANSACTION_MANAGER = ClassName.get(TRANSACTION, "ReactiveTransactionManager");

    /** {@code TransactionalOperator} — wraps the move of an owner's current upload in one transaction. */
    static final ClassName TRANSACTIONAL_OPERATOR = ClassName.get(TRANSACTION_REACTIVE, "TransactionalOperator");

    /** The entity tags of stored files, shared by every file read. */
    static final ClassName FILE_ENTITY_TAGS = ClassName.get(WEB_ADAPTER, "FileEntityTags");

    /** The reactive tenant seam: the tenant of the subscriber's context, else of the subscribing thread. */
    static final ClassName R2DBC_TENANCY = ClassName.get(R2DBC_RUNTIME, "R2dbcTenancy");

    /** The ledger of the objects deduplicated files share. */
    static final ClassName R2DBC_CONTENT_BLOBS = ClassName.get(R2DBC_RUNTIME, "R2dbcContentBlobs");

    /** The bytes of an upload, hashed while they stream to the store. */
    static final ClassName HASHED_CONTENT = ClassName.get(R2DBC_RUNTIME, "HashedContent");

    /** The holder of the tenant the unit of work acts for. */
    static final ClassName TENANT_CONTEXT = ClassName.get(CONTRACT_TENANCY, "TenantContext");

    /** The key prefix of a tenant's stored objects. */
    static final ClassName TENANT_OBJECT_KEY = ClassName.get(CONTRACT_FILE, "TenantObjectKey");

    /** The stereotype registering the generated attachment service as a bean. */
    static final ClassName COMPONENT = ClassName.get(STEREOTYPE, "Component");

    private ReactiveFileClassNames() {

        // Not instantiable
    }
}
