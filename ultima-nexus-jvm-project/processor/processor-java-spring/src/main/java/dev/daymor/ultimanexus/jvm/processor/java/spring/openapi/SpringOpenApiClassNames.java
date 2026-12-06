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

package dev.daymor.ultimanexus.jvm.processor.java.spring.openapi;

import com.squareup.javapoet.ClassName;

import dev.daymor.ultimanexus.jvm.processor.common.internal.Internal;

/**
 * String-based {@link ClassName} constants for the Swagger Core
 * 2.x annotations ({@code io.swagger.v3.oas.annotations.*}) the
 * framework's code generator emits on every generated
 * {@code @RestController} and its handler methods.
 *
 * <p>
 * Kept in a sibling helper so the generator-side dependency
 * surface on Swagger Core stays narrow and self-documenting.
 * Swagger Core is the annotation library that {@code springdoc-openapi}
 * reads at runtime to build the OpenAPI 3.1 spec served on
 * {@code /v3/api-docs}.
 * </p>
 *
 * {@snippet :
 *
 * AnnotationSpec.builder(SpringOpenApiClassNames.TAG).addMember("name", "$S", "Company").build();
 * }
 *
 * @author Malcolm Rozé
 * @see    ControllerOpenApiWeave
 * @since  0.9.0
 */
@Internal
@SuppressWarnings("PMD.DataClass")
public final class SpringOpenApiClassNames {

    /** {@code @Tag} — groups operations on a controller class under a single tag in the OpenAPI spec. */
    public static final ClassName TAG = ClassName.get(Packages.TAGS_ANNOTATION, "Tag");

    /** {@code @ApiResponses} — container for a method's response-code matrix. */
    public static final ClassName API_RESPONSES = ClassName.get(Packages.RESPONSES_ANNOTATION, "ApiResponses");

    /** {@code @ApiResponse} — single response-code entry. */
    public static final ClassName API_RESPONSE = ClassName.get(Packages.RESPONSES_ANNOTATION, "ApiResponse");

    /** {@code @Content} — declares response body media type + schema. */
    public static final ClassName CONTENT = ClassName.get(Packages.MEDIA_ANNOTATION, "Content");

    /** {@code @Schema} — declares the JSON schema for a request body, response body, or parameter. */
    public static final ClassName SCHEMA = ClassName.get(Packages.MEDIA_ANNOTATION, "Schema");

    /** {@code @ArraySchema} — declares an array schema for a request/response body. */
    public static final ClassName ARRAY_SCHEMA = ClassName.get(Packages.MEDIA_ANNOTATION, "ArraySchema");

    /** {@code @Operation} — per-method OpenAPI metadata block (summary, description, tags, deprecated). */
    public static final ClassName OPERATION = ClassName.get(Packages.ROOT_ANNOTATION, "Operation");

    /** {@code @Parameter} — per-parameter OpenAPI metadata (used for {@code Idempotency-Key}). */
    public static final ClassName PARAMETER = ClassName.get(Packages.ROOT_ANNOTATION, "Parameter");

    /** {@code ParameterIn} — enum constant for header / query / path / cookie. */
    public static final ClassName PARAMETER_IN = ClassName.get(Packages.PARAMETERS_ENUMS, "ParameterIn");

    /** {@code @Header} — per-response-header OpenAPI metadata. */
    public static final ClassName HEADER = ClassName.get(Packages.HEADERS_ANNOTATION, "Header");

    /** {@code @OpenAPIDefinition} — application-level OpenAPI document metadata. */
    public static final ClassName OPEN_API_DEFINITION = ClassName.get(Packages.ROOT_ANNOTATION, "OpenAPIDefinition");

    /** {@code @Info} — {@code info} block on {@code @OpenAPIDefinition}. */
    public static final ClassName INFO = ClassName.get(Packages.INFO_ANNOTATION, "Info");

    /** {@code @Contact} — contact block on {@code @Info}. */
    public static final ClassName CONTACT = ClassName.get(Packages.INFO_ANNOTATION, "Contact");

    /** {@code @License} — license block on {@code @Info}. */
    public static final ClassName LICENSE = ClassName.get(Packages.INFO_ANNOTATION, "License");

