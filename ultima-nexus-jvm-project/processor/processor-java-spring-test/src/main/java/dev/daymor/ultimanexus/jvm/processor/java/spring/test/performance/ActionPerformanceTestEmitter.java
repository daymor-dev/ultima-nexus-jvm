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

import java.util.List;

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
import dev.daymor.ultimanexus.jvm.processor.common.action.ActionDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.NamingConventions;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.ControllerSurfaceFlags;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.EmitterSupport;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.GenerateTestsConfig;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.OwnershipTestPlan;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.SecurityRolesResolver;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.SuiteWebStack;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.integration.ActionSampleLiteral;

/**
 * Emits {@code {Entity}ActionPT} — a JMH micro-benchmark extending
 * {@code AbstractPTActionBenchmark} with one {@code @Benchmark}
 * method per sampleable business action.
 *
 * <p>
 * The generated class supplies {@code getApplicationClass()},
 * {@code getBasePath()} and {@code getSeedJson()} so the benchmark
 * boots without any hand-authored override. Each target-operating
 * action benchmark seeds a fresh entity and POSTs the action against
 * {@code {basePath}/{id}/{segment}}; a collection-level action POSTs
 * against {@code {basePath}/{segment}}. A bulk action (query-string
 * filter binding) and an action whose request body cannot be sampled
 * are skipped — their throughput is not a meaningful single-target
 * micro-benchmark.
 * </p>
 *
 * <p>
 * When no application class can be resolved, or no action is
 * benchmarkable, the emitter returns {@code null} and the action
 * performance suite is skipped.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class ActionPerformanceTestEmitter {

    /** The class-name suffix. */
    private static final String PT_SUFFIX = "ActionPT";

    /** JMH annotations package. */
    private static final String JMH_ANN = "org.openjdk.jmh.annotations";

    /** JMH {@code Blackhole}. */
    private static final ClassName BLACKHOLE = ClassName.get("org.openjdk.jmh.infra", "Blackhole");

    /** Abstract PT base — actions. */
    private static final ClassName PT_ACTION_BASE
        = ClassName.get("dev.daymor.ultimanexus.jvm.test.performance.spring.action", "AbstractPTActionBenchmark");

    /** Annotation {@code value} attribute name. */
    private static final String VALUE_ATTR = "value";

    /** JMH {@code iterations} attribute name. */
    private static final String ITERATIONS_ATTR = "iterations";

    /** JMH {@code time} attribute name. */
    private static final String TIME_ATTR = "time";

    /** Codegen literal for a delegating {@code return} statement. */
    private static final String RETURN_S = "return $S";

    /** Blackhole parameter name. */
    private static final String BH_PARAM = "bh";

    /** Initial {@link StringBuilder} capacity for the seed-JSON builder. */
    private static final int JSON_BUILDER_CAPACITY = 128;

    private ActionPerformanceTestEmitter() {

        // Not instantiable
    }

    /**
     * Emits the action performance test class.
     *
     * @param  metadata         the entity metadata
     * @param  flags            the resolved surface flags
     * @param  processorName    the {@code @Generated} value
     * @param  profile          the resolved test profile
     * @param  securityRoles    the resolved roles, deciding how the benchmark authenticates
     * @param  applicationClass the resolved boot-application class the
     *                          benchmark starts, or {@code null} when
     *                          none could be resolved
     * @return                  the file, or {@code null} when no action
     *                          is benchmarkable or no application class
     *                          is resolvable
     */
    public static @Nullable JavaFile emit(
        final EntityMetadata metadata, final ControllerSurfaceFlags flags, final String processorName,
        final GenerateTestsConfig.TestProfileConfig profile, final SecurityRolesResolver.SecurityRoles securityRoles,
        @Nullable final ClassName applicationClass) {

        final List<ActionDescriptor> actions = benchmarkableActions(metadata);

        if (applicationClass == null || actions.isEmpty()) {

            return null;
        }
        final String className = metadata.entitySimpleName() + PT_SUFFIX;
        final ClassName entityType = metadata.entityTypeName();

        final TypeSpec.Builder typeBuilder = TypeSpec.classBuilder(className)
            .addJavadoc("JMH micro-benchmark for the business-action endpoints of {@link $T}.\n", entityType)
            .addModifiers(Modifier.PUBLIC)
            .addAnnotations(jmhStateAnnotations(profile))
            .addAnnotation(EmitterSupport.generatedAnnotation(processorName))
            .superclass(PT_ACTION_BASE)
            .addMethod(getApplicationClassMethod(applicationClass))
            .addMethod(SuiteWebStack.servingEntity(metadata.adapterPlan()).benchmarkArguments())
            .addMethod(getBasePathMethod(EmitterSupport.apiPath(metadata.restPath())))
            .addMethod(getSeedJsonMethod(metadata));

        PerformanceAuthentication.addTo(typeBuilder, metadata, flags, securityRoles,
            OwnershipTestPlan.resolve(metadata));

        for (final ActionDescriptor action: actions) {

            typeBuilder.addMethod(benchmarkMethod(action));
        }
        EmitterSupport.applyProfile(typeBuilder, EmitterSupport.TestTier.PERFORMANCE, profile);

        return JavaFile.builder(entityType.packageName(), typeBuilder.build())
            .indent(EmitterSupport.INDENT)
            .skipJavaLangImports(true)
            .build();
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

        final StringBuilder json = new StringBuilder(JSON_BUILDER_CAPACITY).append('{');
        boolean first = true;

        for (final PropertyDescriptor property: metadata.properties()) {

            if (!ClassName.get(String.class).equals(property.type())) {

                continue;
            }

            if (!first) {

                json.append(',');
            }
            json.append('"').append(property.fieldName()).append("\":\"BenchSample\"");
            first = false;
        }
        json.append('}');

        return MethodSpec.methodBuilder("getSeedJson")
            .addModifiers(Modifier.PUBLIC)
            .returns(String.class)
            .addStatement(RETURN_S, json.toString())
            .build();
    }

    private static MethodSpec benchmarkMethod(final ActionDescriptor action) {

        final MethodSpec.Builder method
            = MethodSpec.methodBuilder("benchmark" + NamingConventions.capitalize(action.methodName()))
                .addModifiers(Modifier.PUBLIC)
                .returns(void.class)
                .addAnnotation(ClassName.get(JMH_ANN, "Benchmark"))
                .addParameter(BLACKHOLE, BH_PARAM);

        final String invoke;

        if (action.operatesOnTarget()) {

            invoke = "invokeTargetAction";
        } else {

            invoke = "invokeCollectionAction";
        }
        final String body = requestBody(action);

        if (body == null) {

            method.addStatement("$L($S, null, $N)", invoke, action.pathSegment(), BH_PARAM);
        } else {

            method.addStatement("$L($S, $S, $N)", invoke, action.pathSegment(), body, BH_PARAM);
        }
        return method.build();
    }

    private static List<ActionDescriptor> benchmarkableActions(final EntityMetadata metadata) {

        return metadata.actions()
            .actions()
            .stream()
            .filter(action -> !action.isBulk())
            .filter(ActionPerformanceTestEmitter::isSampleable)
            .toList();
    }

    private static boolean isSampleable(final ActionDescriptor action) {

        return action.parameters().stream().allMatch(parameter -> ActionSampleLiteral.isSampleable(parameter.type()));
    }

    private static @Nullable String requestBody(final ActionDescriptor action) {

        if (action.parameters().isEmpty()) {

            return null;
        }
        final StringBuilder json = new StringBuilder(JSON_BUILDER_CAPACITY).append('{');
        boolean first = true;

        for (final ActionDescriptor.Parameter parameter: action.parameters()) {

            if (!first) {

                json.append(',');
            }
            json.append('"')
                .append(parameter.name())
                .append("\":")
                .append(ActionSampleLiteral.jsonValue(parameter.type(), parameter.name()));
            first = false;
        }
        return json.append('}').toString();
    }
}
