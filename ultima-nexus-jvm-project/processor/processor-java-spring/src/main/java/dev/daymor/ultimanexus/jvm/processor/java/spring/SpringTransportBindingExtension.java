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

package dev.daymor.ultimanexus.jvm.processor.java.spring;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.TypeSpec;

import dev.daymor.ultimanexus.jvm.processor.common.spi.TransportBindingExtension;
import dev.daymor.ultimanexus.jvm.processor.common.spi.TransportKind;

/**
 * Binds a generated transport endpoint into the Spring component model.
 *
 * <p>
 * The transport generators emit an endpoint that is otherwise
 * framework-neutral — it speaks its protocol and calls the entity's
 * input ports, neither of which is Spring's. This extension supplies
 * the one Spring-specific decision: the stereotype that makes component
 * scanning pick the class up, so the gRPC server and the GraphQL
 * runtime each discover their endpoint with no configuration class.
 * </p>
 *
 * <p>
 * A gRPC service is stamped {@code @Service} rather than
 * {@code @Component} because it carries use-case behaviour reached over
 * a remote boundary; a GraphQL endpoint is stamped {@code @Controller}
 * because Spring for GraphQL discovers its schema mappings only on
 * controllers.
 * </p>
 *
 * {@snippet :
 *
 * TransportBindingExtensions bindings = TransportBindingExtensions.load(classLoader);
 *
 * bindings.bindEndpoint(serviceBuilder, TransportKind.GRPC);
 * }
 *
 * @author Malcolm Rozé
 * @see    TransportBindingExtension
 * @since  0.9.0
 */
public final class SpringTransportBindingExtension implements TransportBindingExtension {

    /** The stereotype package both bindings come from. */
    private static final String STEREOTYPE_PACKAGE = "org.springframework.stereotype";

    /** Marks a generated gRPC service as a bean the gRPC server registers. */
    private static final ClassName SERVICE = ClassName.get(STEREOTYPE_PACKAGE, "Service");

    /** Marks a generated GraphQL endpoint as a bean carrying schema mappings. */
    private static final ClassName CONTROLLER = ClassName.get(STEREOTYPE_PACKAGE, "Controller");

    @Override
    public void bindEndpoint(final TypeSpec.Builder endpoint, final TransportKind transport) {

        endpoint.addAnnotation(switch (transport) {

            case GRPC -> SERVICE;
            case GRAPHQL -> CONTROLLER;
        });
    }
}
