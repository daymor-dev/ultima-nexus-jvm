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

package dev.daymor.ultimanexus.jvm.processor.java.spring.test.integration;

import java.util.List;
import java.util.Map;

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.JavaFile;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.TypeSpec;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.ControllerSurfaceFlags;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.EmitterSupport;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.GenerateTestsConfig;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.SpringTestClassNames;
import dev.daymor.ultimanexus.jvm.processor.source.SourceType;

/**
 * Emits {@code {Entity}AggregateControllerIT} — a {@code @WebMvcTest} slice of
 * the generated {@code {Entity}Controller} that composes the framework's
 * {@code MvcControllerAggregateTest} to assert the {@code GET /aggregate}
 * binding.
 *
 * <p>
 * The slice mocks every controller collaborator (see
 * {@code ControllerSliceScaffold}) and stubs the input adapter's typed
 * {@code aggregateFiltered} to return one named-value row, so the suite
 * verifies the route, the binding of the typed aggregate and filter records
 * from the query string, and the JSON reply — the persistence behind it is
 * covered by the generated functional test.
 * </p>
 *
 * <p>
 * Emitted only for a blocking REST entity with the aggregate surface: the
 * slice drives {@code MockMvc}, which a WebFlux controller does not answer.
 * </p>
 *
 * {@snippet :
 *
 * JavaFile slice = AggregateControllerSliceTestEmitter.emit(element, metadata, flags, processor, profile);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class AggregateControllerSliceTestEmitter {

    /** The class-name suffix. */
    private static final String IT_SUFFIX = "AggregateControllerIT";

    /** The query string the suite sends — the field-less count every aggregate entity accepts. */
    private static final String VALID_QUERY = "aggregate=count()";

    /** The response key of the stubbed row. */
    private static final String COUNT_KEY = "count";

    /** Stubs the input adapter's typed aggregate to answer one row carrying a count. */
    private static final String STUB_TYPED_AGGREGATE = "$T.willReturn($T.ok($T.of($T.of($S, 1L))))"
        + ".given($N).aggregateFiltered($T.any($T.class), $T.any($T.class))";

    /** Suffix of the generated typed aggregate record the controller binds. */
    private static final String AGGREGATE_REQUEST_SUFFIX = "AggregateRequest";

    /** Suffix of the generated typed filter record the controller binds. */
    private static final String FILTER_REQUEST_SUFFIX = "FilterRequest";

    /** The codegen format of a string-returning override. */
    private static final String RETURN_S = "return $S";

    private AggregateControllerSliceTestEmitter() {

        // Not instantiable
    }

    /**
     * Emits the aggregate controller-slice integration test, or {@code null}
     * when the entity serves no blocking aggregate endpoint.
     *
     * @param  element       the entity source element
     * @param  metadata      the entity metadata
     * @param  flags         the resolved controller surface flags
     * @param  processorName the {@code @Generated} value
     * @param  profile       the resolved test profile
     * @return               the file, or {@code null} when none applies
     */
    public static @Nullable JavaFile emit(
        final SourceType element, final EntityMetadata metadata, final ControllerSurfaceFlags flags,
        final String processorName, final GenerateTestsConfig.TestProfileConfig profile) {

        if (!applies(metadata, flags)) {

            return null;
        }
        final ControllerSliceScaffold scaffold = ControllerSliceScaffold.of(element, metadata, flags);
        final TypeSpec.Builder typeBuilder = scaffold
            .sliceClass(metadata.entitySimpleName() + IT_SUFFIX,
                CodeBlock.of("Controller-slice integration test for {@link $T}'s aggregate endpoint.\n",
                    scaffold.controllerType()),
                processorName, profile)
            .addSuperinterface(SpringTestClassNames.MVC_AGGREGATE_TEST)
            .addMethod(stringOverride("getBasePath", metadata.restPath()))
            .addMethod(stringOverride("getValidAggregateQuery", VALID_QUERY))
            .addMethod(MethodSpec.methodBuilder("getMockMvc")
                .addAnnotation(Override.class)
                .addModifiers(Modifier.PUBLIC)
                .returns(SpringTestClassNames.MOCK_MVC)
                .addStatement("return $N", ControllerSliceScaffold.MOCK_MVC_FIELD)
                .build())
            .addMethod(stubAggregateSuccess(metadata, scaffold.inputAdapterField()));

        return JavaFile.builder(metadata.packageName(), typeBuilder.build())
            .indent(EmitterSupport.INDENT)
            .skipJavaLangImports(true)
            .build();
    }

    /**
     * Whether the entity serves a blocking aggregate endpoint the slice can drive.
     *
     * @param  metadata the entity metadata
     * @param  flags    the resolved controller surface flags
     * @return          {@code true} when the slice is emitted
     */
    static boolean applies(final EntityMetadata metadata, final ControllerSurfaceFlags flags) {

        return flags.queries().hasAggregate() && metadata.adapterPlan().hasRestInput();
    }

    // The typed overload is the one the controller calls; stubbing it through willReturn(..).given(..)
    // keeps the ResponseEntity<?> return type from capturing the reply's own type argument.
    private static MethodSpec stubAggregateSuccess(final EntityMetadata metadata, final String inputAdapterField) {

        return MethodSpec.methodBuilder("stubAggregateSuccess")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .addStatement(STUB_TYPED_AGGREGATE, SpringTestClassNames.BDD_MOCKITO, SpringTestClassNames.RESPONSE_ENTITY,
                ClassName.get(List.class), ClassName.get(Map.class), COUNT_KEY, inputAdapterField,
                SpringTestClassNames.BDD_MOCKITO, queryRecord(metadata, AGGREGATE_REQUEST_SUFFIX),
                SpringTestClassNames.BDD_MOCKITO, queryRecord(metadata, FILTER_REQUEST_SUFFIX))
            .build();
    }

    private static ClassName queryRecord(final EntityMetadata metadata, final String suffix) {

        return ClassName.get(metadata.packageName(), metadata.entitySimpleName() + suffix);
    }

    private static MethodSpec stringOverride(final String name, final String value) {

        return MethodSpec.methodBuilder(name)
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(String.class)
            .addStatement(RETURN_S, value)
            .build();
    }
}
