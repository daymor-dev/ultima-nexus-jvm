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

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

import com.squareup.javapoet.TypeName;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.client.ClientOperationDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.client.ClientParameter;
import dev.daymor.ultimanexus.jvm.processor.common.client.ClientPathBase;
import dev.daymor.ultimanexus.jvm.processor.common.kmp.KotlinTypeNames;
import dev.daymor.ultimanexus.jvm.processor.common.projection.ProjectionConfig;
import dev.daymor.ultimanexus.jvm.processor.common.querying.QueryConfig;

/**
 * Renders an entity's typed client as Kotlin Multiplatform source.
 *
 * <p>
 * This is the multiplatform peer of {@link TypedClientGenerator}: both read
 * the same {@link ClientOperationDescriptor} list from the same planner, so
 * the two clients expose the same operations and stay in step by
 * construction. The difference is the target — one emits Java for the JVM,
 * this one emits Kotlin for a shared source set that Android, iOS and
 * desktop all compile.
 * </p>
 *
 * <p>
 * The generated client takes a {@code KmpClientTransport} and declares one
 * {@code suspend} function per operation, because every multiplatform HTTP
 * engine is asynchronous. Types are translated by
 * {@link KotlinTypeNames}, which renders the JVM-only ones as
 * {@code String} — the form they already travel in over the wire.
 * </p>
 *
 * {@snippet :
 *
 * String source
 *     = new KmpClientGenerator(metadata, "company", "", queryConfig, projectionConfig, capabilities).generate();
 *
 * // public class CompanyClient(private val transport: KmpClientTransport) {
 * // public suspend fun findById(id: String): CompanyResponse? { ... }
 * // }
 * }
 *
 * @author Malcolm Rozé
 * @see    TypedClientGenerator
 * @since  0.9.0
 */
public final class KmpClientGenerator {

    /** The suffix appended to the entity name for the generated client. */
    public static final String CLIENT_SUFFIX = "Client";

    /** The sub-package the generated client is emitted into. */
    public static final String CLIENT_SUBPACKAGE = ".client.kmp";

    /** The package the multiplatform client runtime lives in. */
    private static final String RUNTIME_PACKAGE = "dev.daymor.ultimanexus.kmp.client";

    /** The start of an import line from the client runtime. */
    private static final String IMPORT_PREFIX = "import " + RUNTIME_PACKAGE + ".";

    /** The transport property the generated client sends through. */
    private static final String TRANSPORT = "transport";

    /** The request-body parameter name. */
    private static final String BODY = "body";

    /** The path template denoting the collection root. */
    private static final String ROOT_PATH = "/";

    /** The indent one nesting level adds. */
    private static final String INDENT = "    ";

    /** How a list operation is read: as the bare list, or as the page twin that also carries the total. */
    private enum Reading {

        /** The list of rows alone. */
        LIST,

        /** The page with the total the server counted. */
        PAGE
    }

    /** The suffix naming the twin of a list operation that returns its page. */
    private static final String PAGE_SUFFIX = "Page";

    /** The wire name of the page-number query parameter every paged list carries. */
    private static final String PAGE_PARAMETER = "page";

    /** The query entry that asks the server to count the matching rows. */
    private static final String TOTAL_ENTRY = "listOf(\"total\" to \"true\")";

    /**
     * The fixed preamble every generated client opens with.
     *
     * <p>
     * Kept as one template rather than assembled from fragments: the shape
     * of the emitted file is then readable here exactly as it lands on disk.
     * </p>
     */
    private static final String HEADER_TEMPLATE
        = """
          package {package}

          {aggregateTypeImports}import {runtime}.KmpByteStream
          {bulkImports}{streamTypeImports}{childrenImports}import {runtime}.KmpClientRequest
          import {runtime}.KmpClientTransport
          import {runtime}.KmpFileUpload
          import {runtime}.KmpHttpMethod
          {pageImport}import {runtime}.KmpResolvedRequest
          import {runtime}.KmpStoredFile
          import {runtime}.encodedBody
          {ifMatchImport}{idempotencyImport}{aggregateFunctionImports}import {runtime}.sendForList
          import {runtime}.sendForObject
          {sendPageImport}{streamFlowImports}
          /**
           * Generated multiplatform client for `{entity}`.
           *
           * Do not edit; regenerated on every build.
           */
          public class {client}(
              private val {transport}: KmpClientTransport,
          ) {

              public companion object {

                  /**
                   * The logical service this client sends through.
                   *
                   * Register a base URL under this name when
                   * constructing the transport; naming it here is
                   * what stops the two sides drifting apart.
                   */
                  public const val SERVICE: String = "{service}"
              }
          """;

    /** A comma and a newline. */
    private static final String COMMA_LINE = ",\n";

    /** A quoted value followed by a comma and a newline. */
    private static final String QUOTE_COMMA = "\",\n";

