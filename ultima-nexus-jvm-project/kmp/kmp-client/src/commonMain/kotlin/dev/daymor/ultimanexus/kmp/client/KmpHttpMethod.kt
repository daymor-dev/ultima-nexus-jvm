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

package dev.daymor.ultimanexus.kmp.client

/**
 * The HTTP methods a generated multiplatform client uses.
 *
 * Mirrors the JVM `ClientMethod` so both generated clients name the same verbs. Kept as the framework's own enum rather
 * than the engine's, so the generated source does not depend on which HTTP library a consumer's transport happens to
 * use.
 *
 * ```kotlin
 * val request = KmpClientRequest(KmpHttpMethod.GET, "companies", "/companies")
 * ```
 */
public enum class KmpHttpMethod {

    /** Reads a resource. */
    GET,

    /** Reads a resource's headers only, used for existence checks. */
    HEAD,

    /** Creates a resource. */
    POST,

    /** Replaces a resource. */
    PUT,

    /** Partially updates a resource. */
    PATCH,

    /** Removes a resource. */
    DELETE,
}
