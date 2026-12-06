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
 * The types a generated GraphQL functional suite references.
 *
 * <p>
 * Kept apart from {@link SpringTestClassNames} so the GraphQL suites'
 * mixins and tester types are found in one place, and so a package move of
 * either is one edit.
 * </p>
 *
 * {@snippet :
 *
 * typeBuilder.addSuperinterface(GraphQlTestClassNames.FT_GRAPHQL_READ_TEST);
 * }
 *
 * @author Malcolm Rozé
 * @see    SpringTestClassNames
 * @since  0.9.0
 */
final class GraphQlTestClassNames {

    /** The GraphQL functional-test package. */
    static final String FT_GRAPHQL_PKG = SpringTestClassNames.FT_BASE_PKG + ".graphql";

    /** The Spring for GraphQL tester package. */
    static final String GRAPHQL_TESTER_PKG = "org.springframework.graphql.test.tester";

    /** The hand-written GraphQL read suite a generated suite mixes in. */
    static final ClassName FT_GRAPHQL_READ_TEST = ClassName.get(FT_GRAPHQL_PKG, "FTGraphQlReadTest");

    /** The GraphQL filter suite a filterable GraphQL surface must satisfy. */
    static final ClassName FT_GRAPHQL_FILTER_TEST = ClassName.get(FT_GRAPHQL_PKG, "FTGraphQlFilterTest");

    /** The GraphQL count suite a GraphQL surface publishing a count must satisfy. */
    static final ClassName FT_GRAPHQL_COUNT_TEST = ClassName.get(FT_GRAPHQL_PKG, "FTGraphQlCountTest");

    /** The GraphQL create and update round-trip suite a GraphQL surface with mutations must satisfy. */
    static final ClassName FT_GRAPHQL_WRITE_TEST = ClassName.get(FT_GRAPHQL_PKG, "FTGraphQlWriteTest");

    /** Registers the HTTP GraphQL tester a generated suite injects. */
    static final ClassName AUTO_CONFIGURE_GRAPHQL_TESTER
        = ClassName.get("org.springframework.boot.graphql.test.autoconfigure.tester", "AutoConfigureHttpGraphQlTester");

    /** The tester type the harness accessor returns. */
    static final ClassName GRAPHQL_TESTER = ClassName.get(GRAPHQL_TESTER_PKG, "GraphQlTester");

    /** The concrete tester the auto-configuration registers, and the field's declared type. */
    static final ClassName HTTP_GRAPHQL_TESTER = ClassName.get(GRAPHQL_TESTER_PKG, "HttpGraphQlTester");

    /** Framework {@code FTGraphQlUpdateTest}. */
    static final ClassName FT_GRAPHQL_UPDATE_TEST = ClassName.get(FT_GRAPHQL_PKG, "FTGraphQlUpdateTest");

    /** Framework {@code FTGraphQlFilterStartsWithTest}. */
    static final ClassName FT_GRAPHQL_STARTS_WITH_TEST = ClassName.get(FT_GRAPHQL_PKG, "FTGraphQlFilterStartsWithTest");

    /** Framework {@code FTGraphQlFilterInTest}. */
    static final ClassName FT_GRAPHQL_FILTER_IN_TEST = ClassName.get(FT_GRAPHQL_PKG, "FTGraphQlFilterInTest");

    /** Framework {@code FTGraphQlFilterCaseInsensitiveTest}. */
    static final ClassName FT_GRAPHQL_INSENSITIVE_TEST
        = ClassName.get(FT_GRAPHQL_PKG, "FTGraphQlFilterCaseInsensitiveTest");

    /** Framework {@code FTGraphQlFilterNeqTest}. */
    static final ClassName FT_GRAPHQL_FILTER_NEQ_TEST = ClassName.get(FT_GRAPHQL_PKG, "FTGraphQlFilterNeqTest");

    private GraphQlTestClassNames() {

        // Not instantiable
    }
}
