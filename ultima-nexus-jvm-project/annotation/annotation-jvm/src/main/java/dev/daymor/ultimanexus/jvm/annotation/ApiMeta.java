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
 * Per-entity OpenAPI metadata. Opt-in: every attribute has a
 * sensible default, and the framework emits a complete OpenAPI 3.1
 * spec for every entity carrying {@link GenerateStack} or sitting
 * inside a {@link GenerateApplication} container even when this
 * annotation is absent. Use this annotation to override what the
 * generator would otherwise derive from the entity name, Javadoc,
 * and CRUD operation set.
 *
 * <p>
 * The annotation is retained in the class file only; values are read by
 * the annotation processor and emitted as Swagger Core
 * ({@code io.swagger.v3.oas.annotations.*}) annotations on the
 * generated controller, so {@code springdoc-openapi} produces a
 * drift-free spec at runtime on {@code /v3/api-docs}.
 * </p>
 *
 * {@snippet :
 * @GenerateStack
 * @ApiMeta(
 *     summary = "Manages companies",
 *     description = "A company groups departments, tags, and the people who work for them.",
 *     tags = {
 *         "Tenancy"
 *     },
 *     idempotent = true,
 *     deprecated = true,
 *     deprecatedSince = "2026-04-01",
 *     sunsetAt = "2026-12-31",
 *     replacedBy = "https://api.example.com/v2/companies")
 * public record Company(@Nullable UUID id, String name) {}
 * }
 *
 * @author Malcolm Rozé
 * @see    ApiInfo
 * @see    VersionStrategy
 * @since  0.9.0
 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.CLASS)
public @interface ApiMeta {

    /**
     * Operation summary. When empty, the generator falls back to
     * the first sentence of the entity's class Javadoc.
     *
     * @return the summary, or empty for auto-derived
     */
    String summary() default "";

    /**
     * Operation description. When empty, the generator falls back
     * to the body of the entity's class Javadoc.
     *
     * @return the description, or empty for auto-derived
     */
    String description() default "";

    /**
     * OpenAPI tag list. When empty, the generator emits a single
     * tag using the entity's simple name.
     *
     * @return the tag names, or empty for the default
     */
    String[] tags() default {};

    /**
     * API version this entity's operations belong to. {@code 1}
     * keeps the operations unversioned; {@code 2}+ stamps a
     * {@code @RequestMapping(version = "N")} on the generated
     * controller so Spring's native API-version resolver routes
     * the request to it.
     *
     * <p>
     * The framework versions the whole application with a single,
     * application-wide strategy declared on
     * {@link ApiInfo#versioning()} (the default is
     * {@link VersionStrategy#URL}). This member only selects which
     * version a given entity belongs to; how the version is carried
     * on the wire — path segment, header, query parameter, or
     * vendor media type — is decided once for the application, not
     * per entity.
     * </p>
     *
     * @return the version (default 1)
     */
    int version() default 1;

    /**
     * Whether every operation on this entity is marked deprecated
     * in the spec.
     *
     * <p>
     * Setting this to {@code true} surfaces the operation in
     * Swagger UI with a strike-through label and lets clients
     * inspect {@code deprecated: true} on the spec entry.
     * </p>
     *
     * @return {@code true} to mark the operation as deprecated
     */
    boolean deprecated() default false;

    /**
     * ISO-8601 date the operation became deprecated. Drives the
     * RFC 9745 {@code Deprecation} response header and a matching
     * {@code @Header} entry in the spec.
     *
     * @return the deprecation date, or empty when unset
     */
    String deprecatedSince() default "";

    /**
     * ISO-8601 date the operation will be removed. Drives the
     * RFC 8594 {@code Sunset} response header. MUST be greater
     * than or equal to {@link #deprecatedSince()} when both are
     * set — the processor rejects values that violate this
     * ordering with a compile-time error.
     *
     * @return the sunset date, or empty when unset
     */
    String sunsetAt() default "";

    /**
     * URL of the successor version. Drives the {@code Link}
     * response header with {@code rel="successor-version"} per
     * RFC 8288.
     *
     * @return the successor URL, or empty when unset
     */
    String replacedBy() default "";

    /**
     * Whether write operations document an
     * {@code Idempotency-Key} request header (per
     * {@code draft-ietf-httpapi-idempotency-key-header-08}).
     *
     * <p>
     * Enabling this flag adds the header to the spec; server-side
     * deduplication is the application's responsibility — the
     * framework does not implement it.
     * </p>
     *
     * @return {@code true} to document idempotency
     */
    boolean idempotent() default false;

    /**
     * Explicit {@code produces} media types emitted on the
     * generated controller's {@code @RequestMapping}. When empty,
     * the framework leaves Spring MVC's runtime content-negotiation
     * defaults in place ({@code application/json} from Jackson,
     * {@code application/hal+json} when HATEOAS is enabled).
     *
     * <p>
     * This is independent of API versioning: when the application
     * uses {@link VersionStrategy#MEDIA_TYPE} versioning, Spring's
     * native resolver negotiates the version inside the
     * {@code Accept} header parameter — it does not require an
     * entity-specific {@code produces} override here.
     * </p>
     *
     * @return the produces media types, or empty for the defaults
     */
    String[] produces() default {};

    /**
     * Explicit {@code consumes} media types. When non-empty,
     * these are emitted PER-METHOD on every generated write
     * handler ({@code POST} / {@code PUT} / {@code PATCH} /
     * {@code DELETE} that accepts a request body) as a
     * {@code @PostMapping(consumes={...})} /
     * {@code @PutMapping(consumes={...})} /
     * {@code @PatchMapping(consumes={...})} /
     * {@code @DeleteMapping(consumes={...})} attribute. Read
     * methods (GET / count / aggregate) are unaffected — the
     * framework deliberately does NOT emit {@code consumes=} at
     * the controller-class level, since Spring MVC's
     * {@code @RequestMapping(consumes=...)} at class level would
     * otherwise reject every GET request without a matching
     * {@code Content-Type} with {@code 415 Unsupported Media
     * Type}. When empty, the parent interface's
     * {@code application/json} default stays in effect on every
     * write method.
     *
     * @return the consumes media types, or empty for the default
     */
    String[] consumes() default {};
}
