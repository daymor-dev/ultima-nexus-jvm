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

package dev.daymor.ultimanexus.jvm.configuration.spring.event.broker;

import org.jspecify.annotations.Nullable;
import org.springframework.aot.hint.BindingReflectionHintsRegistrar;
import org.springframework.aot.hint.RuntimeHints;
import org.springframework.aot.hint.RuntimeHintsRegistrar;

import dev.daymor.ultimanexus.jvm.application.contract.event.EventMessage;

/**
 * GraalVM {@link RuntimeHintsRegistrar} registering binding reflection
 * metadata for the vendor-neutral {@link EventMessage} envelope.
 *
 * <p>
 * A broker backend serializes the {@code EventMessage} record on publish
 * and a consumer deserializes it in another process; Spring Cloud
 * Stream's message conversion reflects over the record's components and
 * canonical constructor. The record is a vendor-neutral contract type,
 * not a Spring component, so native image would not otherwise make it
 * reachable. Registration is delegated to
 * {@link BindingReflectionHintsRegistrar}, the same engine behind
 * {@code @RegisterReflectionForBinding}: it walks the record's
 * components, constructor, and accessors and registers each transitively,
 * so the {@link EventMessage#type() EventType} enum and every other
 * component type are covered without being enumerated here. Adding a
 * component to {@code EventMessage} therefore needs no change in this
 * registrar.
 * </p>
 *
 * <p>
 * The serialized entity {@code payload} is a {@code String} the
 * application's own serializer produced, so the entity types themselves
 * are the application's reflection concern, not this registrar's — the
 * binding walk stops at the envelope.
 * </p>
 *
 * <p>
 * Registered via {@code META-INF/spring/aot.factories} so Spring Boot's
 * AOT processing invokes it during native-image build.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    EventMessage
 * @since  0.9.0
 */
public final class EventMessageRuntimeHintsRegistrar implements RuntimeHintsRegistrar {

    /** Binding-reflection engine that walks the envelope transitively. */
    private final BindingReflectionHintsRegistrar bindingRegistrar = new BindingReflectionHintsRegistrar();

    @Override
    public void registerHints(final RuntimeHints hints, final @Nullable ClassLoader classLoader) {

        bindingRegistrar.registerReflectionHints(hints.reflection(), EventMessage.class);
    }
}
