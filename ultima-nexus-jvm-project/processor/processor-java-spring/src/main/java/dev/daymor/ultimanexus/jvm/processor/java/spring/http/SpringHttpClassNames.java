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

package dev.daymor.ultimanexus.jvm.processor.java.spring.http;

import com.squareup.javapoet.ClassName;

import dev.daymor.ultimanexus.jvm.processor.common.internal.Internal;

/**
 * Centralised {@link ClassName} constants for the framework's
 * vendor-neutral HTTP-client types emitted into generated code.
 *
 * <p>
 * Mirrors the {@code SpringEventClassNames} convention: the HTTP output
 * adapter generator references these constants rather than inlining
 * {@code ClassName.get(package, name)} string pairs.
 * </p>
 *
 * {@snippet :
 * FieldSpec.builder(SpringHttpClassNames.HTTP_CLIENT_PORT, "httpClient").build();
 * }
 *
 * @author Malcolm Rozé
 * @see    "dev.daymor.ultimanexus.jvm.application.contract.http.HttpClientPort"
 * @since  0.9.0
 */
@Internal
@SuppressWarnings("PMD.DataClass")
public final class SpringHttpClassNames {

    /** {@code HttpClientPort} — the outbound HTTP send seam injected into the adapter. */
    public static final ClassName HTTP_CLIENT_PORT = ClassName.get(Packages.CONTRACT_HTTP, "HttpClientPort");

    /** {@code HttpRequest} — the vendor-neutral outbound request carrier. */
    public static final ClassName HTTP_REQUEST = ClassName.get(Packages.CONTRACT_HTTP, "HttpRequest");

    /** {@code HttpMethod} — the vendor-neutral request-method enum. */
    public static final ClassName HTTP_METHOD = ClassName.get(Packages.CONTRACT_HTTP, "HttpMethod");

    /** {@code AfterCommitRunner} — defers a store-keeping HTTP call to after the write commits. */
    public static final ClassName AFTER_COMMIT_RUNNER = ClassName.get(Packages.CONTRACT_HTTP, "AfterCommitRunner");

    private SpringHttpClassNames() {

        // Not instantiable
    }

    /**
     * Package-name constants used by the outer class fields. Nested to
     * mirror the {@code SpringEventClassNames.Packages} convention.
     *
     * @author Malcolm Rozé
     * @since  0.9.0
     */
    static final class Packages {

        /** Application-layer HTTP contract package. */
        static final String CONTRACT_HTTP = "dev.daymor.ultimanexus.jvm.application.contract.http";

        private Packages() {

            // Not instantiable
        }
    }
}