    /** {@code @Server} — server entry on {@code @OpenAPIDefinition}. */
    public static final ClassName SERVER = ClassName.get(Packages.SERVERS_ANNOTATION, "Server");

    /** {@code @SecurityScheme} — application-level OpenAPI security scheme declaration. */
    public static final ClassName SECURITY_SCHEME = ClassName.get(Packages.SECURITY_ANNOTATION, "SecurityScheme");

    /** {@code @SecuritySchemes} — repeating container for multiple {@code @SecurityScheme} entries. */
    public static final ClassName SECURITY_SCHEMES = ClassName.get(Packages.SECURITY_ANNOTATION, "SecuritySchemes");

    /** {@code @SecurityRequirement} — per-operation OpenAPI security requirement reference. */
    public static final ClassName SECURITY_REQUIREMENT
        = ClassName.get(Packages.SECURITY_ANNOTATION, "SecurityRequirement");

    /** {@code @OAuthFlows} — wrapper for OAuth 2.0 flow definitions on a {@code @SecurityScheme}. */
    public static final ClassName OAUTH_FLOWS = ClassName.get(Packages.SECURITY_ANNOTATION, "OAuthFlows");

    /** {@code @OAuthFlow} — single OAuth 2.0 flow declaration. */
    public static final ClassName OAUTH_FLOW = ClassName.get(Packages.SECURITY_ANNOTATION, "OAuthFlow");

    /** {@code SecuritySchemeType} — enum constant for HTTP / OAUTH2 / APIKEY / OPENIDCONNECT / MUTUALTLS. */
    public static final ClassName SECURITY_SCHEME_TYPE = ClassName.get(Packages.PARAMETERS_ENUMS, "SecuritySchemeType");

    /** {@code SecuritySchemeIn} — enum constant for HEADER / QUERY / COOKIE (API key location). */
    public static final ClassName SECURITY_SCHEME_IN = ClassName.get(Packages.PARAMETERS_ENUMS, "SecuritySchemeIn");

    /** Spring Framework's RFC 9457 {@code ProblemDetail} body type. */
    public static final ClassName PROBLEM_DETAIL = ClassName.get("org.springframework.http", "ProblemDetail");

    private SpringOpenApiClassNames() {

        // Not instantiable
    }

    /**
     * Package name constants used by the outer class fields.
     * Nested to mirror the framework's {@code *ClassNames}
     * convention and to avoid checkstyle {@code DeclarationOrder}
     * conflicts.
     *
     * @author Malcolm Rozé
     * @since  0.9.0
     */
    static final class Packages {

        /** Swagger Core 2.x root annotation package ({@code @Operation}, {@code @OpenAPIDefinition}). */
        static final String ROOT_ANNOTATION = "io.swagger.v3.oas.annotations";

        /** Swagger Core 2.x tags annotation package. */
        static final String TAGS_ANNOTATION = "io.swagger.v3.oas.annotations.tags";

        /** Swagger Core 2.x responses annotation package. */
        static final String RESPONSES_ANNOTATION = "io.swagger.v3.oas.annotations.responses";

        /** Swagger Core 2.x media annotation package ({@code @Content} / {@code @Schema}). */
        static final String MEDIA_ANNOTATION = "io.swagger.v3.oas.annotations.media";

        /** Swagger Core 2.x parameters enums package ({@code ParameterIn}). */
        static final String PARAMETERS_ENUMS = "io.swagger.v3.oas.annotations.enums";

        /** Swagger Core 2.x headers annotation package. */
        static final String HEADERS_ANNOTATION = "io.swagger.v3.oas.annotations.headers";

        /** Swagger Core 2.x info annotation package ({@code @Info}, {@code @Contact}, {@code @License}). */
        static final String INFO_ANNOTATION = "io.swagger.v3.oas.annotations.info";

        /** Swagger Core 2.x servers annotation package ({@code @Server}). */
        static final String SERVERS_ANNOTATION = "io.swagger.v3.oas.annotations.servers";

        /** Swagger Core 2.x security annotation package ({@code @SecurityScheme}, {@code @SecurityRequirement}). */
        static final String SECURITY_ANNOTATION = "io.swagger.v3.oas.annotations.security";

        private Packages() {

            // Not instantiable
        }
    }
}
