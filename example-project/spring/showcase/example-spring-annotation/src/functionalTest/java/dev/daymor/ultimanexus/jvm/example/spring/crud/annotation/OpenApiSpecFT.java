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

package dev.daymor.ultimanexus.jvm.example.spring.crud.annotation;

import java.util.Map;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.Operation;
import io.swagger.v3.oas.models.PathItem;
import io.swagger.v3.oas.models.headers.Header;
import io.swagger.v3.oas.models.parameters.Parameter;
import io.swagger.v3.oas.models.responses.ApiResponse;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.client.RestTestClient;

import dev.daymor.ultimanexus.jvm.test.functional.spring.PostgresContainerTestConfig;
import dev.daymor.ultimanexus.jvm.test.functional.spring.openapi.OpenApiSpecs;
import dev.daymor.ultimanexus.jvm.test.functional.spring.security.JwtTestFactory;
import dev.daymor.ultimanexus.jvm.test.functional.spring.security.SecuredFtTestConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * End-to-end functional test for the application-level OpenAPI
 * declarations that the per-entity generated suites cannot derive —
 * the {@code @ApiInfo} document metadata, the {@code @ApiSecurityScheme}
 * components, the {@code Tag} entity's {@code @ApiMeta} operation
 * overrides, and the {@code @ApiMeta(consumes = ...)} content-type
 * narrowing.
 *
 * <p>
 * The framework-universal OpenAPI behaviour — the class-level entity
 * {@code @Tag}, the per-operation status-code matrix (including the bulk
 * {@code 207}), a secured entity's security requirement, and the
 * RFC 9745 / 8594 / 8288 deprecation headers — is asserted by the
 * generated {@code FTOpenApiStatusMatrixTest} and
 * {@code FTOpenApiDeprecationHeadersTest} suites on each entity, and the
 * idempotency replay / 422 contracts by {@code FTIdempotencyKeyTest}.
 * This suite covers only what is bound to the application's own
 * declarations.
 * </p>
 *
 * <p>
 * This is the single irreducible app-level functional test that stays
 * hand-written in the pure-annotation example. The {@code @ApiInfo} and
 * {@code @ApiSecurity} document declarations are resolved only on the
 * {@code @GenerateApplication}-annotated application class, and this is
 * the one example that uses {@code @GenerateApplication}; the assertions
 * here verify framework annotations (not hand-written beans), so the file
 * remains a faithful picture of the annotation tier even though it is
 * hand-written. It cannot move to the customized example, whose
 * hand-written {@code @SpringBootApplication} carries no
 * {@code @GenerateApplication} and would leave the declarations inert.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureRestTestClient
@Import({
    PostgresContainerTestConfig.class, SecuredFtTestConfig.class
})
@ActiveProfiles("test")
class OpenApiSpecFT {

    /** Springdoc default URI serving the OpenAPI document as JSON. */
    private static final String API_DOCS_URI = "/v3/api-docs";

    /** Title supplied via {@code @ApiInfo} on the example application class. */
    private static final String CUSTOM_TITLE = "Ultima Nexus Annotation Example API";

    /** Version supplied via {@code @ApiInfo} on the example application class. */
    private static final String CUSTOM_VERSION = "0.7.0";

    /** Tag name supplied via {@code @ApiMeta.tags} on the {@code Tag} entity. */
    private static final String CUSTOM_TAG = "Tagging";

    /** Operation summary supplied via {@code @ApiMeta.summary} on the {@code Tag} entity. */
    private static final String CUSTOM_SUMMARY = "Manage tags";

    /** Operation description supplied via {@code @ApiMeta.description} on the {@code Tag} entity. */
    private static final String CUSTOM_DESCRIPTION = "Free-form labels attached to companies.";

    /** Collection path for the {@code Tag} resource, under the API prefix. */
    private static final String TAGS_PATH = "/api/tags";

    /** HTTP header carrying the client-supplied idempotency key. */
    private static final String IDEMPOTENCY_KEY_HEADER = "Idempotency-Key";

    /** RFC 9745 deprecation response header name. */
    private static final String DEPRECATION_HEADER = "Deprecation";

    /** RFC 8594 sunset response header name. */
    private static final String SUNSET_HEADER = "Sunset";

    /** RFC 8288 link response header name. */
    private static final String LINK_HEADER = "Link";

    /** Security scheme key for the bearer JWT scheme. */
    private static final String BEARER_AUTH_SCHEME = "bearerAuth";

    /** Security scheme key for the API key header scheme. */
    private static final String API_KEY_HEADER_SCHEME = "apiKeyHeader";

    /** Request-body field name used by the {@code Tag} payloads. */
    private static final String LABEL_FIELD = "label";

    /** HTTP 415 Unsupported Media Type status code. */
    private static final int HTTP_UNSUPPORTED_MEDIA_TYPE = 415;

    /** Spring Boot's auto-configured rest client wired to the random server port. */
    @Autowired
    private RestTestClient client;

    /** Mints the bearer token every request needs: one @Secured entity locks the whole application. */
    @Autowired
    private JwtTestFactory jwtTestFactory;

