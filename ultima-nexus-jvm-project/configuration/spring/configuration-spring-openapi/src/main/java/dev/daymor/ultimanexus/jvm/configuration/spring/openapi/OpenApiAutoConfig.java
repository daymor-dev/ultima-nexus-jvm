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

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.info.License;
import io.swagger.v3.oas.models.servers.Server;
import org.springdoc.core.customizers.GlobalOpenApiCustomizer;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;

/**
 * Spring Boot auto-configuration that lets operators override
 * every {@code @ApiInfo} field at runtime via
 * {@code ultima-nexus.openapi.*} properties.
 *
 * <p>
 * <b>Resolution model</b>. The framework registers a
 * {@link GlobalOpenApiCustomizer} that runs AFTER springdoc has
 * merged any source-level {@code @ApiInfo} (emitted as
 * {@code @OpenAPIDefinition} on the generated application class).
 * For each spec field the effective value is:
 * </p>
 * <ol>
 * <li>Operator value bound from
 * {@code ultima-nexus.openapi.*} when non-blank — wins.</li>
 * <li>Otherwise, the value carried by {@code @ApiInfo} at build
 * time.</li>
 * <li>Otherwise, the framework default
 * ({@link OpenApiProperties.Info#DEFAULT_TITLE} /
 * {@link OpenApiProperties.Info#DEFAULT_VERSION} / blank).</li>
 * </ol>
 *
 * <p>
 * <b>Coexistence with user-supplied {@link OpenAPI} beans</b>. The
 * customizer is invoked on whatever {@code OpenAPI} bean springdoc
 * resolves — the framework's own, an application-supplied bean,
 * or the one springdoc constructs from {@code @OpenAPIDefinition}.
 * The customizer never replaces it; it patches non-blank fields.
 * Disable the override entirely with
 * {@code ultima-nexus.openapi.enabled=false}.
 * </p>
 *
 * {@snippet :
 * # application.properties
 * # ultima-nexus.openapi.enabled                  = true   (default)
 * # ultima-nexus.openapi.info.title               = My API
 * # ultima-nexus.openapi.info.version             = 1.0.0
 * # ultima-nexus.openapi.info.contact.email       = api@example.com
 * # ultima-nexus.openapi.servers[0]               = https://api.example.com
 * }
 *
 * @author Malcolm Rozé
 * @see    OpenApiProperties
 * @since  0.9.0
 */
@AutoConfiguration
@ConditionalOnClass({
    OpenAPI.class, GlobalOpenApiCustomizer.class
})
@ConditionalOnProperty(prefix = "ultima-nexus.openapi", name = "enabled", matchIfMissing = true)
@EnableConfigurationProperties(OpenApiProperties.class)
public class OpenApiAutoConfig {

    /**
     * Registers a {@link GlobalOpenApiCustomizer} that overlays
     * the framework's {@code ultima-nexus.openapi.*} properties
     * onto whatever {@link OpenAPI} bean springdoc resolves,
     * giving operators the final say over every {@code info.*}
     * field.
     *
     * @param  properties the framework's OpenAPI properties.
     * @return            the customizer wiring runtime overrides
     *                    into the spec.
     */
    @Bean
    public GlobalOpenApiCustomizer ultimaNexusOpenApiCustomizer(final OpenApiProperties properties) {

        return openApi -> applyProperties(openApi, properties);
    }

    private static void applyProperties(final OpenAPI openApi, final OpenApiProperties properties) {

        final Info info = ensureInfo(openApi);
        final OpenApiProperties.Info infoProps = properties.info();
        overrideIfPresent(infoProps.title(), info::setTitle);
        overrideIfPresent(infoProps.description(), info::setDescription);
        overrideIfPresent(infoProps.version(), info::setVersion);
        overrideIfPresent(infoProps.termsOfService(), info::setTermsOfService);
        applyContact(info, infoProps.contact());
        applyLicense(info, infoProps.license());
        applyDefaultsIfBlank(info);
        applyServers(openApi, properties.servers());
    }

    private static Info ensureInfo(final OpenAPI openApi) {

        Info info = openApi.getInfo();

        if (info == null) {

            info = new Info();
            openApi.setInfo(info);
        }
        return info;
    }

    private static void applyContact(final Info info, final OpenApiProperties.Contact contactProps) {

        if (contactProps.name().isBlank() && contactProps.email().isBlank() && contactProps.url().isBlank()) {

            return;
        }
        Contact contact = info.getContact();

        if (contact == null) {

            contact = new Contact();
            info.setContact(contact);
        }
        overrideIfPresent(contactProps.name(), contact::setName);
        overrideIfPresent(contactProps.email(), contact::setEmail);
        overrideIfPresent(contactProps.url(), contact::setUrl);
    }

    private static void applyLicense(final Info info, final OpenApiProperties.License licenseProps) {

        if (licenseProps.name().isBlank() && licenseProps.url().isBlank()) {

            return;
        }
        License license = info.getLicense();

        if (license == null) {

            license = new License();
            info.setLicense(license);
        }
        overrideIfPresent(licenseProps.name(), license::setName);
        overrideIfPresent(licenseProps.url(), license::setUrl);
    }

    private static void applyServers(final OpenAPI openApi, final List<String> serverUrls) {

        if (serverUrls.isEmpty()) {

            return;
        }
        final List<Server> servers = new ArrayList<>(serverUrls.size());

        for (final String url: serverUrls) {

            servers.add(new Server().url(url));
        }
        openApi.setServers(servers);
    }

    private static void applyDefaultsIfBlank(final Info info) {

        if (info.getTitle() == null || info.getTitle().isBlank()) {

            info.setTitle(OpenApiProperties.Info.DEFAULT_TITLE);
        }

        if (info.getVersion() == null || info.getVersion().isBlank()) {

            info.setVersion(OpenApiProperties.Info.DEFAULT_VERSION);
        }
    }

    private static void overrideIfPresent(final String value, final Consumer<String> setter) {

        if (!value.isBlank()) {

            setter.accept(value);
        }
    }
}
