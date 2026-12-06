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

/**
 * Cross-cutting Spring Web utilities for partial-update HTTP
 * payloads.
 *
 * <p>
 * This package contains the building blocks the framework's PATCH
 * controllers compose to honour content-type-driven dispatch
 * across the three supported wire formats: partial-DTO under
 * {@code application/json}, RFC 7396 JSON Merge Patch under
 * {@code application/merge-patch+json}, and RFC 6902 JSON Patch
 * under {@code application/json-patch+json}.
 * </p>
 *
 * <p>
 * The pieces are intentionally serializer-agnostic — they consume
 * and produce framework-defined records from the
 * {@code application-contract-patch} module — and depend only on
 * {@code spring-core} / {@code spring-web} for HTTP primitives.
 * Bean wiring (Jackson- or DSL-JSON-backed deserializers, default
 * properties binding) lives in the companion
 * {@code configuration-spring-patch} auto-configuration module.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.infrastructure.spring.web.patch;

import org.jspecify.annotations.NullMarked;
