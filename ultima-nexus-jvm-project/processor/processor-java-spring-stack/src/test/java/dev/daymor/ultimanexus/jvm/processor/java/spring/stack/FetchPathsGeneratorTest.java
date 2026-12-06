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

package dev.daymor.ultimanexus.jvm.processor.java.spring.stack;

import java.util.List;
import java.util.Set;

import com.squareup.javapoet.ClassName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.querying.QueryConfig;
import dev.daymor.ultimanexus.jvm.processor.common.querying.QueryableProperty;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link FetchPathsGenerator} verifying the
 * {@code {Entity}FetchPaths} utility-class emission shape.
 *
 * <p>
 * Constants are emitted for collection-attribute properties (e.g.
 * {@code @ManyToMany} or {@code @ElementCollection}) and for the
 * first segment of every dotted scalar path that does NOT belong to
 * a collection (singular {@code @ManyToOne} relationships, embedded
 * components). The constant name is the SCREAMING_SNAKE form of
 * the property name; the value is the dotted path itself, suitable
 * for direct use as a {@code @EntityGraph} attribute path.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class FetchPathsGeneratorTest {

    /** Sample package the entity lives in. */
    private static final String PACKAGE = "com.example.company";

    /** Sample entity simple name. */
    private static final String ENTITY = "Company";

    /** Canonical processor name. */
    private static final String PROCESSOR_NAME = "test.Processor";

    /** Sample tag-attribute name reused across tests. */
    private static final String TAGS = "tags";

    /** Generated utility-class declaration shared across positive assertions. */
    private static final String COMPANY_FETCH_PATHS_CLASS = "public final class CompanyFetchPaths";

    @Test
    void shouldThrowWhenConfigDisabled() {

        final FetchPathsGenerator gen = new FetchPathsGenerator(QueryConfig.disabled(), PROCESSOR_NAME);

        assertThatThrownBy(gen::generate).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void shouldEmitFinalUtilityClassWithPrivateConstructor() {

        final QueryableProperty tags = collection(TAGS);
        final QueryConfig config = QueryConfig.of(PACKAGE, ENTITY, List.of(tags));

        final String code = new FetchPathsGenerator(config, PROCESSOR_NAME).generate().toString();

        assertThat(code).contains(COMPANY_FETCH_PATHS_CLASS);
        assertThat(code).contains("// Not instantiable");
        assertThat(code).contains("@Generated(\"" + PROCESSOR_NAME + "\")");
    }

    @Test
    void shouldEmitConstantForCollectionAttribute() {

        final QueryableProperty tags = collection(TAGS);
        final QueryConfig config = QueryConfig.of(PACKAGE, ENTITY, List.of(tags));

        final String code = new FetchPathsGenerator(config, PROCESSOR_NAME).generate().toString();

        assertThat(code).contains("public static final String TAGS = \"tags\";");
    }

    @Test
    void shouldEmitConstantForSingularRelationshipFirstSegment() {

        final QueryableProperty companyName
            = new QueryableProperty("company.name", ClassName.get(String.class), false, Set.of("EQ"));
        final QueryConfig config = QueryConfig.of(PACKAGE, "Department", List.of(companyName));

        final String code = new FetchPathsGenerator(config, PROCESSOR_NAME).generate().toString();

        assertThat(code).contains("public static final String COMPANY = \"company\";");
    }

    @Test
    void shouldNotEmitConstantWhenFirstSegmentIsCollectionAttribute() {

        final QueryableProperty depsAttr = collection("departments");
        final QueryableProperty depsName = new QueryableProperty("departments.name", ClassName.get(String.class), false,
            Set.of("EQ"), QueryableProperty.ShapeKind.COLLECTION_ELEMENT);
        final QueryConfig config = QueryConfig.of(PACKAGE, ENTITY, List.of(depsAttr, depsName));

        final String code = new FetchPathsGenerator(config, PROCESSOR_NAME).generate().toString();

        assertThat(code).contains("public static final String DEPARTMENTS = \"departments\";");
        assertThat(code).doesNotContain("DEPARTMENTS_NAME");
    }

    @Test
    void shouldDeduplicateFirstSegmentAcrossMultipleDottedPaths() {

        final QueryableProperty street
            = new QueryableProperty("address.street", ClassName.get(String.class), false, Set.of("EQ"));
        final QueryableProperty city
            = new QueryableProperty("address.city", ClassName.get(String.class), false, Set.of("EQ"));
        final QueryConfig config = QueryConfig.of(PACKAGE, ENTITY, List.of(street, city));

        final String code = new FetchPathsGenerator(config, PROCESSOR_NAME).generate().toString();

        assertThat(code).containsOnlyOnce("public static final String ADDRESS");
    }

    @Test
    void shouldEmitNothingWhenAllPropertiesAreScalarLeaves() {

        final QueryableProperty name = new QueryableProperty("name", ClassName.get(String.class), false, Set.of("EQ"));
        final QueryConfig config = QueryConfig.of(PACKAGE, ENTITY, List.of(name));

        final String code = new FetchPathsGenerator(config, PROCESSOR_NAME).generate().toString();

        assertThat(code).contains(COMPANY_FETCH_PATHS_CLASS);
        assertThat(code).doesNotContain("public static final String");
    }

    private static QueryableProperty collection(final String name) {

        return new QueryableProperty(name, ClassName.get(String.class), false, Set.of("IS_EMPTY"),
            QueryableProperty.ShapeKind.COLLECTION_ATTRIBUTE);
    }
}
