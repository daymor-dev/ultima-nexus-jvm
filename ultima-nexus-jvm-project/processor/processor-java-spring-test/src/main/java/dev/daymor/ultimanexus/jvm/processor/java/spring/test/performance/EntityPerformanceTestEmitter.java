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

package dev.daymor.ultimanexus.jvm.processor.java.spring.test.performance;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.StringJoiner;

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.JavaFile;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeName;
import com.squareup.javapoet.TypeSpec;
import com.squareup.javapoet.WildcardTypeName;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.querying.QueryConfig;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.ControllerSurfaceFlags;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.EmitterSupport;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.GenerateTestsConfig;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.OwnershipTestPlan;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.SecurityRolesResolver;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.SuiteWebStack;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.UniqueSeedFields;
import dev.daymor.ultimanexus.jvm.processor.source.SourceEnvironment;

/**
 * Emits {@code {Entity}PT} — a JMH micro-benchmark extending
 * {@code AbstractPTReadableBenchmark} when the entity has at
 * least one read operation.
 *
 * <p>
 * The generated class supplies {@code getBasePath()},
 * {@code getSeedJson()} and a concrete {@code getApplicationClass()}
 * returning the {@code @SpringBootApplication} class
 * {@link PerformanceApplicationClassResolver} resolved for the
 * entity's compilation — so the benchmark boots without any
 * hand-authored override. When no application class can be resolved
 * the emitter returns {@code null} and the performance suite is
 * skipped.
 * </p>
 *
 * <p>
 * Stamping JMH annotations ({@code @State}, {@code @Warmup},
 * {@code @Measurement}, {@code @Fork}, {@code @BenchmarkMode},
 * {@code @OutputTimeUnit}) honours the fork / warmup / measurement
 * counts on the resolved {@link GenerateTestsConfig.TestProfileConfig}.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class EntityPerformanceTestEmitter {

    /** The class-name suffix. */
    private static final String PT_SUFFIX = "PT";

    /** JMH annotations package. */
    private static final String JMH_ANN = "org.openjdk.jmh.annotations";

    /** Annotation {@code value} attribute name. */
    private static final String VALUE_ATTR = "value";

    /** JMH {@code iterations} attribute name. */
    private static final String ITERATIONS_ATTR = "iterations";

    /** JMH {@code time} attribute name. */
    private static final String TIME_ATTR = "time";

    /** Codegen literal for a delegating {@code return} statement. */
    private static final String RETURN_S = "return $S";

    /** Abstract PT base — readable. */
    private static final ClassName PT_READABLE_BASE
        = ClassName.get("dev.daymor.ultimanexus.jvm.test.performance.spring.readable", "AbstractPTReadableBenchmark");

    private EntityPerformanceTestEmitter() {

        // Not instantiable
    }

    /**
     * Emits the performance test class.
     *
     * @param  metadata         the entity metadata
     * @param  flags            the resolved surface flags
     * @param  queryConfig      the resolved {@code @Queryable} block, driving the
     *                          query hot-path benchmarks
     * @param  processorName    the {@code @Generated} value
     * @param  profile          the resolved test profile
     * @param  environment      the source environment used to resolve the aggregate
     *                          group-by field
     * @param  securityRoles    the resolved roles, deciding how the benchmark authenticates
     * @param  applicationClass the resolved boot-application class
     *                          the benchmark starts, or
     *                          {@code null} when none could be
     *                          resolved
     * @return                  the file, or {@code null} when no
     *                          benchmarkable surface applies or no
     *                          application class is resolvable
     */
    @SuppressWarnings("checkstyle:ParameterNumber")
    public static @Nullable JavaFile emit(
        final EntityMetadata metadata, final ControllerSurfaceFlags flags, final QueryConfig queryConfig,
        final String processorName, final GenerateTestsConfig.TestProfileConfig profile,
        final SourceEnvironment environment, final SecurityRolesResolver.SecurityRoles securityRoles,
        @Nullable final ClassName applicationClass) {

        if (applicationClass == null || !flags.reads().hasFindById() && !flags.reads().hasExistsById()) {

            return null;
        }
        final String className = metadata.entitySimpleName() + PT_SUFFIX;
        final ClassName entityType = metadata.entityTypeName();

        final TypeSpec.Builder typeBuilder = TypeSpec.classBuilder(className)
            .addJavadoc("JMH micro-benchmark for the read endpoints of {@link $T}.\n", entityType)
            .addModifiers(Modifier.PUBLIC)
            .addAnnotations(jmhStateAnnotations(profile))
            .addAnnotation(EmitterSupport.generatedAnnotation(processorName))
            .superclass(PT_READABLE_BASE)
            .addMethod(getApplicationClassMethod(applicationClass))
            .addMethod(SuiteWebStack.servingEntity(metadata.adapterPlan()).benchmarkArguments())
            .addMethod(getBasePathMethod(EmitterSupport.apiPath(metadata.restPath())))
            .addMethod(getSeedJsonMethod(metadata));

        PerformanceAuthentication.addTo(typeBuilder, metadata, flags, securityRoles,
            OwnershipTestPlan.resolve(metadata));
        addQueryBenchmarks(typeBuilder, metadata, QueryBenchmarkPlanResolver.resolve(queryConfig, environment));

        EmitterSupport.applyProfile(typeBuilder, EmitterSupport.TestTier.PERFORMANCE, profile);

        return JavaFile.builder(entityType.packageName(), typeBuilder.build())
            .indent(EmitterSupport.INDENT)
            .skipJavaLangImports(true)
            .build();
    }

    private static void addQueryBenchmarks(
        final TypeSpec.Builder typeBuilder, final EntityMetadata metadata, final QueryBenchmarkPlan plan) {

        if (!plan.hasAny()) {

            return;
        }
        addQueryOverride(typeBuilder, "filteredFindAllQuery", plan.filteredFindAllQuery());
        addQueryOverride(typeBuilder, "aggregateQuery", plan.aggregateQuery());
        addQueryOverride(typeBuilder, "filteredCountQuery", plan.filteredCountQuery());
        typeBuilder.addMethod(seedQueryDatasetMethod(metadata, plan));
    }

    private static void addQueryOverride(
        final TypeSpec.Builder typeBuilder, final String methodName, @Nullable final String query) {

        if (query == null) {

            return;
        }
        typeBuilder.addMethod(MethodSpec.methodBuilder(methodName)
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(String.class)
            .addStatement(RETURN_S, query)
            .build());
    }

    private static MethodSpec seedQueryDatasetMethod(final EntityMetadata metadata, final QueryBenchmarkPlan plan) {

        final MethodSpec.Builder method = MethodSpec.methodBuilder("seedQueryDataset")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(void.class);

        final List<String> values = seedValues(plan);

        // Row 0 is the single entity every benchmark seeds through getSeedJson(); the dataset rows follow it, so no
        // two rows of the benchmark share a unique value.
        for (int row = 0; row < values.size(); row++) {

            method.addStatement("seedRow($S)", seedJson(metadata, plan.seedField(), values.get(row), row + 1));
        }
        return method.build();
    }

    private static List<String> seedValues(final QueryBenchmarkPlan plan) {

        if (plan.seedField() == null) {

            return List.of(plan.seedPrefix());
        }
        return List.of(plan.seedPrefix(), plan.seedPrefix() + "Two", "Other");
    }

    private static String seedJson(
        final EntityMetadata metadata, @Nullable final String filterField, final String filterValue, final int row) {

        final Map<String, String> varied = new LinkedHashMap<>();
        UniqueSeedFields.of(metadata).forEach(variation -> varied.put(variation.fieldName(), variation.json(row)));
        final StringJoiner json = new StringJoiner(",", "{", "}");

        for (final PropertyDescriptor property: metadata.properties()) {

            final String name = property.fieldName();
            final String value;

            if (name.equals(filterField)) {

                value = '"' + filterValue + '"';
            } else if (varied.containsKey(name)) {

                value = varied.get(name);
            } else if (ClassName.get(String.class).equals(property.type())) {

                value = "\"BenchSample\"";
            } else {

                continue;
            }
            json.add('"' + name + "\":" + value);
        }
        return json.toString();
    }

    private static List<AnnotationSpec> jmhStateAnnotations(final GenerateTestsConfig.TestProfileConfig profile) {

        return List.of(
            AnnotationSpec.builder(ClassName.get(JMH_ANN, "State"))
                .addMember(VALUE_ATTR, "$T.Benchmark", ClassName.get(JMH_ANN, "Scope"))
                .build(),
            AnnotationSpec.builder(ClassName.get(JMH_ANN, "BenchmarkMode"))
                .addMember(VALUE_ATTR, "$T.Throughput", ClassName.get(JMH_ANN, "Mode"))
                .build(),
            AnnotationSpec.builder(ClassName.get(JMH_ANN, "OutputTimeUnit"))
                .addMember(VALUE_ATTR, "$T.SECONDS", ClassName.get("java.util.concurrent", "TimeUnit"))
                .build(),
            AnnotationSpec.builder(ClassName.get(JMH_ANN, "Warmup"))
                .addMember(ITERATIONS_ATTR, "$L", profile.jmhWarmupIterations())
                .addMember(TIME_ATTR, "$L", 2)
                .build(),
            AnnotationSpec.builder(ClassName.get(JMH_ANN, "Measurement"))
                .addMember(ITERATIONS_ATTR, "$L", profile.jmhMeasurementIterations())
                .addMember(TIME_ATTR, "$L", 2)
                .build(),
            AnnotationSpec.builder(ClassName.get(JMH_ANN, "Fork"))
                .addMember(VALUE_ATTR, "$L", profile.jmhForks())
                .build());
    }

    private static MethodSpec getApplicationClassMethod(final ClassName applicationClass) {

        final TypeName classReturn
            = ParameterizedTypeName.get(ClassName.get(Class.class), WildcardTypeName.subtypeOf(Object.class));
        return MethodSpec.methodBuilder("getApplicationClass")
            .addAnnotation(Override.class)
            .addJavadoc("Returns the application class booted for benchmarking.\n")
            .addJavadoc("\n@return the application class\n")
            .addModifiers(Modifier.PROTECTED)
            .returns(classReturn)
            .addStatement("return $T.class", applicationClass)
            .build();
    }

    private static MethodSpec getBasePathMethod(final String basePath) {

        return MethodSpec.methodBuilder("getBasePath")
            .addModifiers(Modifier.PUBLIC)
            .returns(String.class)
            .addStatement(RETURN_S, basePath)
            .build();
    }

    private static MethodSpec getSeedJsonMethod(final EntityMetadata metadata) {

        return MethodSpec.methodBuilder("getSeedJson")
            .addModifiers(Modifier.PUBLIC)
            .returns(String.class)
            .addStatement(RETURN_S, seedJson(metadata, null, "", 0))
            .build();
    }
}
