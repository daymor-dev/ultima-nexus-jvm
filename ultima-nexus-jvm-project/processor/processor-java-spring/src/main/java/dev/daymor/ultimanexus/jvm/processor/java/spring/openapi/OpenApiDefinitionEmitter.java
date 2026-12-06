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

import java.util.List;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.CodeBlock;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.processor.common.internal.Internal;
import dev.daymor.ultimanexus.jvm.processor.common.openapi.ApiInfoConfig;

/**
 * Builds the Swagger {@code @OpenAPIDefinition} annotation
 * surfacing the application-wide OpenAPI {@code info} block from
 * the resolved {@link ApiInfoConfig}.
 *
 * <p>
 * Returns {@code null} when {@link ApiInfoConfig#enabled()} is
 * {@code false} — the generated application class then carries no
 * extra annotation and the framework's
 * {@code OpenApiAutoConfig} default {@code info} block applies
 * via runtime properties.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    ApiInfoConfig
 * @since  0.9.0
 */
@Internal
public final class OpenApiDefinitionEmitter {

    /** {@code @OpenAPIDefinition.info} attribute. */
    private static final String INFO = "info";

    /** {@code @OpenAPIDefinition.servers} attribute. */
    private static final String SERVERS = "servers";

    /** {@code @Info.title} attribute. */
    private static final String TITLE = "title";

    /** {@code @Info.description} attribute. */
    private static final String DESCRIPTION = "description";

    /** {@code @Info.version} attribute. */
    private static final String VERSION = "version";

    /** {@code @Info.contact} attribute. */
    private static final String CONTACT = "contact";

    /** {@code @Info.license} attribute. */
    private static final String LICENSE = "license";

    /** {@code @Info.termsOfService} attribute. */
    private static final String TERMS_OF_SERVICE = "termsOfService";

    /** Shared {@code name} attribute used by {@code @Contact} and {@code @License}. */
    private static final String NAME = "name";

    /** {@code @Contact.email} attribute. */
    private static final String EMAIL = "email";

    /** Shared {@code url} attribute used by {@code @Contact}, {@code @License}, and {@code @Server}. */
    private static final String URL = "url";

    private OpenApiDefinitionEmitter() {

        // Not instantiable
    }

    /**
     * Builds the {@code @OpenAPIDefinition} annotation for the
     * supplied config; returns {@code null} when no application
     * metadata should be emitted.
     *
     * @param  config the resolved API info config.
     * @return        the annotation spec, or {@code null}.
     */
    public static @Nullable AnnotationSpec build(final ApiInfoConfig config) {

        if (!config.enabled()) {

            return null;
        }
        final AnnotationSpec.Builder definitionBuilder
            = AnnotationSpec.builder(SpringOpenApiClassNames.OPEN_API_DEFINITION);
        definitionBuilder.addMember(INFO, "$L", buildInfo(config));
        final List<String> servers = config.metadata().servers();

        if (!servers.isEmpty()) {

            definitionBuilder.addMember(SERVERS, "$L", buildServersArray(servers));
        }
        return definitionBuilder.build();
    }

    private static AnnotationSpec buildInfo(final ApiInfoConfig config) {

        final AnnotationSpec.Builder infoBuilder = AnnotationSpec.builder(SpringOpenApiClassNames.INFO)
            .addMember(TITLE, "$S", config.title())
            .addMember(VERSION, "$S", config.version());

        if (!config.description().isEmpty()) {

            infoBuilder.addMember(DESCRIPTION, "$S", config.description());
        }

        if (!config.metadata().termsOfService().isEmpty()) {

            infoBuilder.addMember(TERMS_OF_SERVICE, "$S", config.metadata().termsOfService());
        }

        if (!config.contact().isEmpty()) {

            infoBuilder.addMember(CONTACT, "$L", buildContact(config.contact()));
        }

        if (!config.license().isEmpty()) {

            infoBuilder.addMember(LICENSE, "$L", buildLicense(config.license()));
        }
        return infoBuilder.build();
    }

    private static AnnotationSpec buildContact(final ApiInfoConfig.Contact contact) {

        final AnnotationSpec.Builder contactBuilder = AnnotationSpec.builder(SpringOpenApiClassNames.CONTACT);

        if (!contact.name().isEmpty()) {

            contactBuilder.addMember(NAME, "$S", contact.name());
        }

        if (!contact.email().isEmpty()) {

            contactBuilder.addMember(EMAIL, "$S", contact.email());
        }

        if (!contact.url().isEmpty()) {

            contactBuilder.addMember(URL, "$S", contact.url());
        }
        return contactBuilder.build();
    }

    private static AnnotationSpec buildLicense(final ApiInfoConfig.License license) {

        final AnnotationSpec.Builder licenseBuilder = AnnotationSpec.builder(SpringOpenApiClassNames.LICENSE);

        if (!license.name().isEmpty()) {

            licenseBuilder.addMember(NAME, "$S", license.name());
        }

        if (!license.url().isEmpty()) {

            licenseBuilder.addMember(URL, "$S", license.url());
        }
        return licenseBuilder.build();
    }

    private static CodeBlock buildServersArray(final List<String> servers) {

        final CodeBlock.Builder array = CodeBlock.builder().add("{");
        boolean first = true;

        for (final String url: servers) {

            if (!first) {

                array.add(", ");
            }
            array.add("$L", AnnotationSpec.builder(SpringOpenApiClassNames.SERVER).addMember(URL, "$S", url).build());
            first = false;
        }
        array.add("}");
        return array.build();
    }
}