    /** A closing parenthesis followed by a comma and a newline. */
    private static final String CLOSE_COMMA = "),\n";

    /** The Kotlin return keyword, with its trailing space. */
    private static final String RETURN = "return ";

    /** The closing of a generic send call. */
    private static final String SEND_ARGUMENT = ">(request)";

    /** The entity the client is generated for. */
    private final EntityMetadata metadata;

    /** Names the Kotlin element type of this client's list operations. */
    private final KmpElementTypes elementTypes;

    /** The logical service name the transport resolves a base URL from. */
    private final String service;

    /** The base path the operations hang off. */
    private final String basePath;

    /** The query configuration driving filter and sort parameters. */
    private final QueryConfig queryConfig;

    /** The projection configuration driving projection operations. */
    private final ProjectionConfig projectionConfig;

    /** The optional capabilities contributing further operations. */
    private final ClientCapabilities capabilities;

    /** Whether every list operation also gets a twin returning its page with the server's total. */
    private final boolean pageMethods;

    /**
     * Creates a generator for one entity's multiplatform client.
     *
     * @param metadata         the entity the client is generated for.
     * @param service          the logical service name.
     * @param basePath         the base path the operations hang off.
     * @param queryConfig      the query configuration.
     * @param projectionConfig the projection configuration.
     * @param capabilities     the capabilities contributing operations.
     */
    public KmpClientGenerator(
        final EntityMetadata metadata, final String service, final String basePath, final QueryConfig queryConfig,
        final ProjectionConfig projectionConfig, final ClientCapabilities capabilities) {

        this(metadata, service, basePath, queryConfig, projectionConfig, capabilities, false);
    }

    private KmpClientGenerator(
        final EntityMetadata metadata, final String service, final String basePath, final QueryConfig queryConfig,
        final ProjectionConfig projectionConfig, final ClientCapabilities capabilities, final boolean pageMethods) {

        this.pageMethods = pageMethods;
        this.metadata = Objects.requireNonNull(metadata, "metadata");
        this.elementTypes = new KmpElementTypes(this.metadata);
        this.service = Objects.requireNonNull(service, "service");
        this.basePath = Objects.requireNonNull(basePath, "basePath");
        this.queryConfig = Objects.requireNonNull(queryConfig, "queryConfig");
        this.projectionConfig = Objects.requireNonNull(projectionConfig, "projectionConfig");
        this.capabilities = Objects.requireNonNull(capabilities, "capabilities");
    }

    /**
     * Returns a generator that also emits, beside every list operation, a {@code <name>Page} twin returning the page
     * with the total the server counted.
     *
     * <p>
     * The twin sends {@code total=true}, the opt-in that makes the server run the count query, so a client that never
     * calls it never pays for one. The list operation itself is unchanged.
     * </p>
     *
     * {@snippet :
     *
     * KmpClientGenerator generator
     *     = new KmpClientGenerator(metadata, "company", "", queryConfig, projectionConfig, capabilities);
     *
     * String source = generator.withPageMethods().generate();
     * }
     *
     * @return a generator that emits the page twins.
     */
    public KmpClientGenerator withPageMethods() {

        return new KmpClientGenerator(metadata, service, basePath, queryConfig, projectionConfig, capabilities, true);
    }

    /**
     * The package the generated client is emitted into.
     *
     * @return the multiplatform client package.
     */
    public String packageName() {

        return metadata.packageName() + CLIENT_SUBPACKAGE;
    }

    /**
     * The generated client's file name.
     *
     * @return the Kotlin file name, including its extension.
     */
    public String fileName() {

        return metadata.entitySimpleName() + CLIENT_SUFFIX + ".kt";
    }

    /**
     * Renders the multiplatform client source.
     *
     * @return the rendered Kotlin source text.
     */
    public String generate() {

        final List<ClientOperationDescriptor> operations
            = ClientOperationPlanner.plan(metadata, queryConfig, projectionConfig, capabilities);

        final StringBuilder source = new StringBuilder(header(operations));

        for (final ClientRenditionVariants variants: ClientRenditionVariants.of(capabilities.storeFiles())) {

            source.append('\n').append(variants.kotlinEnum());
        }

        for (final ClientOperationDescriptor operation: operations) {

            source.append('\n');

            if (KmpFileOperations.isReference(operation)) {

                source.append(
                    KmpFileOperations.fileUrlFunction(INDENT, operation, requestConstruction(operation, Reading.LIST)));
            } else {

                source.append(function(operation, Reading.LIST));

                if (pageMethods
                    && operation.elementType() != null
                    && operation.queryParameters()
                        .stream()
                        .anyMatch(parameter -> PAGE_PARAMETER.equals(parameter.wireName()))) {

                    source.append('\n').append(function(operation, Reading.PAGE));
                }
            }
        }

        source.append(KmpAggregateOperation.function(metadata, queryConfig, INDENT, resourceBase()));

        if (capabilities.bulkSave()) {

            source.append(KmpBulkSave.function(metadata, resourceBase(), INDENT));
        }
        source.append(KmpChangeFeed.function(metadata, resourceBase(), INDENT));

        for (final KmpChildrenEditors editor: KmpChildrenEditors.of(metadata)) {

            source.append(editor.functions(INDENT, resourceBase()));
        }

        return source.append("}\n").toString();
    }

