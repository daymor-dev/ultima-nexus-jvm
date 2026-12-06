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

package dev.daymor.ultimanexus.jvm.annotation;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Application-wide OpenAPI {@code info} block. Opt-in. When
 * present on the {@code @SpringBootApplication} class (or on the
 * {@link GenerateApplication} container), the framework emits a
 * Swagger Core {@code @OpenAPIDefinition} so {@code springdoc-openapi}
 * advertises the title, description, version, contact, license,
 * and server URLs on the generated spec at runtime.
 *
 * <p>
 * Every attribute is overridable at runtime via the
 * {@code ultima-nexus.openapi.info.*} property family — the
 * annotation supplies the build-time defaults; ops teams pick the
 * final values.
 * </p>
 *
 * {@snippet :
 * @ApiInfo(
 *     title       = "Acme Tenant API",
 *     description = "Public-facing tenant management for Acme Corp.",
 *     version     = "1.0",
 *     contact     = @ApiInfo.Contact(name = "Acme API Team", email = "api@acme.example"),
 *     license     = @ApiInfo.License(name = "Apache 2.0", url = "https://www.apache.org/licenses/LICENSE-2.0"),
 *     servers     = { "https://api.acme.example" })
 * @GenerateApplication
 * public final class AcmeApp { ... }
 * }
 *
 * @author Malcolm Rozé
 * @see    ApiMeta
 * @see    VersionStrategy
 * @since  0.9.0
 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.CLASS)
public @interface ApiInfo {

    /**
     * Spec {@code info.title}. When empty, the framework falls
     * back to the build artifact name resolved at startup.
     *
     * @return the title
     */
    String title() default "";

    /**
     * Spec {@code info.description}.
     *
     * @return the description
     */
    String description() default "";

    /**
     * Spec {@code info.version}. When empty, the framework falls
     * back to the build project version resolved at startup.
     *
     * @return the version
     */
    String version() default "";

    /**
     * Spec {@code info.contact}.
     *
     * @return the contact block
     */
    Contact contact() default @Contact;

    /**
     * Spec {@code info.license}.
     *
     * @return the license block
     */
    License license() default @License;

    /**
     * Public-facing server URLs (one entry per environment).
     * Emitted under spec {@code servers}.
     *
     * @return the server URLs
     */
    String[] servers() default {};

    /**
     * Spec {@code info.termsOfService}.
     *
     * @return the terms-of-service URL
     */
    String termsOfService() default "";

    /**
     * Application-wide API-versioning strategy. Selects how every
     * versioned entity's API version (declared per entity via
     * {@link ApiMeta#version()}) is carried on the wire — path
     * segment, request header, vendor media type, or query
     * parameter.
     *
     * <p>
     * The framework configures Spring's native API-version resolver
     * from this single value, so one strategy applies uniformly
     * across the whole application. The default
     * {@link VersionStrategy#URL} embeds the version in the path
     * (for example {@code /v2/companies}) and is the most
     * cache-friendly choice for public APIs. Ops teams may override
     * the resolved strategy at runtime through the
     * {@code ultima-nexus.api-versioning.*} properties or the standard
     * {@code spring.mvc.apiversion.use.*} properties.
     * </p>
     *
     * @return the application-wide versioning strategy (default
     *         {@link VersionStrategy#URL})
     */
    VersionStrategy versioning() default VersionStrategy.URL;

    /**
     * Vendor token embedded in vendor media types when the
     * application uses {@link VersionStrategy#MEDIA_TYPE}
     * versioning. The default {@code "application"} yields
     * {@code application/vnd.application.v{N}+json}; supplying
     * {@code "acme"} yields {@code application/vnd.acme.v{N}+json}.
     *
     * @return the vendor token (must be a non-empty token of
     *         lower-case ASCII letters / digits / hyphens)
     */
    String mediaTypeVendor() default "application";

    /**
     * Nested OpenAPI {@code info.contact} block. All fields
     * default to empty; nothing is emitted when every field is
     * empty.
     *
     * @author Malcolm Rozé
     * @since  0.9.0
     */
    @Target({})
    @Retention(RetentionPolicy.CLASS)
    @interface Contact {

        /**
         * Contact name.
         *
         * @return the contact name
         */
        String name() default "";

        /**
         * Contact email.
         *
         * @return the contact email
         */
        String email() default "";

        /**
         * Contact URL.
         *
         * @return the contact URL
         */
        String url() default "";
    }

    /**
     * Nested OpenAPI {@code info.license} block. All fields
     * default to empty; nothing is emitted when every field is
     * empty.
     *
     * @author Malcolm Rozé
     * @since  0.9.0
     */
    @Target({})
    @Retention(RetentionPolicy.CLASS)
    @interface License {

        /**
         * License SPDX name (e.g. {@code Apache-2.0}).
         *
         * @return the license name
         */
        String name() default "";

        /**
         * License URL.
         *
         * @return the license URL
         */
        String url() default "";
    }
}
