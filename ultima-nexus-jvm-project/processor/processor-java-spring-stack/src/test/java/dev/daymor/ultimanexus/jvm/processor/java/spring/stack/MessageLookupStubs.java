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

import java.io.IOException;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.JavaFile;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.TypeSpec;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;

/**
 * The stand-in sources {@link MessageLookupBeans} output is compiled against: the smallest versions of the Spring,
 * Reactor and framework types a generated lookup bean refers to.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class MessageLookupStubs {

    /** The package of the entity, its service and the generated holder. */
    static final String PACKAGE = "com.example";

    /** The fully-qualified name of the stand-in service. */
    private static final String SERVICE_CLASS = PACKAGE + ".DispatchService";

    /** The package of the event contracts. */
    private static final String EVENT = "dev.daymor.ultimanexus.jvm.application.contract.event";

    /** The package of the readable input ports. */
    private static final String PORT = "dev.daymor.ultimanexus.jvm.application.port.input.readable";

    /** The package of the servlet dispatchers. */
    private static final String CONSUMER = "dev.daymor.ultimanexus.jvm.infrastructure.event.consumer.messaging";

    /** The package of the reactive dispatchers. */
    private static final String REACTIVE = "dev.daymor.ultimanexus.jvm.infrastructure.spring.webflux.messaging";

    /** The serializer package. */
    private static final String SERIALIZER = "dev.daymor.ultimanexus.jvm.adapter.serializer";

    /** Opens a class that has no members the generated code reads. */
    private static final String EMPTY_CLASS = "public class %s { }";

    private MessageLookupStubs() {

        // Not instantiable
    }

    /**
     * Compiles the bean method inside a holder class.
     *
     * @param  directory   the scratch directory.
     * @param  bean        the generated bean method.
     * @param  metadata    the entity the bean belongs to.
     * @param  keyType     the key type of the entity's service.
     * @param  reactive    whether the service answers publishers.
     * @return             the compile errors.
     * @throws IOException when a source cannot be written.
     */
    static java.util.List<String> errors(
        final Path directory, final MethodSpec bean, final EntityMetadata metadata, final String keyType,
        final boolean reactive)
        throws IOException {

        final TypeSpec holder = TypeSpec.classBuilder("Holder").addModifiers(Modifier.PUBLIC).addMethod(bean).build();
        final Map<String, String> sources = new HashMap<>(common());
        sources.put(PACKAGE + ".Holder", JavaFile.builder(PACKAGE, holder).build().toString());
        sources.put(PACKAGE + ".DispatchEntity", """
                                                 package com.example;
                                                 public class DispatchEntity {
                                                     public String getRegion() { return null; }
                                                     public Integer getSerial() { return null; }
                                                 }
                                                 """);

        if (reactive) {

            sources.put(SERVICE_CLASS,
                String.format("""
                              package com.example;
                              public class DispatchService {
                                  public java.util.concurrent.Flow.Publisher<DispatchEntity> findByBusinessKey(%s key) {
                                      return null;
                                  }
                              }
                              """, keyType));
            sources.putAll(reactiveStubs());
        } else {

            sources.put(SERVICE_CLASS, String
                .format("""
                        package com.example;
                        public class DispatchService implements %s.InputPortFindByBusinessKey<%s, DispatchEntity> {
                            public DispatchEntity findByBusinessKey(%s key) { return null; }
                        }
                        """, PORT, keyType, keyType));
            sources.putAll(blockingStubs());
        }
        return StubCompilation.errors(directory, sources);
    }

    private static Map<String, String> common() {

        final Map<String, String> sources = new HashMap<>();
        sources.put("org.springframework.context.annotation.Bean", """
                                                                   package org.springframework.context.annotation;
                                                                   public @interface Bean { }
                                                                   """);
        sources.put("org.springframework.beans.factory.ObjectProvider",
            """
            package org.springframework.beans.factory;
            public interface ObjectProvider<T> { T getIfAvailable(java.util.function.Supplier<T> fallback); }
            """);
        sources.put("org.springframework.messaging.Message", """
                                                             package org.springframework.messaging;
                                                             public interface Message<T> { }
                                                             """);
        sources.put(SERIALIZER + ".BaseSerializer",
            pack(SERIALIZER) + "public interface BaseSerializer<S> { S serialize(Object value); }");
        sources.put(EVENT + ".LookupRequest", pack(EVENT) + String.format(EMPTY_CLASS, "LookupRequest"));
        sources.put(EVENT + ".LookupReply", pack(EVENT) + String.format(EMPTY_CLASS, "LookupReply"));
        sources.put(EVENT + ".InboundPrincipal", pack(EVENT) + "public interface InboundPrincipal { }");
        sources.put(EVENT + ".MessagingPrincipal",
            pack(EVENT)
                + "public final class MessagingPrincipal implements InboundPrincipal {"
                + " public static MessagingPrincipal anonymous() { return null; } }");
        sources.put(EVENT + ".InboundPrincipalBinder", pack(EVENT)
            + "public interface InboundPrincipalBinder { static InboundPrincipalBinder noop() { return null; } }");
        sources.put(EVENT + ".InboundTenantBinder",
            pack(EVENT)
                + "public interface InboundTenantBinder { static InboundTenantBinder noop() { return null; }"
                + " InboundTenantBinder actingAs(InboundPrincipalBinder b, InboundPrincipal p); }");
        return sources;
    }

    private static Map<String, String> blockingStubs() {

        final Map<String, String> sources = new HashMap<>();
        sources.put(PORT + ".InputPortFindByBusinessKey",
            pack(PORT) + "public interface InputPortFindByBusinessKey<K, M> { M findByBusinessKey(K key); }");
        sources.put(CONSUMER + ".MessageLookupDispatcher", pack(CONSUMER)
            + """
              import java.util.function.Function;
              import org.springframework.messaging.Message;
              import dev.daymor.ultimanexus.jvm.adapter.serializer.BaseSerializer;
              import dev.daymor.ultimanexus.jvm.application.contract.event.*;
              import dev.daymor.ultimanexus.jvm.application.port.input.readable.InputPortFindByBusinessKey;
              public final class MessageLookupDispatcher<K, M> {
                  public MessageLookupDispatcher(BaseSerializer<String> serializer, Class<M> modelClass,
                      Function<M, K> keyOf, String entityType, InputPortFindByBusinessKey<K, M> port,
                      InboundTenantBinder binder) { }
                  public Function<Message<LookupRequest>, Message<LookupReply>> function() { return null; }
              }
              """);
        return sources;
    }

    private static Map<String, String> reactiveStubs() {

        final Map<String, String> sources = new HashMap<>();
        sources.put("reactor.core.publisher.Flux", "package reactor.core.publisher; public class Flux<T> { }");
        sources.put(EVENT + ".ReactiveInboundPrincipalBinder",
            pack(EVENT)
                + "public interface ReactiveInboundPrincipalBinder"
                + " { static ReactiveInboundPrincipalBinder noop() { return null; } }");
        sources.put(REACTIVE + ".ReactiveInboundActing",
            pack(REACTIVE) + """
                             import dev.daymor.ultimanexus.jvm.application.contract.event.*;
                             public final class ReactiveInboundActing {
                                 public ReactiveInboundActing(InboundTenantBinder t, ReactiveInboundPrincipalBinder b,
                                     InboundPrincipal p) { }
                                 public java.util.Optional<Object> scope() { return java.util.Optional.empty(); }
                             }
                             """);
        sources.put(REACTIVE + ".ReactiveMessageLookupDispatcher", pack(REACTIVE)
            + """
              import java.util.concurrent.Flow;
              import java.util.function.Function;
              import org.springframework.messaging.Message;
              import reactor.core.publisher.Flux;
              import dev.daymor.ultimanexus.jvm.adapter.serializer.BaseSerializer;
              import dev.daymor.ultimanexus.jvm.application.contract.event.*;
              public final class ReactiveMessageLookupDispatcher<K, M> {
                  public ReactiveMessageLookupDispatcher(BaseSerializer<String> serializer, Class<M> modelClass,
                      Function<M, K> keyOf, String entityType, Function<K, Flow.Publisher<M>> lookup,
                      ReactiveInboundActing acting) { }
                  public Function<Flux<Message<LookupRequest>>, Flux<Message<LookupReply>>> function() { return null; }
              }
              """);
        return sources;
    }

    private static String pack(final String name) {

        return "package " + name + ";\n";
    }
}