    private String header(final List<ClientOperationDescriptor> operations) {

        // Placeholders are substituted rather than formatted: a format string would have to spell
        // its line breaks as %n, which resolves to the platform separator and would make the
        // generated source differ between the machines that build it.
        String pageImport = "";
        String sendPageImport = "";

        if (pageMethods) {

            pageImport = "import {runtime}.KmpPage\n";
            sendPageImport = "import {runtime}.sendForPage\n";
        }
        return HEADER_TEMPLATE.replace("{bulkImports}", KmpBulkSave.imports(capabilities.bulkSave()))
            .replace("{streamTypeImports}", KmpChangeFeed.typeImports(metadata))
            .replace("{streamFlowImports}", KmpChangeFeed.flowImports(metadata))
            .replace("{childrenImports}", KmpChildrenEditors.imports(metadata, RUNTIME_PACKAGE))
            .replace("{package}", packageName())
            .replace("{ifMatchImport}",
                GeneratedFragments.onlyIf(KmpConditionalWrites.enabled(metadata), IMPORT_PREFIX + "ifMatchHeaders\n"))
            .replace("{idempotencyImport}",
                GeneratedFragments.onlyIf(
                    capabilities.bulkSave() || operations.stream().anyMatch(KmpIdempotentWrites::applies),
                    IMPORT_PREFIX + "idempotencyKeyHeaders\n"))
            .replace("{aggregateTypeImports}", KmpAggregateOperation.typeImports(metadata, queryConfig))
            .replace("{aggregateFunctionImports}", KmpAggregateOperation.functionImports(metadata, queryConfig))
            .replace("{pageImport}", pageImport)
            .replace("{sendPageImport}", sendPageImport)
            .replace("{runtime}", RUNTIME_PACKAGE)
            .replace("{service}", service)
            .replace("{entity}", metadata.entitySimpleName())
            .replace("{client}", metadata.entitySimpleName() + CLIENT_SUFFIX)
            .replace("{transport}", TRANSPORT);
    }

    private String function(final ClientOperationDescriptor operation, final Reading reading) {

        final StringBuilder function = new StringBuilder(256);

        function.append(INDENT).append("public suspend fun ");

        if (KmpFileOperations.isDownload(operation)) {

            function.append("<T> ");
        }
        function.append(operation.methodName());

        if (reading == Reading.PAGE) {

            function.append(PAGE_SUFFIX);
        }
        function.append('(');
        final List<String> parameters = parameters(operation);

        if (!parameters.isEmpty()) {

            function.append('\n');

            for (final String parameter: parameters) {

                function.append(INDENT).append(INDENT).append(parameter).append(COMMA_LINE);
            }
            function.append(INDENT);
        }

        return function.append("): ")
            .append(returnType(operation, reading))
            .append(" {\n")
            .append(requestBlock(operation, reading))
            .append(INDENT)
            .append("}\n")
            .toString();
    }

    private List<String> parameters(final ClientOperationDescriptor operation) {

        final List<String> parameters = new ArrayList<>();

        for (final ClientParameter parameter: operation.pathParameters()) {

            parameters.add(parameter.name() + ": " + KotlinTypeNames.render(parameter.type()));
        }
        final Set<String> declared = new LinkedHashSet<>();

        for (final ClientParameter parameter: KmpQueryParameters.distinctQueryParameters(operation)) {

            if (parameter.isAccessor()) {

                if (declared.add(parameter.accessorParameter())) {

                    parameters.add(KmpQueryParameters.declaration(parameter.accessorParameter(), parameter.type()));
                }
            } else if (declared.add(parameter.name())) {

                parameters.add(KmpQueryParameters.declaration(parameter.name(), parameter.type()));
            }
        }

        if (KmpFileOperations.isUpload(operation)) {

            parameters.add(KmpFileOperations.uploadParameter());
        } else {

            final TypeName requestBodyType = operation.requestBodyType();

            if (requestBodyType != null) {

                parameters.add(BODY + ": " + KotlinTypeNames.render(requestBodyType));
            }
        }

        KmpConditionalWrites.addParameter(parameters, metadata, operation);
        KmpIdempotentWrites.addParameter(parameters, operation);

        if (KmpFileOperations.isDownload(operation)) {

            parameters.add(KmpFileOperations.consumerParameter());
        }

        return parameters;
    }

