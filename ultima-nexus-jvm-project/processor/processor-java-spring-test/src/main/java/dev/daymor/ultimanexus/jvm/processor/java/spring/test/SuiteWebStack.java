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

package dev.daymor.ultimanexus.jvm.processor.java.spring.test;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.MethodSpec;

import dev.daymor.ultimanexus.jvm.processor.common.adapter.AdapterPlan;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.DefaultPersistence;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.InputAdapterKind;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.frontend.PageTestCollector;
import dev.daymor.ultimanexus.jvm.processor.source.SourceEnvironment;
import dev.daymor.ultimanexus.jvm.processor.source.SourceShape;
import dev.daymor.ultimanexus.jvm.processor.source.SourceType;

/**
 * The web stack a generated suite boots its application context on, stated on the suite's
 * {@code @SpringBootTest} rather than left to detection.
 *
 * <p>
 * Spring Boot picks the web application type from the class path when nothing names it, and it picks the
 * servlet stack whenever Spring MVC and the servlet API are present. Every functional-test class path carries
 * Spring MVC through the shared test fixtures, and a module shipping the servlet API at runtime brings the rest,
 * so a reactive application left to detection starts as a servlet one and fails for want of a servlet server.
 * Every generated suite therefore names its stack as an inline {@code @SpringBootTest} property: the test
 * bootstrapper chooses the context from the test's own inline properties only, never from the application's
 * configuration files.
 * </p>
 *
 * <p>
 * Each suite boots the stack serving the surface it drives. An entity's suites follow the controller it is served
 * by: a reactive controller is served by WebFlux, a blocking one by Spring MVC, and an entity declaring both is
 * tested on the reactive one, as its functional test drives the reactive surface with the reactive client. An
 * entity with no HTTP controller (messaging, command line, GraphQL) follows its own stack, reactive when any of
 * its adapters is. Views (htmx, Vaadin, declared pages) are served by Spring MVC and Vaadin's servlet alone, so
 * their suites always boot the servlet stack. The application-wide suite boots the reactive stack only when every
 * entity of the application is served reactively and the application declares no view, which is the precedence
 * Spring Boot itself gives the servlet stack when both are present; an application declaring nothing follows the
 * build's default stack. A generated benchmark boots the stack of the entity it measures.
 * </p>
 *
 * {@snippet :
 *
 * AnnotationSpec springBootTest
 *     = SuiteWebStack.servingEntity(metadata.adapterPlan()).springBootTestOnRandomPort().build();
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public enum SuiteWebStack {

    /** The servlet stack: Spring MVC, Vaadin and the htmx views. */
    SERVLET("servlet"),

    /** The reactive stack: WebFlux. */
    REACTIVE("reactive");

    /** The Spring Boot property naming the web application type. */
    public static final String WEB_APPLICATION_TYPE_PROPERTY = "spring.main.web-application-type";

    /** The {@code @SpringBootTest} member carrying inline properties. */
    public static final String PROPERTIES_MEMBER = "properties";

    /** The {@code @SpringBootTest} member choosing the web environment. */
    private static final String WEB_ENVIRONMENT_MEMBER = "webEnvironment";

    /** The shapes of the types an application nests that declare an entity. */
    private static final Set<SourceShape> ENTITY_SHAPES
        = Set.of(SourceShape.RECORD, SourceShape.INTERFACE, SourceShape.CONCRETE_CLASS, SourceShape.ABSTRACT_CLASS);

    /** The value of {@value #WEB_APPLICATION_TYPE_PROPERTY} for this stack. */
    private final String type;

    SuiteWebStack(final String type) {

        this.type = type;
    }

    /**
     * Returns the stack an entity's suites boot: the one serving its HTTP controller, else its own.
     *
     * {@snippet :
     *
     * SuiteWebStack stack = SuiteWebStack.servingEntity(metadata.adapterPlan());
     * }
     *
     * @param  plan the entity's resolved adapter plan
     * @return      the stack the entity is served on
     */
    public static SuiteWebStack servingEntity(final AdapterPlan plan) {

        if (plan.hasReactiveRestInput()) {

            return REACTIVE;
        }

        if (plan.hasRestInput()) {

            return SERVLET;
        }
        return reactiveWhen(plan.isReactive());
    }

    /**
     * Returns the stack the views are served on, which is the servlet one whatever stack the entities behind them
     * use.
     *
     * {@snippet :
     *
     * AnnotationSpec springBootTest = SuiteWebStack.servingViews().springBootTest().build();
     * }
     *
     * @return the servlet stack
     */
    public static SuiteWebStack servingViews() {

        return SERVLET;
    }

    /**
     * Returns the stack the application-wide suite boots.
     *
     * <p>
     * The application's declarations are the entity-shaped types it nests and the {@code @GenerateTests} types of
     * the round that belong to it. A declared page, or an entity declaring views, is served on the servlet stack.
     * </p>
     *
     * {@snippet :
     *
     * SuiteWebStack stack = SuiteWebStack.servingApplication(appType, roundTypes, environment);
     * }
     *
     * @param  application the type carrying {@code @GenerateApplication}
     * @param  roundTypes  the declarations of the current round
     * @param  environment the source environment carrying the build's options
     * @return             the reactive stack when every declaration of the application is served reactively
     */
    public static SuiteWebStack servingApplication(
        final SourceType application, final List<? extends SourceType> roundTypes,
        final SourceEnvironment environment) {

        final List<SuiteWebStack> served = new ArrayList<>();

        for (final SourceType nested: application.nestedTypes()) {

            if (ENTITY_SHAPES.contains(nested.shape())) {

                served.add(servingDeclaration(nested, environment));
            }
        }

        for (final SourceType type: roundTypes) {

            if (belongsTo(type, application)) {

                served.add(servingDeclaration(type, environment));
            }
        }
        return servingApplication(served, DefaultPersistence.from(environment.options()));
    }

    /**
     * Returns the stack the application-wide suite boots, given the stack each of its declarations is served on.
     *
     * @param  served   the stack each declaration of the application is served on
     * @param  defaults the build's default stack, which decides for an application declaring nothing
     * @return          the reactive stack when every declaration is served reactively
     */
    static SuiteWebStack servingApplication(final List<SuiteWebStack> served, final DefaultPersistence defaults) {

        if (served.isEmpty()) {

            return reactiveWhen(defaults.inputAdapterKind() == InputAdapterKind.REACTIVE_REST);
        }
        return reactiveWhen(served.stream().allMatch(REACTIVE::equals));
    }

    private static SuiteWebStack servingDeclaration(final SourceType type, final SourceEnvironment environment) {

        if (PageTestCollector.isPage(type) || FrontendOnlyTestDetector.declaresViews(type)) {

            return servingViews();
        }
        return servingEntity(FrontendOnlyTestDetector.resolveAdapterPlan(type, environment));
    }

    private static SuiteWebStack reactiveWhen(final boolean reactive) {

        if (reactive) {

            return REACTIVE;
        }
        return SERVLET;
    }

    private static boolean belongsTo(final SourceType type, final SourceType application) {

        return !type.className().equals(application.className())
            && ENTITY_SHAPES.contains(type.shape())
            && type.hasAnnotation(GenerateTestsConfig.ANNOTATION_FQN)
            && !type.hasAnnotation(GenerateApplicationLocator.GENERATE_APPLICATION_FQN)
            && GenerateApplicationLocator.locate(type, List.of(application))
                .filter(found -> found.className().equals(application.className()))
                .isPresent();
    }

    /**
     * Returns the inline property naming this stack.
     *
     * {@snippet :
     *
     * String property = SuiteWebStack.REACTIVE.property(); // "spring.main.web-application-type=reactive"
     * }
     *
     * @return the {@value #WEB_APPLICATION_TYPE_PROPERTY} property
     */
    public String property() {

        return WEB_APPLICATION_TYPE_PROPERTY + "=" + type;
    }

    /**
     * Returns a {@code @SpringBootTest} on the default mock web environment that boots this stack. A suite adds
     * its own inline properties to the builder through {@link #PROPERTIES_MEMBER}.
     *
     * {@snippet :
     *
     * AnnotationSpec springBootTest = SuiteWebStack.SERVLET.springBootTest()
     *     .addMember(SuiteWebStack.PROPERTIES_MEMBER, "$S", "spring.cloud.function.definition=save")
     *     .build();
     * }
     *
     * @return the annotation builder
     */
    public AnnotationSpec.Builder springBootTest() {

        return AnnotationSpec.builder(SpringTestClassNames.SPRING_BOOT_TEST)
            .addMember(PROPERTIES_MEMBER, "$S", property());
    }

    /**
     * Returns a {@code @SpringBootTest} that starts the server on a random port on this stack.
     *
     * {@snippet :
     *
     * AnnotationSpec springBootTest = SuiteWebStack.REACTIVE.springBootTestOnRandomPort().build();
     * }
     *
     * @return the annotation builder
     */
    public AnnotationSpec.Builder springBootTestOnRandomPort() {

        return springBootTest().addMember(WEB_ENVIRONMENT_MEMBER, "$T.RANDOM_PORT",
            SpringTestClassNames.SPRING_BOOT_WEB_ENVIRONMENT);
    }

    /**
     * Returns the {@code getExtraApplicationArgs()} override a generated benchmark boots this stack with.
     *
     * <p>
     * A benchmark starts the application through {@code SpringApplication} rather than the test bootstrapper, so it
     * names the stack as a command-line argument, which outranks the application's own configuration.
     * </p>
     *
     * {@snippet :
     *
     * typeBuilder.addMethod(SuiteWebStack.servingEntity(metadata.adapterPlan()).benchmarkArguments());
     * }
     *
     * @return the method
     */
    public MethodSpec benchmarkArguments() {

        return MethodSpec.methodBuilder("getExtraApplicationArgs")
            .addAnnotation(Override.class)
            .addJavadoc("Boots the application on the web stack the entity is served on.\n")
            .addJavadoc("\n@return the application arguments\n")
            .addModifiers(Modifier.PROTECTED)
            .returns(String[].class)
            .addStatement("return new String[] {$S}", "--" + property())
            .build();
    }
}
