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
import java.util.UUID;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.TypeName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.annotation.GrpcOperation;
import dev.daymor.ultimanexus.jvm.processor.common.BusinessKeyField;
import dev.daymor.ultimanexus.jvm.processor.common.DtoTypology;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.AdapterPlan;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.GrpcDirective;
import dev.daymor.ultimanexus.jvm.processor.common.security.SecurityRoleMatrix;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for the lookup by business key a gRPC surface publishes: the procedure in the {@code .proto}, the body of
 * the service on the blocking and the reactive stack, and the role the procedure requires.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class GrpcBusinessKeyTest {

    /** The processor name forwarded to {@code @Generated}. */
    private static final String PROCESSOR = "com.example.StackProcessor";

    /** The suffix every lookup name carries. */
    private static final String BY_BUSINESS_KEY = "ByBusinessKey";

    /** The start of the by-id rpc. */
    private static final String ID_RPC = "rpc GetOrder (";

    /** A short key property. */
    private static final String LEVEL = "level";

    /** A UUID key property. */
    private static final String ISSUER = "issuerId";

    /** An integer key property. */
    private static final String SEQUENCE = "sequence";

    /** The role the lookup requires. */
    private static final String AUDITOR = "AUDITOR";

    /** The one-property key's field, which is also the entity's scalar field. */
    private static final String REFERENCE = GrpcFixtures.SCALAR_FIELD;

    /** The compound key's second property. */
    private static final String REGION = "region";

    /** The rpc the lookup is published as. */
    private static final String RPC
        = "rpc GetOrderByBusinessKey (GetOrderByBusinessKeyRequest) returns (GetOrderByBusinessKeyResponse) {}";

    /** The decoding of the one-property key. */
    private static final String SINGLE_DECODE = "final String businessKey = GrpcBusinessKeyCodec.parse(\"reference\", "
        + "request.getReference(), text -> text);";

    /** The lookup the blocking service performs. */
    private static final String BLOCKING_LOOKUP = "final OrderEntity result = service.findByBusinessKey(businessKey)";

    /** The lookup the reactive service pumps. */
    private static final String REACTIVE_LOOKUP
        = "GrpcPublisherPump.single(service.findByBusinessKey(businessKey), responseObserver";

    @Test
    void shouldPublishLookupAsUnaryProcedureWhenEntityDeclaresKey() {

        final String proto = proto(single(GrpcFixtures.fullPlan()));

        assertThat(proto).contains(RPC)
            .contains("message GetOrderByBusinessKeyRequest {\n  string reference = 1;\n}")
            .contains("message GetOrderByBusinessKeyResponse {\n  Order entity = 1;\n}");
    }

    @Test
    void shouldNotPublishTheLookupWhenTheEntityDeclaresNoKey() {

        final String proto = new GrpcProtoRenderer(GrpcFixtures.metadata(GrpcFixtures.fullPlan(), List.of())).render();

        assertThat(proto).doesNotContain(BY_BUSINESS_KEY);
    }

    @Test
    void shouldNotPublishTheLookupWhenTheSurfaceIsScopedAwayFromIt() {

        final AdapterPlan scoped = GrpcFixtures.planOf(new GrpcDirective("", "", EnumSet.of(GrpcOperation.FIND_BY_ID)));

        assertThat(proto(single(scoped))).contains(ID_RPC).doesNotContain(BY_BUSINESS_KEY);
        assertThat(service(single(scoped))).doesNotContain("findByBusinessKey");
    }

    @Test
    void shouldPublishTheLookupAloneWhenTheSurfaceIsScopedToIt() {

        final AdapterPlan scoped
            = GrpcFixtures.planOf(new GrpcDirective("", "", EnumSet.of(GrpcOperation.FIND_BY_BUSINESS_KEY)));

        assertThat(proto(single(scoped))).contains(RPC).doesNotContain(ID_RPC).doesNotContain("rpc ListOrders");
    }

    @Test
    void shouldCarryOneTypedFieldPerKeyPropertyWhenTheKeyIsCompound() {

        final String proto = proto(compound(GrpcFixtures.fullPlan()));

        assertThat(proto)
            .contains("message GetOrderByBusinessKeyRequest {\n  string region = 1;\n  string issuer_id = 2;\n"
                + "  int32 sequence = 3;\n}");
    }

    @Test
    void shouldDecodeTheKeyAndLookItUpWhenBlocking() {

        final String source = service(single(GrpcFixtures.fullPlan()));

        assertThat(source).contains("public void getOrderByBusinessKey(final GetOrderByBusinessKeyRequest request,")
            .contains(SINGLE_DECODE)
            .contains(BLOCKING_LOOKUP);
    }

    @Test
    void shouldAnswerTheFoundRowAsTheEntityMessageWhenBlocking() {

        final String source = service(single(GrpcFixtures.fullPlan()));

        assertThat(source).contains("GetOrderByBusinessKeyResponse.newBuilder().setEntity(toMessage(result)).build()");
    }

    @Test
    void shouldAssembleTheOrderedMapWhenTheKeyIsCompound() {

        final String source = service(compound(GrpcFixtures.fullPlan()));

        assertThat(source).contains("final Map<String, Object> businessKey = new LinkedHashMap<>();")
            .contains("businessKey.put(\"region\", GrpcBusinessKeyCodec.parse(\"region\", request.getRegion(), "
                + "text -> text));")
            .contains("businessKey.put(\"issuerId\", GrpcBusinessKeyCodec.parse(\"issuer_id\", request.getIssuerId(), "
                + "text -> UUID.fromString(text)));")
            .contains("businessKey.put(\"sequence\", request.getSequence());")
            .contains(BLOCKING_LOOKUP);
    }

    @Test
    void shouldNarrowIntegerFieldWhenKeyPropertyIsShort() {

        final EntityMetadata metadata = GrpcFixtures.keyed(GrpcFixtures.fullPlan(),
            List.of(GrpcFixtures.propertyOf(LEVEL, ClassName.get(Short.class))), key(LEVEL, ClassName.get(Short.class)),
            DtoTypology.SAME);

        // protobuf has no 16 bit integer: the int field would not compile against a Short key.
        assertThat(service(metadata)).contains("final Short businessKey = (short) request.getLevel();");
    }

    @Test
    void shouldPumpLookupAsUnaryReadWhenReactive() {

        final String source = service(single(GrpcFixtures.reactivePlan()));

        assertThat(source).contains(SINGLE_DECODE).contains(REACTIVE_LOOKUP).doesNotContain(BLOCKING_LOOKUP);
    }

    @Test
    void shouldGuardTheKeyDecodingWhenReactive() {

        final String source = service(single(GrpcFixtures.reactivePlan()));

        // A malformed key throws on the calling thread, before any publisher exists.
        assertThat(source).contains("catch (RuntimeException failure)");
    }

    @Test
    void shouldRequireTheReadRolesWhenTheEntityIsSecured() {

        final SecurityRoleMatrix matrix = new SecurityRoleMatrix(List.of(AUDITOR), List.of("CLERK"), List.of());

        assertThat(GrpcAccessRulesEmitter.rolesFor(GrpcOperation.FIND_BY_BUSINESS_KEY, matrix))
            .containsExactly(AUDITOR);
    }

    @Test
    void shouldNameTheProcedureAfterTheEntityWhenPublished() {

        final GrpcSurface surface = new GrpcSurface(single(GrpcFixtures.fullPlan()));

        assertThat(surface.procedureName(GrpcOperation.FIND_BY_BUSINESS_KEY)).isEqualTo("GetOrderByBusinessKey");
        assertThat(surface.carries(GrpcOperation.FIND_BY_BUSINESS_KEY)).isTrue();
    }

    private static EntityMetadata single(final AdapterPlan plan) {

        return GrpcFixtures.keyed(plan, List.of(GrpcFixtures.scalarProperty()),
            key(REFERENCE, ClassName.get(String.class)), DtoTypology.SAME);
    }

    private static EntityMetadata compound(final AdapterPlan plan) {

        final TypeName text = ClassName.get(String.class);
        final ClassName uuid = ClassName.get(UUID.class);
        final TypeName number = TypeName.INT;

        return GrpcFixtures.keyed(plan,
            List.of(GrpcFixtures.propertyOf(REGION, ClassName.get(String.class)), GrpcFixtures.propertyOf(ISSUER, uuid),
                GrpcFixtures.propertyOf(SEQUENCE, ClassName.get(Integer.class))),
            BusinessKeyField.of(List.of(new BusinessKeyField.Component(REGION, text),
                new BusinessKeyField.Component(ISSUER, uuid), new BusinessKeyField.Component(SEQUENCE, number))),
            DtoTypology.SAME);
    }

    private static BusinessKeyField key(final String field, final TypeName type) {

        return BusinessKeyField.of(List.of(new BusinessKeyField.Component(field, type)));
    }

    private static String proto(final EntityMetadata metadata) {

        return new GrpcProtoRenderer(metadata).render();
    }

    private static String service(final EntityMetadata metadata) {

        return new GrpcServiceClassGenerator(metadata, PROCESSOR).generate().toString();
    }
}
