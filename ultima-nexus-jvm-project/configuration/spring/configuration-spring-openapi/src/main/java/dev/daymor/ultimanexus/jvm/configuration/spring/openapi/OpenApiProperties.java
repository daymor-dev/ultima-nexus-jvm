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

import java.util.List;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Runtime properties driving the framework's OpenAPI 3.1
 * auto-configuration, bound under the prefix
 * {@code ultima-nexus.openapi}. Every field of the build-time
 * {@code @ApiInfo} annotation has a matching property here, so
 * operators can override any annotation value at runtime without
 * rebuilding.
 *
 * <p>
 * <b>Precedence</b>. For every {@code info.*} field, the resolution
 * order is:
 * </p>
 * <ol>
 * <li>Non-blank value bound from {@code ultima-nexus.openapi.info.*}
 * (operator wins)</li>
 * <li>Value supplied by {@code @ApiInfo} on the application class
 * (build-time default)</li>
 * <li>Framework default ({@code "Ultima Nexus JVM API"} /
 * {@code "0.0.0"} / blank)</li>
 * </ol>
 *
 * <p>
 * Every component carries {@code @DefaultValue} so applications
 * that do not declare any {@code ultima-nexus.openapi.*} property
 * still get a sensible default OpenAPI document.
 * </p>
 *
 * {@snippet lang=properties :
 * # application.properties
 * ultima-nexus.openapi.enabled                  = true
 * ultima-nexus.openapi.info.title               = Order Service API
 * ultima-nexus.openapi.info.version             = 1.4.2
 * ultima-nexus.openapi.info.description         = Public-facing order REST surface.
 * ultima-nexus.openapi.info.terms-of-service    = https://example.com/tos
 * ultima-nexus.openapi.info.contact.name        = Order Team
 * ultima-nexus.openapi.info.contact.email       = orders@example.com
 * ultima-nexus.openapi.info.contact.url         = https://example.com/contact
 * ultima-nexus.openapi.info.license.name        = Apache-2.0
 * ultima-nexus.openapi.info.license.url         = https://www.apache.org/licenses/LICENSE-2.0
 * ultima-nexus.openapi.servers[0]               = https://api.example.com
 * ultima-nexus.openapi.servers[1]               = https://api-staging.example.com
 * }
 *
 * @param  enabled master toggle for spec emission.
 * @param  info    info-block properties driving the OpenAPI
 *                 {@code info} object.
 * @param  servers public-facing server URLs (one entry per
 *                 environment). When non-empty, these replace any
 *                 {@code servers} array set via {@code @ApiInfo}.
 * @author         Malcolm Rozé
 * @since          0.9.0
 */
@ConfigurationProperties(prefix = "ultima-nexus.openapi")
public record OpenApiProperties(
    @DefaultValue("true") boolean enabled, @DefaultValue Info info, @DefaultValue List<String> servers) {

    /**
     * Properties bound under {@code ultima-nexus.openapi.info.*}
     * populating the OpenAPI document's {@code info} block.
     *
     * @param  title          the API title. Defaults to the
     *                        framework brand
     *                        ({@code "Ultima Nexus JVM API"}) when
     *                        the operator leaves this blank AND
     *                        no {@code @ApiInfo.title} is set.
     * @param  description    a human-readable API description.
     *                        Blank by default.
     * @param  version        the API version. Defaults to
     *                        {@code "0.0.0"} when the operator
     *                        leaves this blank AND no
     *                        {@code @ApiInfo.version} is set.
     * @param  termsOfService spec {@code info.termsOfService}.
     *                        Blank by default.
     * @param  contact        nested contact block.
     * @param  license        nested license block.
     * @author                Malcolm Rozé
     * @since                 0.9.0
     */
    public record Info(
        @DefaultValue("") String title, @DefaultValue("") String description, @DefaultValue("") String version,
        @DefaultValue("") String termsOfService, @DefaultValue Contact contact, @DefaultValue License license) {

        /** Default title applied when neither operator nor annotation supplies one. */
        public static final String DEFAULT_TITLE = "Ultima Nexus JVM API";

        /** Default version applied when neither operator nor annotation supplies one. */
        public static final String DEFAULT_VERSION = "0.0.0";
    }

    /**
     * Nested {@code info.contact} block bound under
     * {@code ultima-nexus.openapi.info.contact.*}.
     *
     * @param  name  contact name.
     * @param  email contact email.
     * @param  url   contact URL.
     * @author       Malcolm Rozé
     * @since        0.9.0
     */
    public record Contact(@DefaultValue("") String name, @DefaultValue("") String email, @DefaultValue("") String url) {

    }

    /**
     * Nested {@code info.license} block bound under
     * {@code ultima-nexus.openapi.info.license.*}.
     *
     * @param  name SPDX license name (e.g. {@code Apache-2.0}).
     * @param  url  license URL.
     * @author      Malcolm Rozé
     * @since       0.9.0
     */
    public record License(@DefaultValue("") String name, @DefaultValue("") String url) {

    }
}
