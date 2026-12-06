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

/**
 * The type generated reactive code crosses every {@code Flow.Publisher} port
 * through, named once for every reactive generator.
 *
 * <p>
 * Generated code converts with {@code ReactorFlow} rather than Reactor's own
 * {@code JdkFlowAdapter}: the latter drops the subscriber context, and with it
 * the transaction and every other value the request put there.
 * </p>
 *
 * {@snippet :
 * CodeBlock.of("return $T.toFlow($N.insert(entity))", ReactorClassNames.REACTOR_FLOW, "template");
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SuppressWarnings("PMD.DataClass")
public final class ReactorClassNames {

    /** The context-preserving crossing between Reactor and {@code java.util.concurrent.Flow}. */
    public static final ClassName REACTOR_FLOW
        = ClassName.get("dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow", "ReactorFlow");

    /** Reactor's publisher of at most one value. */
    public static final ClassName MONO = ClassName.get("reactor.core.publisher", "Mono");

    /** Reactor's publisher of any number of values, beside {@link #MONO}. */
    public static final ClassName FLUX = MONO.peerClass("Flux");

    /** The seam a reactive service or use case opens its write transactions through. */
    public static final ClassName REACTIVE_WRITE_TRANSACTION
        = ClassName.get("dev.daymor.ultimanexus.jvm.infrastructure.spring.webflux.service", "ReactiveWriteTransaction");

    /** Its Reactor-to-{@code Flow} conversion. */
    public static final String TO_FLOW = "toFlow";

    /** Its {@code Flow}-to-{@code Flux} conversion. */
    public static final String TO_FLUX = "toFlux";

    /** Its {@code Flow}-to-{@code Mono} conversion, for a publisher of at most one value. */
    public static final String TO_MONO = "toMono";

    private ReactorClassNames() {

        // Not instantiable
    }
}
