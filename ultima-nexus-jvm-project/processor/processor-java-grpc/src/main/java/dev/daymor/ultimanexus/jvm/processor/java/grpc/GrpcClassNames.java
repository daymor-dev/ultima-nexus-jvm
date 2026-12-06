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

package dev.daymor.ultimanexus.jvm.processor.java.grpc;

import com.squareup.javapoet.ClassName;

/**
 * The types a generated gRPC service implementation references.
 *
 * <p>
 * Centralised here rather than written inline at each emission site so
 * that a package move is one edit, and so the generator never carries a
 * bare package string.
 * </p>
 *
 * <p>
 * Every name here belongs to gRPC itself or to the framework's own
 * neutral contracts — no application framework appears, which is what
 * lets this module's emitters serve any of them. The one thing a host
 * framework does contribute, the component-registration annotation, is
 * applied through
 * {@link dev.daymor.ultimanexus.jvm.processor.common.spi.TransportBindingExtension}
 * instead of being named here.
 * </p>
 *
 * <p>
 * The protobuf-generated message and stub types are deliberately absent:
 * their package is derived per entity from the {@code .proto}'s
 * {@code java_package}, so {@link GrpcNames} composes them instead.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    GrpcServiceClassGenerator
 * @since  0.9.0
 */
final class GrpcClassNames {

    /** The gRPC stub package the response observer comes from. */
    private static final String GRPC_STUB_PACKAGE = "io.grpc.stub";

    /** The framework's gRPC service-support package. */
    private static final String GRPC_SUPPORT_PACKAGE = "dev.daymor.ultimanexus.jvm.infrastructure.grpc";

    /** The pagination-contract package a list procedure builds its request from. */
    private static final String PAGINATION_CONTRACT_PACKAGE
        = "dev.daymor.ultimanexus.jvm.application.contract.pagination";

    /** The filter-contract package a list procedure builds its request from. */
    private static final String FILTER_CONTRACT_PACKAGE = "dev.daymor.ultimanexus.jvm.application.contract.filter";

    /** The bulk-contract package the batch procedure builds its request from. */
    private static final String BULK_CONTRACT_PACKAGE = "dev.daymor.ultimanexus.jvm.application.contract.bulk";

    /** The neutral security-contract package the procedure access rules come from. */
    private static final String SECURITY_CONTRACT_PACKAGE = "dev.daymor.ultimanexus.jvm.application.contract.security";

    /** The framework's application-exception package. */
    private static final String EXCEPTION_PACKAGE = "dev.daymor.ultimanexus.jvm.application.exception";

    /** The package holding the configured bulk safety limits. */
    private static final String BULK_PROPERTIES_PACKAGE = "dev.daymor.ultimanexus.jvm.infrastructure.spring.web.bulk";

    /** The sink a procedure writes its response messages to. */
    static final ClassName STREAM_OBSERVER = ClassName.get(GRPC_STUB_PACKAGE, "StreamObserver");

    /** The observer a streaming procedure drives with real flow control. */
    static final ClassName SERVER_CALL_STREAM_OBSERVER = ClassName.get(GRPC_STUB_PACKAGE, "ServerCallStreamObserver");

    /** Translates a framework exception into a gRPC status. */
    static final ClassName GRPC_ERROR_MAPPER = ClassName.get(GRPC_SUPPORT_PACKAGE, "GrpcErrorMapper");

    /** Resolves the identifier text of a request into the entity's key type. */
    static final ClassName GRPC_ID_CODEC = ClassName.get(GRPC_SUPPORT_PACKAGE, "GrpcIdCodec");

    /** Decodes one property of a business key from its request field. */
    static final ClassName GRPC_BUSINESS_KEY_CODEC = ClassName.get(GRPC_SUPPORT_PACKAGE, "GrpcBusinessKeyCodec");

    /** Pumps a publisher into an observer under the caller's demand. */
    static final ClassName GRPC_PUBLISHER_PUMP = ClassName.get(GRPC_SUPPORT_PACKAGE, "GrpcPublisherPump");

    /** Collects a client-streamed request into a batch the use case accepts. */
    static final ClassName GRPC_BATCH_COLLECTOR = ClassName.get(GRPC_SUPPORT_PACKAGE, "GrpcBatchCollector");

    /** The page request a list procedure builds. */
    static final ClassName PAGE_REQUEST = ClassName.get(PAGINATION_CONTRACT_PACKAGE, "PageRequest");

    /** The ordering a list procedure applies. */
    static final ClassName ORDER = ClassName.get(PAGINATION_CONTRACT_PACKAGE, "Order");

    /** The paged query a list procedure hands the use case. */
    static final ClassName FIND_ALL_QUERY = ClassName.get(PAGINATION_CONTRACT_PACKAGE, "FindAllQuery");

    /** The filter a list procedure passes unfiltered. */
    static final ClassName FILTER_REQUEST = ClassName.get(FILTER_CONTRACT_PACKAGE, "FilterRequest");

    /** The batch the collector hands the bulk use case. */
    static final ClassName BULK_REQUEST = ClassName.get(BULK_CONTRACT_PACKAGE, "BulkRequest");

    /** The batch outcome the bulk use case answers with. */
    static final ClassName BULK_RESULT = ClassName.get(BULK_CONTRACT_PACKAGE, "BulkResult");

    /** The configured safety limits every bulk write is applied under. */
    static final ClassName BULK_PROPERTIES = ClassName.get(BULK_PROPERTIES_PACKAGE, "BulkProperties");

    /** The contract a secured entity's service declares its per-procedure rules through. */
    static final ClassName PROCEDURE_SECURITY
        = ClassName.get(SECURITY_CONTRACT_PACKAGE, "ProcedureSecurityContribution");

    /** One procedure's access rule. */
    static final ClassName PROCEDURE_ACCESS_RULE = ClassName.get(SECURITY_CONTRACT_PACKAGE, "ProcedureAccessRule");

    /**
     * The failure a rejected mapping of a request record onto the domain is
     * reported as — the same one the REST input adapter raises.
     */
    static final ClassName DOMAIN_INVARIANT_EXCEPTION = ClassName.get(EXCEPTION_PACKAGE, "DomainInvariantException");

    private GrpcClassNames() {

        // Not instantiable
    }
}
