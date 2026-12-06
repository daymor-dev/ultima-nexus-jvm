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
 * Unit tests for {@link EntityPathsGenerator} verifying the
 * {@code {Entity}Paths} utility-class emission shape — scalar leaf
 * constants, collection-attribute relation constants, and
 * embeddable chaining-node constants synthesised from dotted
 * scalar paths.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class EntityPathsGeneratorTest {

    /** Sample package the entity lives in. */
    private static final String PACKAGE = "com.example.company";

    /** Sample entity simple name. */
    private static final String ENTITY = "Company";

    /** Canonical processor name. */
    private static final String PROCESSOR_NAME = "test.Processor";

    /** Sample {@code STARTS_WITH} operator label reused across tests. */
    private static final String STARTS_WITH = "STARTS_WITH";

    /** Sample dotted-path embeddable leaf reused across tests. */
    private static final String ADDRESS_CITY_PATH = "address.city";

    /** Sample {@code IS_EMPTY} operator label reused across tests. */
    private static final String IS_EMPTY = "IS_EMPTY";

    @Test
    void shouldThrowWhenFilterDisabled() {

        final EntityPathsGenerator gen = new EntityPathsGenerator(QueryConfig.disabled(), PROCESSOR_NAME);

        assertThatThrownBy(gen::generate).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void shouldEmitScalarPathConstantPerLeafProperty() {

        final QueryableProperty nameProp
            = new QueryableProperty("name", ClassName.get(String.class), false, Set.of("EQ", STARTS_WITH));
        final QueryConfig config = QueryConfig.of(PACKAGE, ENTITY, List.of(nameProp));

        final String code = new EntityPathsGenerator(config, PROCESSOR_NAME).generate().toString();

        assertThat(code).contains("public final class CompanyPaths");
        assertThat(code).contains("// Not instantiable");
        assertThat(code).contains("public static final ScalarPath<String> NAME = ScalarPath.of(\"name\")");
    }

    @Test
    void shouldEmitScalarPathConstantForDottedEmbeddableLeaf() {

        final QueryableProperty cityProp
            = new QueryableProperty(ADDRESS_CITY_PATH, ClassName.get(String.class), false, Set.of("EQ"));
        final QueryConfig config = QueryConfig.of(PACKAGE, ENTITY, List.of(cityProp));

        final String code = new EntityPathsGenerator(config, PROCESSOR_NAME).generate().toString();

        assertThat(code)
            .contains("public static final ScalarPath<String> ADDRESS_CITY = ScalarPath.of(\"address.city\")");
        assertThat(code)
            .contains("public static final EmbeddablePath<Object> ADDRESS = EmbeddablePath.of(\"address\")");
    }

    @Test
    void shouldEmitCollectionRelationPathConstantForCollectionAttribute() {

        final QueryableProperty tagsProp = new QueryableProperty("tags", ClassName.get(String.class), false,
            Set.of(IS_EMPTY, "IS_NOT_EMPTY", "SIZE_EQ", "MEMBER_OF", "CONTAINS_ALL"),
            QueryableProperty.ShapeKind.COLLECTION_ATTRIBUTE);
        final QueryConfig config = QueryConfig.of(PACKAGE, ENTITY, List.of(tagsProp));

        final String code = new EntityPathsGenerator(config, PROCESSOR_NAME).generate().toString();

        assertThat(code).contains("public static final RelationPath<Object> TAGS = RelationPath.collection(\"tags\")");
    }

    @Test
    void shouldNotSynthesiseEmbeddableNodeWhenFirstSegmentIsCollectionAttribute() {

        final QueryableProperty depsAttr = new QueryableProperty("departments", ClassName.get(String.class), false,
            Set.of(IS_EMPTY), QueryableProperty.ShapeKind.COLLECTION_ATTRIBUTE);
        final QueryableProperty depsName = new QueryableProperty("departments.name", ClassName.get(String.class), false,
            Set.of("EQ"), QueryableProperty.ShapeKind.COLLECTION_ELEMENT);
        final QueryConfig config = QueryConfig.of(PACKAGE, ENTITY, List.of(depsAttr, depsName));

        final String code = new EntityPathsGenerator(config, PROCESSOR_NAME).generate().toString();

        assertThat(code).contains(
            "public static final RelationPath<Object> DEPARTMENTS = RelationPath.collection(\"departments\")");
        assertThat(code)
            .contains("public static final ScalarPath<String> DEPARTMENTS_NAME = ScalarPath.of(\"departments.name\")");
        assertThat(code).doesNotContain("EmbeddablePath.of(\"departments\")");
    }

    @Test
    void shouldDeduplicateEmbeddableSynthesisAcrossMultipleLeavesWithSamePrefix() {

        final QueryableProperty street
            = new QueryableProperty("address.street", ClassName.get(String.class), false, Set.of("EQ"));
        final QueryableProperty city
            = new QueryableProperty(ADDRESS_CITY_PATH, ClassName.get(String.class), false, Set.of("EQ"));
        final QueryConfig config = QueryConfig.of(PACKAGE, ENTITY, List.of(street, city));

        final String code = new EntityPathsGenerator(config, PROCESSOR_NAME).generate().toString();

        assertThat(code).containsOnlyOnce("public static final EmbeddablePath<Object> ADDRESS");
    }
}
