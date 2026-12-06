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

package dev.daymor.ultimanexus.jvm.processor.java.grpc;

import java.io.IOException;
import java.io.StringWriter;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import javax.tools.Diagnostic;
import javax.tools.DiagnosticCollector;
import javax.tools.JavaCompiler;
import javax.tools.JavaFileObject;
import javax.tools.ToolProvider;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.TypeName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import dev.daymor.ultimanexus.jvm.annotation.GrpcOperation;
import dev.daymor.ultimanexus.jvm.processor.common.BusinessKeyField;
import dev.daymor.ultimanexus.jvm.processor.common.DtoTypology;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.AdapterPlan;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.GrpcDirective;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Compiles the service the generator writes for a lookup by business key with {@code javac}, against the smallest
 * stand-ins of what protoc, the use-case service and the runtime support provide.
 *
 * <p>
 * Asserting the shape of the emitted text cannot catch a generated call that does not type check (a key declared with
 * the wrong type, a missing import of the ordered map, a pump that does not accept the publisher). This does.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class GrpcGeneratedCompilationTest {

    /** The package of the entity and its service. */
    private static final String PACKAGE = GrpcFixtures.PACKAGE_NAME;

    /** The package protoc generates the messages and the stub into. */
    private static final String PROTO_PACKAGE = PACKAGE + ".grpc";

    /** The package of the runtime support the generated service calls. */
    private static final String SUPPORT_PACKAGE = "dev.daymor.ultimanexus.jvm.infrastructure.grpc";

    /** The processor name forwarded to {@code @Generated}. */
    private static final String PROCESSOR = "com.example.StackProcessor";

    /** A short key property. */
    private static final String LEVEL = "level";

    /** The compound key's text property. */
    private static final String REGION = "region";

    /** The compound key's UUID property. */
    private static final String ISSUER = "issuerId";

    /** The compound key's integer property. */
    private static final String SEQUENCE = "sequence";

    /** The source file suffix. */
    private static final String JAVA = ".java";

    /** The message type protoc generates for the entity: its builder takes strings for ids and text. */
    private static final String ORDER_MESSAGE = """
                                                package com.example.grpc;
                                                public final class Order {
                                                    public static Builder newBuilder() { return new Builder(); }
                                                    public static final class Builder {
                                                        public Builder setId(String value) { return this; }
                                                        public Builder setRegion(String value) { return this; }
                                                        public Builder setIssuerId(String value) { return this; }
                                                        public Builder setSequence(int value) { return this; }
                                                        public Builder setLevel(int value) { return this; }
                                                        public Order build() { return new Order(); }
                                                    }
                                                }
                                                """;

    /** The request protoc generates for the lookup, with a getter per key field. */
    private static final String KEY_REQUEST = """
                                              package com.example.grpc;
                                              public final class GetOrderByBusinessKeyRequest {
                                                  public String getRegion() { return ""; }
                                                  public String getIssuerId() { return ""; }
                                                  public int getSequence() { return 0; }
                                                  public int getLevel() { return 0; }
                                              }
                                              """;

    /** The response protoc generates for the lookup. */
    private static final String KEY_RESPONSE
        = """
          package com.example.grpc;
          public final class GetOrderByBusinessKeyResponse {
              public static Builder newBuilder() { return new Builder(); }
              public static final class Builder {
                  public Builder setEntity(Order value) { return this; }
                  public GetOrderByBusinessKeyResponse build() { return new GetOrderByBusinessKeyResponse(); }
              }
          }
          """;

    /** The stub base protoc generates. */
    private static final String STUB
        = """
          package com.example.grpc;
          public final class OrderServiceGrpc {
              public abstract static class OrderServiceImplBase {
                  public void getOrderByBusinessKey(GetOrderByBusinessKeyRequest request,
                      io.grpc.stub.StreamObserver<GetOrderByBusinessKeyResponse> responseObserver) { }
              }
          }
          """;

    /** The sink every procedure answers through. */
    private static final String OBSERVER = """
                                           package io.grpc.stub;
                                           public interface StreamObserver<T> {
                                               void onNext(T value);
                                               void onError(Throwable failure);
                                               void onCompleted();
                                           }
                                           """;

    /** The generated entity the blocking service works on. */
    private static final String ENTITY = """
                                         package com.example;
                                         public class OrderEntity {
                                             public java.util.UUID getId() { return null; }
                                             public String getRegion() { return null; }
                                             public java.util.UUID getIssuerId() { return null; }
                                             public Integer getSequence() { return null; }
                                             public Short getLevel() { return null; }
                                         }
                                         """;

    /** The runtime support the generated service calls. */
    private static final String SUPPORT
        = """
          package dev.daymor.ultimanexus.jvm.infrastructure.grpc;
          public final class GrpcErrorMapper {
              public static RuntimeException toStatusException(Throwable failure) { return new RuntimeException(); }
          }
          """;

    /** The identifier codec the response conversion encodes the id through. */
    private static final String ID_CODEC = """
                                           package dev.daymor.ultimanexus.jvm.infrastructure.grpc;
                                           public final class GrpcIdCodec {
                                               public static String encode(Object id) { return ""; }
                                               public static <I> I decode(String value, Class<I> type) { return null; }
                                           }
                                           """;

    /** The codec the key fields are decoded through. */
    private static final String KEY_CODEC
        = """
          package dev.daymor.ultimanexus.jvm.infrastructure.grpc;
          public final class GrpcBusinessKeyCodec {
              public static <T> T parse(String field, String value, java.util.function.Function<String, T> parser) {
                  return parser.apply(value);
              }
          }
          """;

    /** The pump a reactive procedure drains its publisher through. */
    private static final String PUMP
        = """
          package dev.daymor.ultimanexus.jvm.infrastructure.grpc;
          public final class GrpcPublisherPump {
              public static <T, R> void single(java.util.concurrent.Flow.Publisher<T> publisher,
                  io.grpc.stub.StreamObserver<R> observer, java.util.function.Function<T, R> mapper) { }
          }
          """;

    /** The blocking use-case service. */
    private static final String BLOCKING_SERVICE
        = """
          package com.example;
          public class OrderService {
              public OrderEntity findByBusinessKey(Object businessKey) { return null; }
          }
          """;

    /** The reactive use-case service. */
    private static final String REACTIVE_SERVICE
        = """
          package com.example;
          public class OrderService {
              public java.util.concurrent.Flow.Publisher<OrderEntity> findByBusinessKey(Object businessKey) {
                  return null;
              }
          }
          """;

    @Test
    void shouldCompileCompoundKeyLookupWhenBlocking(@TempDir final Path directory) throws IOException {

        final String source = generate(compoundKey(GrpcFixtures.planOf(lookupOnly())));

        assertThat(errors(directory, source, BLOCKING_SERVICE)).isEmpty();
    }

    @Test
    void shouldCompileCompoundKeyLookupWhenReactive(@TempDir final Path directory) throws IOException {

        final String source = generate(compoundKey(GrpcFixtures.reactivePlanOf(lookupOnly())));

        assertThat(errors(directory, source, REACTIVE_SERVICE)).isEmpty();
    }

    @Test
    void shouldCompileShortKeyLookupWhenBlocking(@TempDir final Path directory) throws IOException {

        final EntityMetadata metadata = GrpcFixtures.keyed(GrpcFixtures.planOf(lookupOnly()),
            List.of(GrpcFixtures.propertyOf(LEVEL, ClassName.get(Short.class))),
            BusinessKeyField.of(List.of(new BusinessKeyField.Component(LEVEL, ClassName.get(Short.class)))),
            DtoTypology.SAME);

        assertThat(errors(directory, generate(metadata), BLOCKING_SERVICE)).isEmpty();
    }

    @Test
    void shouldReportTypeErrorWhenGeneratedCallDoesNotMatchService(@TempDir final Path directory) throws IOException {

        final String source = generate(compoundKey(GrpcFixtures.planOf(lookupOnly())));

        // Proves the harness bites: a service answering a publisher where the blocking body wants the row fails.
        assertThat(errors(directory, source, REACTIVE_SERVICE)).isNotEmpty();
    }

    private static GrpcDirective lookupOnly() {

        return new GrpcDirective("", "", EnumSet.of(GrpcOperation.FIND_BY_BUSINESS_KEY));
    }

    private static EntityMetadata compoundKey(final AdapterPlan plan) {

        final TypeName text = ClassName.get(String.class);
        final ClassName uuid = ClassName.get(UUID.class);
        final ClassName integer = ClassName.get(Integer.class);

        return GrpcFixtures.keyed(plan,
            List.of(GrpcFixtures.propertyOf(REGION, ClassName.get(String.class)), GrpcFixtures.propertyOf(ISSUER, uuid),
                GrpcFixtures.propertyOf(SEQUENCE, integer)),
            BusinessKeyField.of(List.of(new BusinessKeyField.Component(REGION, text),
                new BusinessKeyField.Component(ISSUER, uuid), new BusinessKeyField.Component(SEQUENCE, integer))),
            DtoTypology.SAME);
    }

    private static String generate(final EntityMetadata metadata) {

        return new GrpcServiceClassGenerator(metadata, PROCESSOR).generate().toString();
    }

    private static List<String> errors(final Path directory, final String generated, final String service)
        throws IOException {

        final Map<String, String> sources = Map.ofEntries(Map.entry(PACKAGE + ".OrderGrpcService", generated),
            Map.entry(PACKAGE + ".OrderService", service), Map.entry(PACKAGE + ".OrderEntity", ENTITY),
            Map.entry(PROTO_PACKAGE + ".Order", ORDER_MESSAGE),
            Map.entry(PROTO_PACKAGE + ".GetOrderByBusinessKeyRequest", KEY_REQUEST),
            Map.entry(PROTO_PACKAGE + ".GetOrderByBusinessKeyResponse", KEY_RESPONSE),
            Map.entry(PROTO_PACKAGE + ".OrderServiceGrpc", STUB), Map.entry("io.grpc.stub.StreamObserver", OBSERVER),
            Map.entry(SUPPORT_PACKAGE + ".GrpcErrorMapper", SUPPORT),
            Map.entry(SUPPORT_PACKAGE + ".GrpcIdCodec", ID_CODEC),
            Map.entry(SUPPORT_PACKAGE + ".GrpcBusinessKeyCodec", KEY_CODEC),
            Map.entry(SUPPORT_PACKAGE + ".GrpcPublisherPump", PUMP));

        final List<String> files = new ArrayList<>();

        for (final Map.Entry<String, String> source: sources.entrySet()) {

            final Path file = directory.resolve(source.getKey().replace('.', '/') + JAVA);
            Files.createDirectories(file.getParent());
            files.add(Files.writeString(file, source.getValue()).toString());
        }
        final JavaCompiler compiler = ToolProvider.getSystemJavaCompiler();
        final DiagnosticCollector<JavaFileObject> diagnostics = new DiagnosticCollector<>();
        final Path classes = Files.createDirectories(directory.resolve("classes"));
        final List<String> options = List.of("-proc:none", "-d", classes.toString());

        compiler
            .getTask(new StringWriter(), null, diagnostics, options, null,
                compiler.getStandardFileManager(null, null, null).getJavaFileObjectsFromStrings(files))
            .call();
        return diagnostics.getDiagnostics()
            .stream()
            .filter(diagnostic -> diagnostic.getKind() == Diagnostic.Kind.ERROR)
            .map(diagnostic -> diagnostic.getMessage(null))
            .toList();
    }
}
