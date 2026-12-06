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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.webflux.rest;

import java.util.function.Predicate;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.application.contract.readable.VersionSnapshot;

/**
 * The conditional-request hook the reactive writes that test the stored row (PATCH and DELETE) share.
 *
 * <p>
 * One declaration, so a controller that exposes both verbs inherits a single {@link #buildPrecondition} and cannot
 * evaluate {@code If-Match} / {@code If-Unmodified-Since} differently for the two. The generated controller of a
 * versioned or auditable entity overrides it with the RFC 9110 section 13.2.2 evaluation order: {@code If-Match}
 * decides when present, and {@code If-Unmodified-Since} is ignored once the request carries {@code If-Match}.
 * </p>
 *
 * {@snippet :
 *
 * Predicate<VersionSnapshot> precondition = controller.buildPrecondition("\"3\"", null);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public interface ReactiveConditionalWrite extends ReactiveRequestScope {

    /**
     * Builds the conditional-request precondition from the inbound {@code If-Match} / {@code If-Unmodified-Since}
     * headers.
     *
     * <p>
     * The default returns an always-{@code true} predicate. Controllers for entities that want RFC 9110 conditional
     * writes override it to compare the loaded entity's validators against the supplied bounds.
     * </p>
     *
     * @param  ifMatch           The raw {@code If-Match} header, or {@code null} when absent.
     * @param  ifUnmodifiedSince The raw {@code If-Unmodified-Since} header, or {@code null} when absent.
     * @return                   A predicate evaluated against the loaded entity's freshness coordinates.
     */
    default Predicate<VersionSnapshot> buildPrecondition(
        @Nullable final String ifMatch, @Nullable final String ifUnmodifiedSince) {

        return snapshot -> true;
    }
}