    @BeforeEach
    void authenticateClient() {

        client = client.mutate()
            .defaultHeader("Authorization", "Bearer " + jwtTestFactory.mintForRoles("USER", "ADMIN"))
            .build();
    }

    @Test
    void shouldServeOpenApiSpecWithApplicationApiInfo() {

        client.get()
            .uri(API_DOCS_URI)
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .jsonPath("$.openapi")
            .exists()
            .jsonPath("$.info.title")
            .isEqualTo(CUSTOM_TITLE)
            .jsonPath("$.info.version")
            .isEqualTo(CUSTOM_VERSION)
            .jsonPath("$.info.contact.email")
            .isEqualTo("api@example.com")
            .jsonPath("$.info.license.name")
            .isEqualTo("Apache-2.0")
            .jsonPath("$.servers[0].url")
            .isEqualTo("https://annotation-example.test");
    }

    @Test
    void shouldEmitApiMetaOverridesOnDecoratedTagEntity() {

        final OpenAPI openApi = parseSpec();
        final PathItem tagsPath = openApi.getPaths().get(TAGS_PATH);
        assertThat(tagsPath).as("/tags path entry").isNotNull();

        final Operation postTag = tagsPath.getPost();
        assertThat(postTag).as("POST /tags operation").isNotNull();
        assertThat(postTag.getSummary()).as("@ApiMeta.summary").isEqualTo(CUSTOM_SUMMARY);
        assertThat(postTag.getDescription()).as("@ApiMeta.description").isEqualTo(CUSTOM_DESCRIPTION);
        assertThat(postTag.getTags()).as("@ApiMeta.tags").contains(CUSTOM_TAG);
        assertThat(postTag.getDeprecated()).as("@ApiMeta.deprecated").isTrue();

        final boolean idempotencyKey = postTag.getParameters() != null
            && postTag.getParameters().stream().map(Parameter::getName).anyMatch(IDEMPOTENCY_KEY_HEADER::equals);
        assertThat(idempotencyKey).as("Idempotency-Key documented on POST /tags").isTrue();

        final ApiResponse postCreated = postTag.getResponses().get("201");
        assertThat(postCreated).as("201 entry on POST /tags").isNotNull();
        final Map<String, Header> headers = postCreated.getHeaders();
        assertThat(headers).as("Deprecation headers on POST /tags 201")
            .isNotNull()
            .containsKeys(DEPRECATION_HEADER, SUNSET_HEADER, LINK_HEADER);
    }

    @Test
    void shouldRegisterApiSecuritySchemesUnderComponents() {

        final OpenAPI openApi = parseSpec();
        final Map<String, SecurityScheme> schemes = openApi.getComponents().getSecuritySchemes();
        assertThat(schemes).as("components.securitySchemes")
            .isNotNull()
            .containsKeys(BEARER_AUTH_SCHEME, API_KEY_HEADER_SCHEME);

        final SecurityScheme bearer = schemes.get(BEARER_AUTH_SCHEME);
        assertThat(bearer.getType()).as("bearerAuth.type").isEqualTo(SecurityScheme.Type.HTTP);
        assertThat(bearer.getScheme()).as("bearerAuth.scheme").isEqualTo("bearer");
        assertThat(bearer.getBearerFormat()).as("bearerAuth.bearerFormat").isEqualTo("JWT");

        final SecurityScheme apiKey = schemes.get(API_KEY_HEADER_SCHEME);
        assertThat(apiKey.getType()).as("apiKeyHeader.type").isEqualTo(SecurityScheme.Type.APIKEY);
        assertThat(apiKey.getIn()).as("apiKeyHeader.in").isEqualTo(SecurityScheme.In.HEADER);
        assertThat(apiKey.getName()).as("apiKeyHeader.name").isEqualTo("X-API-Key");
    }

    @Test
    void shouldStillAcceptApplicationJsonOnTagsAfterContentTypesNarrowing() {

        client.post()
            .uri(TAGS_PATH)
            .contentType(MediaType.APPLICATION_JSON)
            .accept(MediaType.APPLICATION_JSON)
            .body(Map.of(LABEL_FIELD, "json-keeps-working"))
            .exchange()
            .expectStatus()
            .is2xxSuccessful();
    }

    @Test
    void shouldKeepGetTagsRespondingWhenApiMetaConsumesIsSetOnTagEntity() {

        client.get().uri(TAGS_PATH).exchange().expectStatus().is2xxSuccessful();
    }

    @Test
    void shouldRejectPostTagsWithUnsupportedContentTypeWhenApiMetaConsumesNarrowsRequestBody() {

        client.post()
            .uri(TAGS_PATH)
            .contentType(MediaType.TEXT_PLAIN)
            .accept(MediaType.APPLICATION_JSON)
            .body("not json")
            .exchange()
            .expectStatus()
            .isEqualTo(HTTP_UNSUPPORTED_MEDIA_TYPE);
    }

    private OpenAPI parseSpec() {

        final String spec = client.get()
            .uri(API_DOCS_URI)
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody(String.class)
            .returnResult()
            .getResponseBody();
        final OpenAPI openApi = OpenApiSpecs.parse(spec);
        assertThat(openApi).as("OpenAPI document must parse").isNotNull();
        return openApi;
    }
}