    private String returnType(final ClientOperationDescriptor operation, final Reading reading) {

        if (KmpFileOperations.isDownload(operation)) {

            return "T";
        }

        if (reading == Reading.PAGE) {

            return "KmpPage<" + elementTypes.nameOf(Objects.requireNonNull(operation.elementType())) + '>';
        }

        return decodedReturnType(operation);
    }

    private String decodedReturnType(final ClientOperationDescriptor operation) {

        final TypeName elementType = operation.elementType();

        if (elementType != null) {

            return KotlinTypeNames.LIST_NAME + '<' + elementTypes.nameOf(elementType) + '>';
        }
        final TypeName responseType = operation.responseType();

        if (responseType == null) {

            return KotlinTypeNames.UNIT;
        }

        return KotlinTypeNames.renderNullable(responseType);
    }

    private String requestBlock(final ClientOperationDescriptor operation, final Reading reading) {

        if (reading == Reading.PAGE) {

            return requestConstruction(operation, reading)
                + INDENT
                + INDENT
                + RETURN
                + TRANSPORT
                + ".sendForPage<"
                + elementTypes.nameOf(Objects.requireNonNull(operation.elementType()))
                + SEND_ARGUMENT
                + '\n';
        }
        return requestConstruction(operation, reading) + INDENT + INDENT + sendCall(operation) + '\n';
    }

    // Split from the send call so a function over the same request -- the resolve-only reference
    // beside each download -- builds it identically rather than by a copy that can drift.
    private String requestConstruction(final ClientOperationDescriptor operation, final Reading reading) {

        final StringBuilder body = new StringBuilder(256);

        body.append(INDENT)
            .append(INDENT)
            .append("val request = KmpClientRequest(\n")
            .append(INDENT)
            .append(INDENT)
            .append(INDENT)
            .append("method = KmpHttpMethod.")
            .append(operation.method())
            .append(COMMA_LINE)
            .append(INDENT)
            .append(INDENT)
            .append(INDENT)
            .append("service = SERVICE,\n")
            .append(INDENT)
            .append(INDENT)
            .append(INDENT)
            .append("pathTemplate = \"")
            .append(pathOf(operation))
            .append(QUOTE_COMMA);

        KmpRequestMaps.append(body, "pathVariables", KmpQueryParameters.pathEntries(operation));
        final List<String> queryEntries = new ArrayList<>(KmpQueryParameters.entries(operation));

        if (reading == Reading.PAGE) {

            queryEntries.add(TOTAL_ENTRY);
        }
        KmpRequestMaps.appendOptional(body, "queryParameters", queryEntries);

        final String headers = KmpIdempotentWrites.headersArgument(metadata, operation);

        if (!headers.isEmpty()) {

            body.append(INDENT).append(INDENT).append(INDENT).append(headers).append(COMMA_LINE);
        }

        if (KmpFileOperations.isUpload(operation)) {

            body.append(INDENT)
                .append(INDENT)
                .append(INDENT)
                .append("file = ")
                .append(KmpFileOperations.UPLOAD)
                .append(COMMA_LINE);
        } else if (operation.requestBodyType() != null) {

            body.append(INDENT)
                .append(INDENT)
                .append(INDENT)
                .append("body = encodedBody(")
                .append(BODY)
                .append(CLOSE_COMMA);
        }
        return body.append(INDENT).append(INDENT).append(")\n").toString();
    }

    private String sendCall(final ClientOperationDescriptor operation) {

        if (KmpFileOperations.isDownload(operation)) {

            return RETURN + TRANSPORT + ".sendForStream(request, " + KmpFileOperations.CONSUMER + ')';
        }

        return decodedSendCall(operation);
    }

    private String decodedSendCall(final ClientOperationDescriptor operation) {

        final TypeName elementType = operation.elementType();

        if (elementType != null) {

            return RETURN + TRANSPORT + ".sendForList<" + elementTypes.nameOf(elementType) + SEND_ARGUMENT;
        }
        final TypeName responseType = operation.responseType();

        if (responseType == null) {

            return TRANSPORT + ".send(request)";
        }

        return RETURN + TRANSPORT + ".sendForObject<" + KotlinTypeNames.render(responseType) + SEND_ARGUMENT;
    }

    private String pathOf(final ClientOperationDescriptor operation) {

        final String pathTemplate = operation.pathTemplate();

        if (operation.pathBase() == ClientPathBase.SERVICE) {

            return pathTemplate;
        }
        final String base = resourceBase();

        if (ROOT_PATH.equals(pathTemplate)) {

            return base;
        }

        return base + pathTemplate;
    }

    private String resourceBase() {

        if (basePath.isEmpty()) {

            return metadata.restPath();
        }

        return basePath;
    }
}
