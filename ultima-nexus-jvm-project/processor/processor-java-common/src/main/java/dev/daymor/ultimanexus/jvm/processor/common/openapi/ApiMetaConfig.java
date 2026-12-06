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

import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * Per-entity OpenAPI metadata resolved from the
 * {@code @ApiMeta} annotation. Components are vendor-neutral
 * strings — the Spring-specific emitter maps them onto
 * {@code @Operation} / {@code @Parameter} / {@code @Header}
 * annotations.
 *
 * <p>
 * Returned by {@link ApiMetaResolver#resolve}; consumed by
 * {@code ControllerOpenApiWeave} to decorate every generated
 * controller method. {@link #disabled()} represents the
 * zero-annotation baseline — every emission path falls back to the
 * generator's auto-derived defaults (entity simple name, operation
 * method name, empty description).
 * </p>
 *
 * <p>
 * Collection components are defensively copied in the canonical
 * constructor; iteration order is preserved so generated
 * annotation arrays are deterministic across builds.
 * </p>
 *
 * @param  enabled      {@code true} when {@code @ApiMeta} was
 *                      present on the source entity.
 * @param  summary      operation-summary override, or empty for
 *                      auto-derived.
 * @param  description  operation-description override, or empty.
 * @param  tags         override for the controller-level
 *                      {@code @Tag} list; empty falls back to
 *                      the entity simple name.
 * @param  versioning   the resolved versioning block.
 * @param  deprecation  the resolved deprecation block.
 * @param  contentTypes explicit produces / consumes overrides.
 * @author              Malcolm Rozé
 * @see                 ApiMetaResolver
 * @see                 dev.daymor.ultimanexus.jvm.annotation.ApiMeta
 * @since               0.9.0
 */
public record ApiMetaConfig(
    boolean enabled, String summary, String description, Set<String> tags, Versioning versioning,
    Deprecation deprecation, ContentTypes contentTypes) {

    /** Default config returned when {@code @ApiMeta} is absent. */
    public static final ApiMetaConfig DISABLED
        = new ApiMetaConfig(false, "", "", Set.of(), Versioning.DEFAULT, Deprecation.NONE, ContentTypes.DEFAULTS);

    /**
     * Canonical constructor validating and defensively-copying
     * collection components.
     */
    public ApiMetaConfig {

        Objects.requireNonNull(summary, "summary");
        Objects.requireNonNull(description, "description");
        Objects.requireNonNull(tags, "tags");
        Objects.requireNonNull(versioning, "versioning");
        Objects.requireNonNull(deprecation, "deprecation");
        Objects.requireNonNull(contentTypes, "contentTypes");
        tags = Collections.unmodifiableSet(new LinkedHashSet<>(tags));
    }

    /**
     * Returns the singleton baseline config used when no
     * {@code @ApiMeta} annotation is present on the source entity.
     *
     * @return the inert default config.
     */
    public static ApiMetaConfig disabled() {

        return DISABLED;
    }

    /**
     * Returns {@code true} when the operation should document an
     * {@code Idempotency-Key} request header.
     *
     * @return the idempotent flag.
     */
    public boolean idempotent() {

        return versioning.idempotent();
    }

    /**
     * Versioning sub-block: the API version this entity belongs to
     * and the idempotency-key opt-in. How the version is carried on
     * the wire is an application-wide decision resolved from
     * {@code @ApiInfo.versioning()} — see
     * {@link ApiInfoConfig.Metadata#versioningStrategy()} — not a
     * per-entity one.
     *
     * @param  version    the API version (1-based; default 1).
     *                    Version 1 keeps the unversioned controller
     *                    shape; 2+ stamps
     *                    {@code @RequestMapping(version="N")}.
     * @param  idempotent {@code true} when write operations
     *                    document the {@code Idempotency-Key}
     *                    header.
     * @author            Malcolm Rozé
     * @since             0.9.0
     */
    public record Versioning(int version, boolean idempotent) {

        /** Default versioning block. */
        public static final Versioning DEFAULT = new Versioning(1, false);

        /**
         * Returns {@code true} when the entity opts in to a
         * non-baseline API version (2 or higher), so the generated
         * controller carries a {@code @RequestMapping(version="N")}.
         *
         * @return whether the version is greater than 1.
         */
        public boolean isVersioned() {

            return version > 1;
        }
    }

    /**
     * Deprecation sub-block driving the RFC 9745 {@code Deprecation}
     * and RFC 8594 {@code Sunset} / RFC 8288 {@code Link} response
     * headers.
     *
     * @param  deprecated      {@code true} when every operation on
     *                         the entity is marked deprecated in
     *                         the spec.
     * @param  deprecatedSince ISO-8601 deprecation date, or empty.
     * @param  sunsetAt        ISO-8601 sunset date, or empty.
     * @param  replacedBy      successor-version URL, or empty.
     * @author                 Malcolm Rozé
     * @since                  0.9.0
     */
    public record Deprecation(boolean deprecated, String deprecatedSince, String sunsetAt, String replacedBy) {

        /** Inert deprecation block. */
        public static final Deprecation NONE = new Deprecation(false, "", "", "");

        /**
         * Canonical constructor performing null-validation on every
         * string component.
         */
        public Deprecation {

            Objects.requireNonNull(deprecatedSince, "deprecatedSince");
            Objects.requireNonNull(sunsetAt, "sunsetAt");
            Objects.requireNonNull(replacedBy, "replacedBy");
        }
    }

    /**
     * Content-type override sub-block. Empty lists mean the
     * generator falls back to its built-in defaults
     * ({@code application/json} plus {@code application/hal+json}
     * when HATEOAS is on).
     *
     * @param  produces explicit produces media types in spec
     *                  order, or empty for the defaults.
     * @param  consumes explicit consumes media types in spec
     *                  order, or empty for the default.
     * @author          Malcolm Rozé
     * @since           0.9.0
     */
    public record ContentTypes(List<String> produces, List<String> consumes) {

        /** Empty-list defaults — let the generator pick. */
        public static final ContentTypes DEFAULTS = new ContentTypes(List.of(), List.of());

        /**
         * Canonical constructor defensively-copying the list
         * components.
         */
        public ContentTypes {

            Objects.requireNonNull(produces, "produces");
            Objects.requireNonNull(consumes, "consumes");
            produces = List.copyOf(produces);
            consumes = List.copyOf(consumes);
        }
    }
}
