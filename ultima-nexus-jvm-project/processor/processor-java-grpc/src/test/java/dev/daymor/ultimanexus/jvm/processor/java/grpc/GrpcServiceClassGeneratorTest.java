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

import java.util.EnumSet;
import java.util.List;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.TypeSpec;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.annotation.GrpcOperation;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.AdapterPlan;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.GrpcDirective;
import dev.daymor.ultimanexus.jvm.processor.common.bulk.BulkConfig;
import dev.daymor.ultimanexus.jvm.processor.common.spi.TransportBindingExtension;
import dev.daymor.ultimanexus.jvm.processor.common.spi.TransportBindingExtensions;
import dev.daymor.ultimanexus.jvm.processor.common.spi.TransportKind;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link GrpcServiceClassGenerator}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class GrpcServiceClassGeneratorTest {

    /** The processor name forwarded to {@code @Generated}. */
    private static final String PROCESSOR = "com.example.StackProcessor";

    @Test
    void shouldExtendTheGeneratedStubBaseWhenGenerated() {

        final String source = generate(GrpcFixtures.fullPlan());

        assertThat(source).contains("class OrderGrpcService extends OrderServiceGrpc.OrderServiceImplBase");
    }

    @Test
    void shouldNotBindAnyFrameworkWhenNoBindingIsRegistered() {

        final String source = generate(GrpcFixtures.fullPlan());

        // The emitted service belongs to no application framework until one contributes its
        // stereotype — the negative is what fails if a generator hardcodes one again.
        assertThat(source).doesNotContain("@Service").doesNotContain("org.springframework");
    }

    @Test
    void shouldCarryTheContributedStereotypeWhenTheHostRegistersOne() {

        final TransportBindingExtensions bindings = TransportBindingExtensions.of(List.of(new StubTransportBinding()));

        final String source = new GrpcServiceClassGenerator(GrpcFixtures.metadata(GrpcFixtures.fullPlan(), List.of()),
            PROCESSOR, bindings, BulkConfig.disabled(), GrpcWireShape.entity()).generate().toString();

        assertThat(source).contains("@Marker");
    }

    @Test
    void shouldDriveTheSameInputPortAsTheRestControllerWhenGenerated() {

        final String source = generate(GrpcFixtures.fullPlan());

        assertThat(source).contains("service.findById(id)")
            .contains("service.save(model)")
            .contains("service.updateById(id, model)")
            .contains("service.deleteById(id)");
    }

    @Test
    void shouldEmitOneMessagePerRowWhenTheReadStreams() {

        final String source = generate(GrpcFixtures.fullPlan());

        assertThat(source).contains("for (final OrderEntity result: service.findAll(")
            .contains("responseObserver.onNext(ListOrdersResponse.newBuilder().setEntity(toMessage(result)).build())");
    }

    @Test
    void shouldTranslateFrameworkFailureIntoStatusWhenProcedureThrows() {

        final String source = generate(GrpcFixtures.fullPlan());

        // Without this the caller would see an opaque server error instead of the classified status.
        assertThat(source).contains("catch (RuntimeException failure)")
            .contains("responseObserver.onError(GrpcErrorMapper.toStatusException(failure))");
    }

    @Test
    void shouldDecodeTheTextualIdentifierIntoTheEntityKeyWhenGenerated() {

        final String source = generate(GrpcFixtures.fullPlan());

        assertThat(source).contains("final UUID id = GrpcIdCodec.decode(request.getId(), UUID.class)");
    }

    @Test
    void shouldFallBackToDefaultSizeWhenTheRequestNamesNone() {

        final String source = generate(GrpcFixtures.fullPlan());

        // proto3 reports an unset int32 as zero, which would otherwise stream nothing.
        assertThat(source).contains("request.getPageSize() > 0 ? request.getPageSize() : 20");
    }

    @Test
    void shouldWithholdTheWriteProceduresWhenScopedToReadsOnly() {

        final GrpcDirective readsOnly
            = new GrpcDirective("", "", EnumSet.of(GrpcOperation.FIND_BY_ID, GrpcOperation.FIND_ALL));

        final String source = generate(GrpcFixtures.planOf(readsOnly));

        assertThat(source).contains("getOrder").doesNotContain("createOrder").doesNotContain("deleteOrder");
    }

    @Test
    void shouldApplyScalarOnlyWhenTheCallerSetItWhenWriting() {

        final String source = generateWith(List.of(GrpcFixtures.scalarProperty()));

        // protobuf reports an unset string as empty, so writing it through blindly would clear the field.
        assertThat(source).contains("if (!payload.getReference().isEmpty())")
            .contains("builder.reference(payload.getReference())");
    }

    @Test
    void shouldQualifyTheMessageWhenItsNameCollidesWithFrameworkType() {

        final String source = generate(GrpcFixtures.fullPlan());

        // The showcase entity's message is called Order, exactly like the pagination Order the list
        // procedure imports. Only one of the two can be imported, so the other must stay qualified.
        assertThat(source).contains("import dev.daymor.ultimanexus.jvm.application.contract.pagination.Order;")
            .contains("com.example.grpc.Order payload");
    }

    @Test
    void shouldParseTextCarriedValueBackWhenWriting() {

        final PropertyDescriptor issued = GrpcFixtures.propertyOf("issuedAt", ClassName.get("java.time", "Instant"));

        final String source = generateWith(List.of(issued));

        assertThat(source).contains("builder.issuedAt(Instant.parse(payload.getIssuedAt()))");
    }

    @Test
    void shouldWriteTheLinkAsItsIdentifierWhenReadingTheEntity() {

        final String source
            = generateWith(List.of(GrpcFixtures.relationshipProperty(RelationshipDescriptor.Type.MANY_TO_ONE, "")));

        assertThat(source).contains("message.setCustomerId(GrpcIdCodec.encode(entity.getCustomer().getId()))");
    }

    private static String generateWith(final List<PropertyDescriptor> properties) {

        return new GrpcServiceClassGenerator(GrpcFixtures.metadata(GrpcFixtures.fullPlan(), properties), PROCESSOR)
            .generate()
            .toString();
    }

    private static String generate(final AdapterPlan plan) {

        return new GrpcServiceClassGenerator(GrpcFixtures.metadata(plan, List.of()), PROCESSOR).generate().toString();
    }

    /**
     * A binding standing in for a host framework, stamping a marker no
     * real framework owns so the assertion cannot pass by accident.
     */
    private static final class StubTransportBinding implements TransportBindingExtension {

        /** The marker the stub contributes. */
        private static final ClassName MARKER = ClassName.get("com.example.stub", "Marker");

        @Override
        public void bindEndpoint(final TypeSpec.Builder endpoint, final TransportKind transport) {

            if (transport == TransportKind.GRPC) {

                endpoint.addAnnotation(MARKER);
            }
        }
    }
}
