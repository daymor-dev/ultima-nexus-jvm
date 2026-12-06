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
 * Generates a type-safe HTTP client for an entity's generated REST API.
 *
 * <p>
 * The framework already knows every endpoint, request body, and response body
 * it generates for a {@link GenerateStack} entity — that is how it emits the
 * controllers. {@code @GenerateClient} turns that same internal model into a
 * typed {@code {Entity}Client}: one method per generated endpoint (create, read,
 * update, patch, delete, list-with-filter, and the entity's business actions and
 * state-machine transitions), each taking and returning the entity's generated
 * request and response DTOs. A consumer calls the API without hand-writing HTTP
 * plumbing or drifting from the contract, and a change to the entity regenerates
 * the client in lock-step.
 * </p>
 *
 * <p>
 * The generated client depends only on the vendor-neutral
 * {@code ClientTransport} — never on Spring or any HTTP library — so the same
 * client runs against the {@code RestClient} transport inside a fullstack
 * application (the monorepo case) and against the JDK {@code HttpClient}
 * transport in a standalone consumer pointed at a remote backend (the multi-repo
 * case). {@link #service()} is a <em>logical</em> name, not a URL: the base URL
 * for that service is configured at runtime under
 * {@code ultima-nexus.client.services.<service>.base-url}, so the same generated
 * client targets a different host per environment. Generating a client is
 * independent of generating the server — an entity may generate both, or a
 * downstream module may generate only the client against an entity it consumes.
 * </p>
 *
 * {@snippet :
 * // Generates CompanyClient calling the "companies" service at its configured base URL
 * @GenerateStack
 * @GenerateClient(service = "companies")
 * public record Company(@Nullable UUID id, @Nullable String name) {}
 * }
 *
 * @author Malcolm Rozé
 * @see    GenerateStack
 * @since  0.9.0
 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.CLASS)
public @interface GenerateClient {

    /**
     * The logical service name resolved to a base URL at runtime from
     * {@code ultima-nexus.client.services.<service>.base-url}.
     *
     * @return the logical service name.
     */
    String service();

    /**
     * The base path the client's request paths are appended to, overriding the
     * entity's derived REST path. Defaults to the empty string, which uses the
     * same resource path the generated controller is mapped at (for example
     * {@code /companies} for {@code Company}).
     *
     * @return the base path override, or the empty string to use the derived
     *         REST path.
     */
    String basePath() default "";

    /**
     * Whether the multiplatform (Kotlin) client also gets, beside every list operation, a {@code <name>Page} twin
     * that returns the page together with the total number of matching rows.
     *
     * <p>
     * The list operation itself keeps returning the bare list. The twin sends {@code total=true}, the opt-in that
     * makes the server run a count query, so a screen that needs "N of M" or an infinite-scroll end marker asks
     * for it and every other caller keeps paying for the page alone. Defaults to {@code false}, which leaves the
     * generated client unchanged.
     * </p>
     *
     * {@snippet :
     * @GenerateStack
     * @GenerateClient(service = "library", pages = true)
     * public record Track(@Nullable UUID id, String title) {}
     *
     * // Kotlin: val page = client.findAllPage(size = 50); page.content, page.totalElements
     * }
     *
     * @return {@code true} to also generate the page twins of the list operations.
     * @since  0.9.0
     */
    boolean pages() default false;
}
