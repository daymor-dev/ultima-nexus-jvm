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

package dev.daymor.ultimanexus.jvm.processor.java.spring.application;

import java.util.List;

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.JavaFile;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterSpec;
import com.squareup.javapoet.TypeSpec;

/**
 * Generates the Spring Cloud Gateway route locator for a
 * {@code @GenerateGateway} application.
 *
 * <p>
 * Emits one {@code @Configuration} class holding a {@code RouteLocator} bean
 * built from the declared routes. Each route matches its path pattern,
 * strips the configured number of leading segments, and forwards to
 * {@code lb://<service>} — the load-balanced scheme, so the gateway resolves
 * the logical name through the same registry and load-balancer the rest of
 * the fleet uses rather than holding an address.
 * </p>
 *
 * <p>
 * The strip filter is emitted before the forward because Spring Cloud
 * Gateway applies filters in declaration order: stripping after the URI has
 * been resolved would send the backend the gateway's own prefix, which the
 * backend does not publish.
 * </p>
 *
 * <p>
 * The emitted class is deliberately <em>not</em> {@code final}. Spring
 * subclasses a {@code @Configuration} class to intercept its bean methods,
 * and refuses to start against one it cannot extend.
 * </p>
 *
 * {@snippet :
 *
 * GatewayRouteGenerator generator
 *     = new GatewayRouteGenerator("com.example", "GatewayRoutes", List.of(new GatewayRoute("/api/**", "billing", 1)));
 *
 * JavaFile file = generator.generate();
 * }
 *
 * @author Malcolm Rozé
 * @see    GatewayRoute
 * @since  0.9.0
 */
public final class GatewayRouteGenerator {

    /** The package Spring's configuration annotations live in. */
    private static final String CONTEXT_ANNOTATION_PACKAGE = "org.springframework.context.annotation";

    /** The {@code @Configuration} annotation. */
    private static final ClassName CONFIGURATION = ClassName.get(CONTEXT_ANNOTATION_PACKAGE, "Configuration");

    /** The {@code @Bean} annotation. */
    private static final ClassName BEAN = ClassName.get(CONTEXT_ANNOTATION_PACKAGE, "Bean");

    /** The gateway's route-locator type. */
    private static final ClassName ROUTE_LOCATOR
        = ClassName.get("org.springframework.cloud.gateway.route", "RouteLocator");

    /** The gateway's route-locator builder. */
    private static final ClassName ROUTE_LOCATOR_BUILDER
        = ClassName.get("org.springframework.cloud.gateway.route.builder", "RouteLocatorBuilder");

    /** The load-balanced URI scheme resolving a logical service through the registry. */
    private static final String LOAD_BALANCED_SCHEME = "lb://";

    /** The builder parameter name. */
    private static final String BUILDER_PARAM = "builder";

    /** The lambda parameter naming the route's predicate spec. */
    private static final String PREDICATE_LAMBDA = "predicate";

    /** The lambda parameter naming the route's filter spec. */
    private static final String FILTER_LAMBDA = "filter";

    /** The package the locator is generated into. */
    private final String packageName;

    /** The simple name of the generated locator class. */
    private final String className;

    /** The routes the gateway serves. */
    private final List<GatewayRoute> routes;

    /**
     * Creates a generator for the given routes.
     *
     * @param targetPackage the package the locator is generated into.
     * @param simpleName    the simple name of the generated class.
     * @param gatewayRoutes the routes the gateway serves.
     */
    public GatewayRouteGenerator(
        final String targetPackage, final String simpleName, final List<GatewayRoute> gatewayRoutes) {

        this.packageName = targetPackage;
        this.className = simpleName;
        this.routes = List.copyOf(gatewayRoutes);
    }

    /**
     * Generates the route-locator configuration class.
     *
     * @return the generated file.
     */
    public JavaFile generate() {

        final TypeSpec type = TypeSpec.classBuilder(className)
            .addModifiers(Modifier.PUBLIC)
            .addAnnotation(CONFIGURATION)
            .addJavadoc("Routes this gateway forwards to its backend services.\n\n"
                + "<p>\nEach route resolves its target through the load-balanced {@code lb://} scheme, so the\n"
                + "gateway follows the fleet as instances come and go.\n</p>\n\n"
                + "@author Malcolm Rozé\n@since  0.9.0\n")
            .addMethod(routeLocatorMethod())
            .build();
        return JavaFile.builder(packageName, type).skipJavaLangImports(true).build();
    }

    private MethodSpec routeLocatorMethod() {

        return MethodSpec.methodBuilder("ultimaNexusGatewayRoutes")
            .addAnnotation(BEAN)
            .addModifiers(Modifier.PUBLIC)
            .returns(ROUTE_LOCATOR)
            .addParameter(ParameterSpec.builder(ROUTE_LOCATOR_BUILDER, BUILDER_PARAM, Modifier.FINAL).build())
            .addJavadoc("Builds the gateway's routes.\n\n@param  $N the gateway route builder.\n"
                + "@return    the configured route locator.\n", BUILDER_PARAM)
            .addStatement(routeLocatorBody())
            .build();
    }

    private CodeBlock routeLocatorBody() {

        final CodeBlock.Builder body = CodeBlock.builder().add("return $N.routes()", BUILDER_PARAM);

        for (int index = 0; index < routes.size(); index++) {

            body.add(routeOf(routes.get(index), index));
        }
        return body.add("\n.build()").build();
    }

    private static CodeBlock routeOf(final GatewayRoute route, final int index) {

        return CodeBlock.builder()
            .add("\n.route($S, $L -> $L.path($S).filters($L -> $L.stripPrefix($L)).uri($S))", route.routeId(index),
                PREDICATE_LAMBDA, PREDICATE_LAMBDA, route.path(), FILTER_LAMBDA, FILTER_LAMBDA, route.stripPrefix(),
                LOAD_BALANCED_SCHEME + route.service())
            .build();
    }
}
