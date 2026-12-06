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

package dev.daymor.ultimanexus.jvm.processor.java.spring.test.functional;

import com.squareup.javapoet.ClassName;

import dev.daymor.ultimanexus.jvm.processor.java.spring.test.SpringTestClassNames;

/**
 * Class names of the functional-test mixin and fixtures that prove an entity's
 * reactive outbound HTTP calls against a real downstream service.
 *
 * {@snippet :
 * interfaces.add(DownstreamTestClassNames.FT_HTTP_DOWNSTREAM_TEST);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class DownstreamTestClassNames {

    /** Framework {@code FTHttpDownstreamTest}. */
    static final ClassName FT_HTTP_DOWNSTREAM_TEST
        = ClassName.get(SpringTestClassNames.FT_HTTP_PKG, "FTHttpDownstreamTest");

    /** Framework {@code HttpDownstreamTestConfig}, which resolves every service to the downstream. */
    static final ClassName HTTP_DOWNSTREAM_TEST_CONFIG
        = ClassName.get(SpringTestClassNames.FT_HTTP_PKG, "HttpDownstreamTestConfig");

    /** Framework {@code HttpDownstream}, the running downstream service. */
    static final ClassName HTTP_DOWNSTREAM = ClassName.get(SpringTestClassNames.FT_HTTP_PKG, "HttpDownstream");

    private DownstreamTestClassNames() {

        // Not instantiable
    }
}
