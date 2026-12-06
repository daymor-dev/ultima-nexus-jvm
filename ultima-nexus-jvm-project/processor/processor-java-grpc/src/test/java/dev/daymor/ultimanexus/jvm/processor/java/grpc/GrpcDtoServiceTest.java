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

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.FieldSpec;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.TypeName;
import com.squareup.javapoet.TypeSpec;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.annotation.GrpcOperation;
import dev.daymor.ultimanexus.jvm.processor.common.DtoConfig;
import dev.daymor.ultimanexus.jvm.processor.common.DtoTypology;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.AdapterPlan;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.GrpcDirective;
import dev.daymor.ultimanexus.jvm.processor.common.bulk.BulkConfig;
import dev.daymor.ultimanexus.jvm.processor.common.spi.TransportBindingExtensions;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Tests the structure of a gRPC service generated over a DTO topology: its
 * injected mappers, the conversions between protobuf messages and the wire
 * records, and how each procedure threads a payload through them.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class GrpcDtoServiceTest {

    /** The processor name forwarded to {@code @Generated}. */
    private static final String PROCESSOR = "com.example.StackProcessor";

    /** The read-only property the response alone carries. */
    private static final String STATUS_FIELD = "status";

    /** The write-only property the request alone carries. */
    private static final String SECRET_FIELD = "secret";

    /** The primitive property both records carry. */
    private static final String QUANTITY_FIELD = "quantity";

    /** The generated conversion from a message to the request record. */
    private static final String TO_REQUEST_BODY = "toRequestBody";

    /** The generated mapping from the request record to the use-case model. */
    private static final String TO_MODEL = "toModel";

    /** The generated mapping from the use-case model to the response record. */
    private static final String TO_RESPONSE_BODY = "toResponseBody";

    /** The generated conversion from the response record to a message. */
    private static final String TO_MESSAGE = "toMessage";

    /** The update procedure's generated method. */
    private static final String UPDATE_ORDER = "updateOrder";

    /** The id injection a blocking update applies when the request record omits the identifier. */
    private static final String ID_INJECTION = "toBuilder().id(id)";

    /** The name JavaPoet gives every constructor. */
    private static final String CONSTRUCTOR = "<init>";

    /** The injected use-case service field. */
    private static final String SERVICE = "service";

    /** The injected application validator field. */
    private static final String VALIDATOR = "validator";

    /** The injected DTO mapper field. */
    private static final String DTO_MAPPER = "dtoMapper";

    /** The injected entity mapper field. */
    private static final String ENTITY_MAPPER = "entityMapper";

    /** The protobuf message the payload travels as. */
    private static final ClassName MESSAGE = ClassName.get("com.example.grpc", GrpcFixtures.ENTITY_NAME);

    /** The SPLIT request record. */
    private static final ClassName REQUEST = ClassName.get(GrpcFixtures.PACKAGE_NAME, "OrderRequest");

    /** The SPLIT response record. */
    private static final ClassName RESPONSE = ClassName.get(GrpcFixtures.PACKAGE_NAME, "OrderResponse");

    /** The SINGLE unified record. */
    private static final ClassName DTO = ClassName.get(GrpcFixtures.PACKAGE_NAME, "OrderDto");

    /** The generated persistence type. */
    private static final ClassName ENTITY = ClassName.get(GrpcFixtures.PACKAGE_NAME, "OrderEntity");

    /** The enum the read-only status is declared as. */
    private static final ClassName STATUS_TYPE = ClassName.get(GrpcFixtures.PACKAGE_NAME, "Status");

    private static PropertyDescriptor id() {

        return GrpcFixtures.propertyOf(GrpcWireShape.ID_COMPONENT, ClassName.get(UUID.class));
    }

    private static PropertyDescriptor quantity() {

        return new PropertyDescriptor(QUANTITY_FIELD, TypeName.INT, List.of(), false, false, false, null);
    }

    private static PropertyDescriptor status() {

        return new PropertyDescriptor(STATUS_FIELD, STATUS_TYPE, List.of(), true, false, false, null);
    }

    private static PropertyDescriptor secret() {

        return GrpcFixtures.propertyOf(SECRET_FIELD, ClassName.get(String.class));
    }

    private static PropertyDescriptor customer() {

        return GrpcFixtures.relationshipProperty(RelationshipDescriptor.Type.MANY_TO_ONE, "");
    }

    private static List<PropertyDescriptor> properties() {

        return List.of(GrpcFixtures.scalarProperty(), quantity(), status(), secret(), customer());
    }

    private static GrpcWireShape splitWire() {

        return GrpcWireShape.of(
            new GrpcWireRecord(REQUEST, List.of(GrpcFixtures.scalarProperty(), quantity(), secret(), customer())),
            new GrpcWireRecord(RESPONSE,
                List.of(id(), GrpcFixtures.scalarProperty(), quantity(), status(), customer())));
    }

    private static GrpcWireShape singleWire() {

        final GrpcWireRecord single = new GrpcWireRecord(DTO,
            List.of(id(), GrpcFixtures.scalarProperty(), quantity(), status(), secret(), customer()));
        return GrpcWireShape.of(single, single);
    }

    private static TypeSpec generate(final AdapterPlan plan, final DtoTypology typology, final GrpcWireShape wire) {

        final EntityMetadata metadata = GrpcFixtures.topology(plan, properties(), typology, DtoConfig.DEFAULT);
        return new GrpcServiceClassGenerator(metadata, PROCESSOR, TransportBindingExtensions.empty(),
            BulkConfig.disabled(), wire).generate().typeSpec;
    }

    private static TypeSpec split() {

        return generate(GrpcFixtures.fullPlan(), GrpcFixtures.splitTypology(), splitWire());
    }

    private static TypeSpec reactiveSplit() {

        return generate(GrpcFixtures.reactivePlan(), GrpcFixtures.splitTypology(), splitWire());
    }

    private static MethodSpec method(final TypeSpec type, final String name) {

        return type.methodSpecs.stream().filter(candidate -> candidate.name.equals(name)).findFirst().orElseThrow();
    }

    private static String code(final TypeSpec type, final String name) {

        return method(type, name).code.toString();
    }

    private static List<TypeName> parameterTypes(final MethodSpec method) {

        return method.parameters.stream().map(parameter -> parameter.type).toList();
    }

    @Nested
    class Blocking {

        @Test
        void shouldInjectTheValidatorAndOnlyTheDtoMapperAfterTheService() {

            final TypeSpec service = split();

            assertThat(service.fieldSpecs).extracting(field -> field.name)
                .contains(DTO_MAPPER)
                .doesNotContain(ENTITY_MAPPER);
            assertThat(method(service, CONSTRUCTOR).parameters).extracting(parameter -> parameter.name)
                .containsExactly(SERVICE, VALIDATOR, DTO_MAPPER);
        }

        @Test
        void shouldBuildTheRequestRecordFromEveryComponentItDeclaresInOrder() {

            final MethodSpec toRequestBody = method(split(), TO_REQUEST_BODY);

            assertThat(toRequestBody.returnType).isEqualTo(REQUEST);
            assertThat(parameterTypes(toRequestBody)).containsExactly(MESSAGE);
            // The link is passed as absent: a write names it through the related entity's own surface.
            assertThat(toRequestBody.code.toString()).isEqualTo("return new com.example.OrderRequest("
                + "payload.getReference().isEmpty() ? null : payload.getReference(), payload.getQuantity(), "
                + "payload.getSecret().isEmpty() ? null : payload.getSecret(), null);\n");
        }

        @Test
        void shouldMapTheRequestThroughTheDtoMapperAndReportRefusalAsDomainInvariant() {

            final MethodSpec toModel = method(split(), TO_MODEL);

            assertThat(toModel.returnType).isEqualTo(GrpcFixtures.sourceType());
            assertThat(parameterTypes(toModel)).containsExactly(REQUEST);
            assertThat(toModel.code.toString()).contains("return dtoMapper.toDomain(body);")
                .contains("IllegalArgumentException invariant)")
                .contains("DomainInvariantException(invariant.getMessage(), invariant)");
        }

        @Test
        void shouldAnswerThroughTheResponseRecordWhenReading() {

            final TypeSpec service = split();

            assertThat(method(service, TO_RESPONSE_BODY).returnType).isEqualTo(RESPONSE);
            assertThat(code(service, TO_RESPONSE_BODY)).isEqualTo("return dtoMapper.toResponse(result);\n");
            assertThat(code(service, "getOrder")).contains("final com.example.Order result = service.findById(id);")
                .contains(".setEntity(toMessage(toResponseBody(result)))");
        }

        @Test
        void shouldInjectThePathIdentifierOntoTheDomainWhenTheRequestOmitsIt() {

            final String update = code(split(), UPDATE_ORDER);

            assertThat(update).contains("toRequestBody(payload)")
                .contains("final com.example.Order model = toModel(body).toBuilder().id(id).build();")
                .contains("service.updateById(id, model)");
        }

        @Test
        void shouldWriteTheProcedureIdentifierIntoTheRecordWhenTheTopologyIsSingle() {

            final TypeSpec service = generate(GrpcFixtures.fullPlan(), GrpcFixtures.singleTypology(), singleWire());

            assertThat(code(service, UPDATE_ORDER))
                .contains("toRequestBody(payload.toBuilder().setId(request.getId()).build())")
                .contains("final com.example.Order model = toModel(body);")
                .doesNotContain(ID_INJECTION);
            assertThat(code(service, TO_RESPONSE_BODY)).isEqualTo("return dtoMapper.toDto(result);\n");
        }
    }

    @Nested
    class Reactive {

        @Test
        void shouldInjectTheValidatorAndBothMappersAfterTheService() {

            assertThat(method(reactiveSplit(), CONSTRUCTOR).parameters).extracting(parameter -> parameter.name)
                .containsExactly(SERVICE, VALIDATOR, DTO_MAPPER, ENTITY_MAPPER);
        }

        @Test
        void shouldCarryTheDomainOnToTheEntityTheReactiveUseCaseWorksOn() {

            final TypeSpec service = reactiveSplit();

            assertThat(method(service, TO_MODEL).returnType).isEqualTo(ENTITY);
            assertThat(code(service, TO_MODEL)).contains("return entityMapper.toEntity(dtoMapper.toDomain(body));");
            assertThat(code(service, TO_RESPONSE_BODY))
                .isEqualTo("return dtoMapper.toResponse(entityMapper.toDomain(result));\n");
        }

        @Test
        void shouldPassTheIdentifierAlongsideRatherThanInjectItWhenUpdating() {

            final String update = code(reactiveSplit(), UPDATE_ORDER);

            assertThat(update).contains("final com.example.OrderEntity model = toModel(body);")
                .doesNotContain(ID_INJECTION)
                .contains("result -> com.example.grpc.UpdateOrderResponse.newBuilder()"
                    + ".setEntity(toMessage(toResponseBody(result))).build()");
        }
    }

    @Nested
    class Conversions {

        @Test
        void shouldReadEveryResponseComponentAndNoWriteOnlyOne() {

            final MethodSpec toMessage = method(split(), TO_MESSAGE);

            assertThat(parameterTypes(toMessage)).containsExactly(RESPONSE);
            assertThat(toMessage.code.toString()).contains("message.setId(")
                .contains("if (response.reference() != null)")
                .contains("message.setQuantity(response.quantity());")
                .contains("String.valueOf(response.status())")
                .doesNotContain(SECRET_FIELD)
                .doesNotContain("customer");
        }

        @Test
        void shouldParseAnEnumFromItsNameWhenTheRecordCarriesOne() {

            final String toRequestBody
                = code(generate(GrpcFixtures.fullPlan(), GrpcFixtures.singleTypology(), singleWire()), TO_REQUEST_BODY);

            assertThat(toRequestBody)
                .contains("payload.getStatus().isEmpty() ? null : com.example.Status.valueOf(payload.getStatus())");
        }

        @Test
        void shouldEmitNoInboundConversionWhenOnlyReadsArePublished() {

            final AdapterPlan readsOnly = GrpcFixtures
                .planOf(new GrpcDirective("", "", EnumSet.of(GrpcOperation.FIND_BY_ID, GrpcOperation.FIND_ALL)));

            final TypeSpec service = generate(readsOnly, GrpcFixtures.splitTypology(), splitWire());

            assertThat(service.methodSpecs).extracting(candidate -> candidate.name)
                .contains(TO_MESSAGE, TO_RESPONSE_BODY)
                .doesNotContain(TO_REQUEST_BODY, TO_MODEL);
        }

        @Test
        void shouldRefuseTheEntityShapeForAnEntityDeclaringTopology() {

            final EntityMetadata metadata = GrpcFixtures.topology(GrpcFixtures.fullPlan(), properties(),
                GrpcFixtures.splitTypology(), DtoConfig.DEFAULT);

            assertThatThrownBy(() -> new GrpcSurface(metadata, BulkConfig.disabled(), GrpcWireShape.entity()))
                .isInstanceOf(IllegalArgumentException.class);
        }

        @Test
        void shouldKeepTheInjectedMapperPrivateAndFinal() {

            final FieldSpec mapper
                = split().fieldSpecs.stream().filter(field -> DTO_MAPPER.equals(field.name)).findFirst().orElseThrow();

            assertThat(mapper.type).isEqualTo(ClassName.get(GrpcFixtures.PACKAGE_NAME, "OrderDtoMapper"));
            assertThat(mapper.modifiers).contains(Modifier.PRIVATE, Modifier.FINAL);
        }
    }
}
