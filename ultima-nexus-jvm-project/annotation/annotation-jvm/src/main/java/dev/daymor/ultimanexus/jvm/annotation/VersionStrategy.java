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

/**
 * Application-wide API-versioning strategy, declared once on
 * {@link ApiInfo#versioning()}. Selects how the per-entity API
 * version ({@link ApiMeta#version()}) is carried on the wire; the
 * framework configures Spring's native API-version resolver from it.
 *
 * <p>
 * {@code URL} (the default) embeds the version segment in the request
 * path (for example {@code /v2/companies}). It is the most
 * cache-friendly and CDN-friendly choice and is recommended for
 * public APIs.
 * </p>
 *
 * <p>
 * {@code HEADER} uses an {@code X-API-Version} request header. The
 * URL stays stable across versions which suits internal APIs and
 * service-to-service traffic. Note that {@code X-API-Version} is a
 * de-facto convention, not an IETF standard.
 * </p>
 *
 * <p>
 * {@code MEDIA_TYPE} expresses the version inside the
 * {@code Accept} / {@code Content-Type} header as a vendor media
 * type parameter (for example
 * {@code application/vnd.acme+json;version=2}). The vendor token
 * defaults to {@code application} and is configurable via
 * {@link ApiInfo#mediaTypeVendor()}.
 * </p>
 *
 * <p>
 * {@code PARAM} reads the version from a query-string parameter
 * (for example {@code ?version=2}). It is convenient for browser
 * exploration but interacts poorly with HTTP caches.
 * </p>
 *
 * {@snippet :
 * @ApiInfo(versioning = VersionStrategy.URL)
 * @GenerateApplication
 * public final class AcmeApp {}
 * }
 *
 * @author Malcolm Rozé
 * @see    ApiInfo
 * @see    ApiMeta
 * @since  0.9.0
 */
public enum VersionStrategy {

    /** Path-segment versioning ({@code /v{N}/...}). The default. */
    URL,

    /** Request-header versioning ({@code X-API-Version: N}). */
    HEADER,

    /** Vendor media-type versioning ({@code application/vnd.<vendor>.v{N}+json}). */
    MEDIA_TYPE,

    /** Query-parameter versioning ({@code ?version=N}). */
    PARAM
}
