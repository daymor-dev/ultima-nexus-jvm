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

package dev.daymor.ultimanexus.jvm.example.spring.crud.customized;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.media.Schema;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.client.RestTestClient;

import dev.daymor.ultimanexus.jvm.example.spring.crud.customized.security.AuthenticatedFtTestConfig;
import dev.daymor.ultimanexus.jvm.test.functional.spring.PostgresContainerTestConfig;
import dev.daymor.ultimanexus.jvm.test.functional.spring.openapi.OpenApiSpecs;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * End-to-end functional test proving that the framework derives
 * per-component {@code @Schema(description = ..., example = ...)}
 * metadata on every generated DTO record from the source record's
 * Javadoc, so the OpenAPI 3.1 spec served on {@code /v3/api-docs}
 * surfaces the documentation to downstream consumers (Swagger UI,
 * client generators).
 *
 * <p>
 * The {@link Parcel} source record carries class-level Javadoc
 * with {@code @param} labels for each component and a framework
 * {@code @example.label} label. After code generation the
 * {@code ParcelDto} record carries {@code @Schema} annotations
 * with those descriptions and the example payload; springdoc reads
 * those annotations at runtime and emits them on the
 * {@code components.schemas.ParcelDto.properties} entries of the
 * served spec.
 * </p>
 *
 * <p>
 * This stays hand-written rather than generated: the asserted schema
 * descriptions and example ({@code "The parcel label (non-nullable)."},
 * {@code "product-alpha"}) are the entity's own source Javadoc text, which
 * the generator cannot reproduce as an expected literal.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureRestTestClient
@Import({
    PostgresContainerTestConfig.class, AuthenticatedFtTestConfig.class
})
@ActiveProfiles("test")
class OpenApiDtoSchemaFT {

    /** Springdoc default URI serving the OpenAPI document as JSON. */
    private static final String API_DOCS_URI = "/v3/api-docs";

    /** Schema name of the framework-generated {@code ParcelDto} record. */
    private static final String PARCEL_DTO_SCHEMA = "ParcelDto";

    /** Source-record component name carrying both a description and an example payload. */
    private static final String LABEL_PROPERTY = "label";

    /** Source-record component name carrying only a description. */
    private static final String ID_PROPERTY = "id";

    /** Spring Boot's auto-configured rest client wired to the random server port. */
    @Autowired
    private RestTestClient client;

    @Test
    void shouldExposeSprocketDtoSchemaInComponentsBlock() {

        final OpenAPI openApi = parseSpec();
        assertThat(openApi.getComponents()).as("OpenAPI components block").isNotNull();
        assertThat(openApi.getComponents().getSchemas()).as("registered schemas").containsKey(PARCEL_DTO_SCHEMA);
    }

    @Test
    void shouldEmitSchemaDescriptionOnIdComponentFromTypeLevelAtParamTag() {

        final Schema<?> labelProperty = parcelDtoProperty(ID_PROPERTY);

        assertThat(labelProperty.getDescription()).as("ParcelDto.id description").isEqualTo("The unique identifier.");
    }

    @Test
    void shouldEmitSchemaDescriptionAndExampleOnLabelComponent() {

        final Schema<?> labelProperty = parcelDtoProperty(LABEL_PROPERTY);

        assertThat(labelProperty.getDescription()).as("ParcelDto.label description")
            .isEqualTo("The parcel label (non-nullable).");
        assertThat(labelProperty.getExample()).as("ParcelDto.label example").isEqualTo("product-alpha");
    }

    @SuppressWarnings("unchecked")
    private Schema<?> parcelDtoProperty(final String propertyName) {

        final OpenAPI openApi = parseSpec();
        final Schema<?> dtoSchema = openApi.getComponents().getSchemas().get(PARCEL_DTO_SCHEMA);
        assertThat(dtoSchema).as("ParcelDto schema").isNotNull();
        assertThat(dtoSchema.getProperties()).as("ParcelDto properties").isNotNull();
        final Schema<?> property = (Schema<?>) dtoSchema.getProperties().get(propertyName);
        assertThat(property).as("ParcelDto." + propertyName + " property").isNotNull();
        return property;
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
