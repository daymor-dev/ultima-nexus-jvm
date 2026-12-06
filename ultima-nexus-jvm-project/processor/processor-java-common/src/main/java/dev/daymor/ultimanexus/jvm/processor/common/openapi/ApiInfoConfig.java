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

package dev.daymor.ultimanexus.jvm.processor.common.openapi;

import java.util.List;
import java.util.Objects;

/**
 * Application-wide OpenAPI {@code info} block resolved from the
 * {@code @ApiInfo} annotation on the
 * {@code @SpringBootApplication} or {@code @GenerateApplication}
 * class. Vendor-neutral; the Spring-side emitter maps it to a
 * Swagger {@code @OpenAPIDefinition}.
 *
 * <p>
 * {@link #disabled()} represents the zero-annotation baseline —
 * the framework's default {@code info.title} ("Ultima Nexus JVM
 * API") still applies via the {@code OpenApiAutoConfig} runtime
 * properties.
 * </p>
 *
 * @param  enabled     {@code true} when {@code @ApiInfo} was
 *                     present on the source class.
 * @param  title       spec {@code info.title} override.
 * @param  description spec {@code info.description} override.
 * @param  version     spec {@code info.version} override.
 * @param  contact     the contact sub-block.
 * @param  license     the license sub-block.
 * @param  metadata    servers + terms-of-service in one record
 *                     so the parent stays under the 7-component
 *                     cap.
 * @author             Malcolm Rozé
 * @see                ApiInfoResolver
 * @see                dev.daymor.ultimanexus.jvm.annotation.ApiInfo
 * @since              0.9.0
 */
