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

import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.InheritanceInfo;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceConfig;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceFlags;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.SourceKind;
import dev.daymor.ultimanexus.jvm.processor.common.projection.ProjectionConfig;
import dev.daymor.ultimanexus.jvm.processor.common.querying.QueryConfig;
import dev.daymor.ultimanexus.jvm.processor.common.querying.QueryableProperty;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link KmpClientGenerator}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class KmpClientGeneratorTest {

    /** Source package of the showcase entity. */
    private static final String PACKAGE_NAME = "com.example";

    /** Source simple name of the showcase entity. */
    private static final String ENTITY_NAME = "Company";

    /** The UUID id type the showcase entity is keyed by. */
    private static final ClassName UUID_TYPE = ClassName.get("java.util", "UUID");

    /** The inheritance discriminator the builder requires but the entity does not use. */
    private static final String INHERITANCE_NONE = "NONE";

    /** The logical service the client targets. */
    private static final String SERVICE = "companies";

    /** The REST path the entity is exposed at. */
    private static final String PATH = "/companies";

    private static String generate() {

        return new KmpClientGenerator(metadata(), SERVICE, "", QueryConfig.disabled(), ProjectionConfig.disabled(),
            ClientCapabilities.none()).generate();
    }

    @Test
    void shouldDeclareTheClientInTheMultiplatformSubPackage() {

        assertThat(generate()).as("package").contains("package com.example.client.kmp");
    }

    @Test
    void shouldTakeTheTransportAsConstructorProperty() {

        final String source = generate();

        assertThat(source).as("class").contains("public class CompanyClient(");
        assertThat(source).as("transport property").contains("private val transport: KmpClientTransport");
    }

    @Test
    void shouldImportTheMultiplatformRuntimeTypes() {

        assertThat(generate()).as("runtime imports")
            .contains("import dev.daymor.ultimanexus.kmp.client.KmpClientRequest")
            .contains("import dev.daymor.ultimanexus.kmp.client.KmpClientTransport")
            .contains("import dev.daymor.ultimanexus.kmp.client.KmpHttpMethod");
    }

    @Test
    void shouldDeclareEverySendingFunctionAsSuspend() {

        final String source = generate();

        assertThat(source).as("suspend functions").contains("public suspend fun ");
        assertThat(source.lines().filter(line -> line.contains("public fun ")).toList())
            .as("no blocking function is generated")
            .isEmpty();
    }

    @Test
    void shouldRenderTheIdPathVariableAsKotlinString() {

        final String source = generate();

        assertThat(source).as("id parameter uses the wire type").contains("id: String");
        assertThat(source).as("id is bound as a path variable").contains("\"id\" to id)");
    }

    @Test
    void shouldNameTheServiceAndPathOnEveryRequest() {

        final String source = generate();

        assertThat(source).as("the service is named once, as a constant the application can reference")
            .contains("public const val SERVICE: String = \"companies\"")
            .contains("service = SERVICE,")
            .doesNotContain("service = \"companies\"");
        assertThat(source).as("path template").contains("pathTemplate = \"/companies/{id}\"");
    }

    @Test
    void shouldUseTheMethodEnumRatherThanStringLiteral() {

        final String source = generate();

        assertThat(source).as("post").contains("KmpHttpMethod.POST");
        assertThat(source).as("delete").contains("KmpHttpMethod.DELETE");
        assertThat(source).as("put").contains("KmpHttpMethod.PUT");
    }

    @Test
    void shouldReturnUnitFromAnOperationWithNoResponseBody() {

        assertThat(generate()).as("delete returns Unit").contains("): Unit {");
    }

    @Test
    void shouldReturnNullableResponseFromScalarRead() {

        assertThat(generate()).as("findById is nullable").contains("): com.example.CompanyEntity? {");
    }

    @Test
    void shouldNameTheGeneratedFileAfterTheEntity() {

        final KmpClientGenerator generator = new KmpClientGenerator(metadata(), SERVICE, "", QueryConfig.disabled(),
            ProjectionConfig.disabled(), ClientCapabilities.none());

        assertThat(generator.fileName()).isEqualTo("CompanyClient.kt");
        assertThat(generator.packageName()).isEqualTo("com.example.client.kmp");
    }

    @Test
    void shouldBalanceEveryBraceItEmits() {

        final String source = generate();

        assertThat(source.chars().filter(character -> character == '{').count())
            .as("braces balance, so the file parses")
            .isEqualTo(source.chars().filter(character -> character == '}').count());
    }

    @Test
    void shouldTypeEachFilterParameterAsItsOwnTypeRatherThanString() {

        final String source = filteredSource();

        // Every filter parameter used to be String?, which made the *In family unusable without
        // hand-joining commas and let the text "no" bind to a Boolean false.
        assertThat(source).as("a numeric comparison takes a number")
            .contains("trackNumberEq: Int? = null")
            .as("an is-null flag takes a boolean")
            .contains("trackNumberIsNull: Boolean? = null")
            .as("the IN family takes a list")
            .contains("titleIn: List<String>? = null");
    }

    @Test
    void shouldSendTheCollectionFilterAsRepeatedKeysBecauseThatIsWhatTheServerBinds() {

        final String source = filteredSource();

        // toString() on a Kotlin list sends the literal "[a, b]" — brackets and all — which no
        // binder accepts. The server binds the key repeated once per value.
        // Parenthesised: `?:` binds looser than the `+` the terms are joined with, so without them
        // the fallback swallows every following term — which the generated client failed to compile on.
        assertThat(source).contains("(titleIn?.map { \"titleIn\" to it } ?: emptyList())")
            .as("a scalar still contributes at most one pair")
            .contains("listOfNotNull(titleEq?.let { \"titleEq\" to it })");
    }

    @Test
    void shouldEmitNoPageMethodsUnlessTheEntityAsksForThem() {

        final String source = filteredSource();

        assertThat(source).as("the default client is unchanged: no page twin, no extra imports")
            .doesNotContain("findAllPage")
            .doesNotContain("sendForPage")
            .doesNotContain("KmpPage");
    }

    @Test
    void shouldEmitPageTwinOfEveryListOperationThatAsksForTheTotal() {

        final String source = pagedSource();
        final String twin = source.substring(source.indexOf("public suspend fun findAllPage("));

        assertThat(twin).as("same filters and paging as findAll, returning the page with its total")
            .contains("titleEq: String? = null")
            .contains("sort: String? = null,\n    ): KmpPage<")
            .as("the request asks the server to count, which it does only on request")
            .contains("listOf(\"total\" to \"true\")")
            .contains("transport.sendForPage<");
        assertThat(source).contains("import dev.daymor.ultimanexus.kmp.client.KmpPage")
            .contains("import dev.daymor.ultimanexus.kmp.client.sendForPage")
            .as("findAll itself keeps returning the bare list")
            .contains("public suspend fun findAll(");
    }

    private static String pagedSource() {

        return new KmpClientGenerator(metadata(), SERVICE, "", filters(), ProjectionConfig.disabled(),
            ClientCapabilities.none()).withPageMethods().generate();
    }

    private static QueryConfig filters() {

        return QueryConfig.of(PACKAGE_NAME, ENTITY_NAME,
            List.of(
                new QueryableProperty("title", ClassName.get(String.class), false, Set.of("EQ", "IN"),
                    QueryableProperty.ShapeKind.SCALAR),
                new QueryableProperty("trackNumber", ClassName.get(Integer.class), true, Set.of("EQ", "IS_NULL"),
                    QueryableProperty.ShapeKind.SCALAR)));
    }

    private static String filteredSource() {

        return new KmpClientGenerator(metadata(), SERVICE, "", filters(), ProjectionConfig.disabled(),
            ClientCapabilities.none()).generate();
    }

    private static EntityMetadata metadata() {

        return EntityMetadata.builder()
            .naming(PACKAGE_NAME, ENTITY_NAME, ClassName.get(PACKAGE_NAME, ENTITY_NAME),
                ClassName.get(PACKAGE_NAME, "CompanyEntity"))
            .idTypeInfo(UUID_TYPE, UUID_TYPE)
            .propertyCatalog(List.<PropertyDescriptor>of(), List.of())
            .api(CrudOperationSet.all(), PATH)
            .persistence("company", SourceKind.RECORD, PersistenceFlags.NONE,
                new InheritanceInfo(INHERITANCE_NONE, "dtype", ""), PersistenceConfig.EMPTY)
            .build();
    }
}
