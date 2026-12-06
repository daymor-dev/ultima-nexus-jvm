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

package dev.daymor.ultimanexus.jvm.configuration.spring.openapi;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.info.License;
import org.junit.jupiter.api.Test;
import org.springdoc.core.customizers.GlobalOpenApiCustomizer;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Boot-context tests proving the {@link OpenApiAutoConfig} registers a
 * {@link GlobalOpenApiCustomizer} that overlays
 * {@code ultima-nexus.openapi.*} properties onto an
 * {@link OpenAPI} bean, that operator-supplied properties win over
 * any annotation-supplied {@link Info} (precedence model documented
 * on {@link OpenApiAutoConfig}), and that the master toggle
 * suppresses the customiser entirely.
 *
 * @author Malcolm Rozé
 */
class OpenApiAutoConfigTest {

    /** Bean name the auto-config registers. */
    private static final String CUSTOMIZER_BEAN = "ultimaNexusOpenApiCustomizer";

    /** Property toggling the framework openapi wiring off. */
    private static final String DISABLED = "ultima-nexus.openapi.enabled=false";

    /** Property overriding the {@code info.title} field. */
    private static final String CUSTOM_TITLE = "ultima-nexus.openapi.info.title=Order Service API";

    /** Property overriding the {@code info.version} field. */
    private static final String CUSTOM_VERSION = "ultima-nexus.openapi.info.version=1.4.2";

    /** Property setting a contact email. */
    private static final String CUSTOM_CONTACT_EMAIL = "ultima-nexus.openapi.info.contact.email=ops@example.com";

    /** Property setting a license name. */
    private static final String CUSTOM_LICENSE_NAME = "ultima-nexus.openapi.info.license.name=Apache-2.0";

    /** Property setting a single server URL. */
    private static final String CUSTOM_SERVER = "ultima-nexus.openapi.servers[0]=https://api.example.com";

    /** Expected title when the override is applied. */
    private static final String EXPECTED_TITLE = "Order Service API";

    /** Expected version when the override is applied. */
    private static final String EXPECTED_VERSION = "1.4.2";

    /** Default title the framework applies when no other source supplies one. */
    private static final String DEFAULT_TITLE = "Ultima Nexus JVM API";

    /** Default version the framework applies when no other source supplies one. */
    private static final String DEFAULT_VERSION = "0.0.0";

    /** Title fixture playing the role of an {@code @ApiInfo}-supplied value. */
    private static final String ANNOTATION_TITLE = "Annotation Title";

    /** Version fixture playing the role of an {@code @ApiInfo}-supplied value. */
    private static final String ANNOTATION_VERSION = "9.9.9";

    /** Boot-context runner pre-loaded with the openapi auto-config. */
    private final ApplicationContextRunner runner
        = new ApplicationContextRunner().withConfiguration(AutoConfigurations.of(OpenApiAutoConfig.class));

    @Test
    void shouldRegisterCustomizerBean() {

        runner
            .run(context -> assertThat(context).hasSingleBean(GlobalOpenApiCustomizer.class).hasBean(CUSTOMIZER_BEAN));
    }

    @Test
    void shouldFillBlankTitleAndVersionWithFrameworkDefaults() {

        runner.run(context -> {

            final OpenAPI openApi = customizedSpec(context.getBean(GlobalOpenApiCustomizer.class));
            assertThat(openApi.getInfo().getTitle()).isEqualTo(DEFAULT_TITLE);
            assertThat(openApi.getInfo().getVersion()).isEqualTo(DEFAULT_VERSION);
        });
    }

    @Test
    void shouldHonourInfoPropertyOverrides() {

        runner.withPropertyValues(CUSTOM_TITLE, CUSTOM_VERSION).run(context -> {

            final OpenAPI openApi = customizedSpec(context.getBean(GlobalOpenApiCustomizer.class));
            assertThat(openApi.getInfo().getTitle()).isEqualTo(EXPECTED_TITLE);
            assertThat(openApi.getInfo().getVersion()).isEqualTo(EXPECTED_VERSION);
        });
    }

    @Test
    void shouldOverrideAnnotationSuppliedTitleWhenPropertyPresent() {

        runner.withPropertyValues(CUSTOM_TITLE).run(context -> {

            final OpenAPI openApi = annotationLikeSpec();
            context.getBean(GlobalOpenApiCustomizer.class).customise(openApi);
            assertThat(openApi.getInfo().getTitle()).isEqualTo(EXPECTED_TITLE);
            assertThat(openApi.getInfo().getVersion()).isEqualTo(ANNOTATION_VERSION);
        });
    }

    @Test
    void shouldPreserveAnnotationValuesWhenNoPropertySet() {

        runner.run(context -> {

            final OpenAPI openApi = annotationLikeSpec();
            context.getBean(GlobalOpenApiCustomizer.class).customise(openApi);
            assertThat(openApi.getInfo().getTitle()).isEqualTo(ANNOTATION_TITLE);
            assertThat(openApi.getInfo().getVersion()).isEqualTo(ANNOTATION_VERSION);
        });
    }

    @Test
    void shouldAttachContactAndLicenseFromProperties() {

        runner.withPropertyValues(CUSTOM_CONTACT_EMAIL, CUSTOM_LICENSE_NAME).run(context -> {

            final OpenAPI openApi = customizedSpec(context.getBean(GlobalOpenApiCustomizer.class));
            assertThat(openApi.getInfo().getContact()).isNotNull();
            assertThat(openApi.getInfo().getContact().getEmail()).isEqualTo("ops@example.com");
            assertThat(openApi.getInfo().getLicense()).isNotNull();
            assertThat(openApi.getInfo().getLicense().getName()).isEqualTo("Apache-2.0");
        });
    }

    @Test
    void shouldReplaceServersWhenPropertyListNonEmpty() {

        runner.withPropertyValues(CUSTOM_SERVER).run(context -> {

            final OpenAPI openApi = annotationLikeSpec();
            context.getBean(GlobalOpenApiCustomizer.class).customise(openApi);
            assertThat(openApi.getServers()).hasSize(1);
            assertThat(openApi.getServers().get(0).getUrl()).isEqualTo("https://api.example.com");
        });
    }

    @Test
    void shouldLeaveContactBlankWhenNoPropertyAndNoAnnotation() {

        runner.run(context -> {

            final OpenAPI openApi = customizedSpec(context.getBean(GlobalOpenApiCustomizer.class));
            assertThat(openApi.getInfo().getContact()).isNull();
            assertThat(openApi.getInfo().getLicense()).isNull();
        });
    }

    @Test
    void shouldSuppressAutoConfigWhenDisabled() {

        runner.withPropertyValues(DISABLED)
            .run(context -> assertThat(context).doesNotHaveBean(GlobalOpenApiCustomizer.class)
                .doesNotHaveBean(CUSTOMIZER_BEAN));
    }

    private static OpenAPI customizedSpec(final GlobalOpenApiCustomizer customizer) {

        final OpenAPI openApi = new OpenAPI();
        customizer.customise(openApi);
        return openApi;
    }

    private static OpenAPI annotationLikeSpec() {

        final OpenAPI openApi = new OpenAPI();
        final Info info = new Info().title(ANNOTATION_TITLE).version(ANNOTATION_VERSION);
        info.setContact(new Contact().name("Annotation Team"));
        info.setLicense(new License().name("MIT"));
        openApi.setInfo(info);
        return openApi;
    }
}