public record ApiInfoConfig(
    boolean enabled, String title, String description, String version, Contact contact, License license,
    Metadata metadata) {

    /** Inert default returned when {@code @ApiInfo} is absent. */
    public static final ApiInfoConfig DISABLED
        = new ApiInfoConfig(false, "", "", "", Contact.EMPTY, License.EMPTY, Metadata.EMPTY);

    /** Shared label used by {@link Contact} / {@link License} for the {@code name} component. */
    static final String NAME_FIELD = "name";

    /** Shared label used by {@link Contact} / {@link License} for the {@code url} component. */
    static final String URL_FIELD = "url";

    /** Shared {@code version} token — the {@code info.version} field label and the {@code PARAM}-strategy query key. */
    static final String VERSION_FIELD = "version";

    /**
     * Canonical constructor performing null-validation.
     */
    public ApiInfoConfig {

        Objects.requireNonNull(title, "title");
        Objects.requireNonNull(description, "description");
        Objects.requireNonNull(version, VERSION_FIELD);
        Objects.requireNonNull(contact, "contact");
        Objects.requireNonNull(license, "license");
        Objects.requireNonNull(metadata, "metadata");
    }

    /**
     * Returns the singleton baseline config used when no
     * {@code @ApiInfo} annotation is present.
     *
     * @return the inert default config.
     */
    public static ApiInfoConfig disabled() {

        return DISABLED;
    }

    /**
     * Contact sub-block.
     *
     * @param  name  contact name.
     * @param  email contact email.
     * @param  url   contact URL.
     * @author       Malcolm Rozé
     * @since        0.9.0
     */
    public record Contact(String name, String email, String url) {

        /** Empty contact block. */
        public static final Contact EMPTY = new Contact("", "", "");

        /**
         * Canonical constructor performing null-validation.
         */
        public Contact {

            Objects.requireNonNull(name, NAME_FIELD);
            Objects.requireNonNull(email, "email");
            Objects.requireNonNull(url, URL_FIELD);
        }

        /**
         * Returns {@code true} when every field is empty.
         *
         * @return whether the block carries no content.
         */
        public boolean isEmpty() {

            return name.isEmpty() && email.isEmpty() && url.isEmpty();
        }
    }

    /**
     * License sub-block.
     *
     * @param  name SPDX license name.
     * @param  url  license URL.
     * @author      Malcolm Rozé
     * @since       0.9.0
     */
    public record License(String name, String url) {

        /** Empty license block. */
        public static final License EMPTY = new License("", "");

        /**
         * Canonical constructor performing null-validation.
         */
        public License {

            Objects.requireNonNull(name, NAME_FIELD);
            Objects.requireNonNull(url, URL_FIELD);
        }

        /**
         * Returns {@code true} when every field is empty.
         *
         * @return whether the block carries no content.
         */
        public boolean isEmpty() {

            return name.isEmpty() && url.isEmpty();
        }
    }

    /**
     * Application-server / terms-of-service / media-type-vendor /
     * versioning-strategy sub-block. Bundled so the parent record
     * stays under the 7-component cap.
     *
     * @param  servers            public-facing server URLs.
     * @param  termsOfService     spec {@code info.termsOfService}.
     * @param  mediaTypeVendor    vendor token embedded in vendor
     *                            media types (default
     *                            {@code "application"}).
     * @param  versioningStrategy the application-wide versioning
     *                            strategy name (one of {@code URL},
     *                            {@code HEADER}, {@code MEDIA_TYPE},
     *                            {@code PARAM}); default {@code URL}.
     * @author                    Malcolm Rozé
     * @since                     0.9.0
     */
    public record Metadata(
        List<String> servers, String termsOfService, String mediaTypeVendor, String versioningStrategy) {

        /** Default vendor token for the {@code MEDIA_TYPE} strategy media types. */
        public static final String DEFAULT_MEDIA_TYPE_VENDOR = "application";

        /** {@code @ApiInfo.versioning = URL} enum-name constant (the default). */
        public static final String STRATEGY_URL = "URL";

        /** {@code @ApiInfo.versioning = HEADER} enum-name constant. */
        public static final String STRATEGY_HEADER = "HEADER";

        /** {@code @ApiInfo.versioning = MEDIA_TYPE} enum-name constant. */
        public static final String STRATEGY_MEDIA_TYPE = "MEDIA_TYPE";

        /** {@code @ApiInfo.versioning = PARAM} enum-name constant. */
        public static final String STRATEGY_PARAM = "PARAM";

        /** Versioning request header name (de-facto convention, not an IETF standard). */
        public static final String VERSION_HEADER = "X-API-Version";

        /** Versioning query-parameter name used by the {@code PARAM} strategy. */
        public static final String VERSION_QUERY_PARAM = VERSION_FIELD;

        /** Empty metadata block (vendor and strategy default to the documented values). */
        public static final Metadata EMPTY = new Metadata(List.of(), "", DEFAULT_MEDIA_TYPE_VENDOR, STRATEGY_URL);

        /**
         * Canonical constructor defensively-copying the list
         * component and normalising the vendor token and strategy
         * name to their documented defaults when empty.
         */
        public Metadata {

            Objects.requireNonNull(servers, "servers");
            Objects.requireNonNull(termsOfService, "termsOfService");
            Objects.requireNonNull(mediaTypeVendor, "mediaTypeVendor");
            Objects.requireNonNull(versioningStrategy, "versioningStrategy");
            servers = List.copyOf(servers);

            if (mediaTypeVendor.isEmpty()) {

                mediaTypeVendor = DEFAULT_MEDIA_TYPE_VENDOR;
            }

            if (versioningStrategy.isEmpty()) {

                versioningStrategy = STRATEGY_URL;
            }
        }

        /**
         * Renders the vendor media type parameter that Spring's
         * native media-type-parameter versioning negotiates on
         * (for example {@code application/vnd.acme+json} for vendor
         * {@code acme}). The version travels as a {@code version}
         * parameter on this base type, not baked into the subtype.
         *
         * @return the vendor base media type.
         */
        public String vendorMediaType() {

            return "application/vnd." + mediaTypeVendor + "+json";
        }
    }
}
