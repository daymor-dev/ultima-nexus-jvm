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

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.TypeSpec;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.spi.TransportBindingExtension;
import dev.daymor.ultimanexus.jvm.processor.common.spi.TransportBindingExtensions;
import dev.daymor.ultimanexus.jvm.processor.common.spi.TransportKind;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link SpringTransportBindingExtension}.
 *
 * <p>
 * The neutral transport modules assert that they emit <em>no</em>
 * stereotype; these tests are the other half of that contract — that
 * Spring's binding puts the right one back, so a generated endpoint is
 * still discovered with no configuration class.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class SpringTransportBindingExtensionTest {

    /** The generated gRPC endpoint's class name. */
    private static final String GRPC_ENDPOINT = "OrderGrpcService";

    /** The stereotype a bound gRPC endpoint must carry. */
    private static final String SERVICE_STEREOTYPE = "@org.springframework.stereotype.Service";

    /** The binding under test. */
    private final TransportBindingExtension binding = new SpringTransportBindingExtension();

    @Test
    void shouldStampServiceWhenTheTransportIsGrpc() {

        final TypeSpec.Builder endpoint = TypeSpec.classBuilder(GRPC_ENDPOINT).addModifiers(Modifier.PUBLIC);

        binding.bindEndpoint(endpoint, TransportKind.GRPC);

        assertThat(endpoint.build().toString()).contains(SERVICE_STEREOTYPE);
    }

    @Test
    void shouldStampControllerWhenTheTransportIsGraphQl() {

        final TypeSpec.Builder endpoint = TypeSpec.classBuilder("OrderGraphQlController").addModifiers(Modifier.PUBLIC);

        binding.bindEndpoint(endpoint, TransportKind.GRAPHQL);

        // Spring for GraphQL discovers schema mappings only on a controller, never on a plain component.
        assertThat(endpoint.build().toString()).contains("@org.springframework.stereotype.Controller");
    }

    @Test
    @SuppressWarnings("PMD.UseProperClassLoader")
    void shouldBeDiscoveredWhenLoadedThroughTheServiceLoader() {

        // getClass().getClassLoader() is the correct choice for a plain unit test;
        // the PMD J2EE context-classloader advice does not apply.
        final TransportBindingExtensions loaded = TransportBindingExtensions.load(getClass().getClassLoader());
        final TypeSpec.Builder endpoint = TypeSpec.classBuilder(GRPC_ENDPOINT).addModifiers(Modifier.PUBLIC);

        loaded.bindEndpoint(endpoint, TransportKind.GRPC);

        assertThat(loaded.isEmpty()).isFalse();
        assertThat(endpoint.build().toString()).contains(SERVICE_STEREOTYPE);
    }
}
