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
import dev.daymor.ultimanexus.jvm.processor.common.DtoConfig;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.ValidationGroupsConfig;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.AdapterPlan;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.GrpcDirective;
import dev.daymor.ultimanexus.jvm.processor.common.bulk.BulkConfig;
import dev.daymor.ultimanexus.jvm.processor.common.spi.TransportBindingExtensions;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tests that a generated gRPC service validates the body the REST
 * controller validates, against the same groups, before the use case is
 * called.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class GrpcValidationTest {

    /** The processor name forwarded to {@code @Generated}. */
    private static final String PROCESSOR = "com.example.StackProcessor";

    /** The request body the generated service validates. */
    private static final String REQUEST_BODY_ARG = "toRequestBody(payload), ";

    /** The rendered call validating a body. */
    private static final String VALIDATED
        = "dev.daymor.ultimanexus.jvm.infrastructure.validation.BeanValidation" + ".validated(validator, ";

    /** The rendered default group. */
    private static final String DEFAULT = "jakarta.validation.groups.Default.class";

    /** The rendered create-only framework group. */
    private static final String REQUIRED_ON_CREATE
        = "dev.daymor.ultimanexus.jvm.application.contract.writable.RequiredOnCreate.class";

    /** The group every write of the declaring entity is validated against. */
    private static final String ON_WRITE = "com.example.OnWrite";

    /** The group only a create of the declaring entity is validated against. */
    private static final String ON_CREATE = "com.example.OnCreate";

    /** The group only a replacement of the declaring entity is validated against. */
    private static final String ON_REPLACE = "com.example.OnReplace";

    /** The create procedure's generated method. */
    private static final String CREATE_ORDER = "createOrder";

    /** The update procedure's name. */
    private static final String UPDATE_ORDER = "updateOrder";

    /** Turns a group's name into the class literal the procedure names it by. */
    private static final String CLASS_LITERAL = ".class";

    /** The application validator field. */
    private static final String VALIDATOR = "validator";

    private static GrpcWireShape splitWire() {

        return GrpcWireShape.of(
            new GrpcWireRecord(ClassName.get(GrpcFixtures.PACKAGE_NAME, "OrderRequest"),
                List.of(GrpcFixtures.scalarProperty())),
            new GrpcWireRecord(ClassName.get(GrpcFixtures.PACKAGE_NAME, "OrderResponse"),
                List.of(GrpcFixtures.scalarProperty())));
    }

    private static TypeSpec mapped(final AdapterPlan plan) {

        final EntityMetadata metadata = GrpcFixtures.topology(plan, List.of(GrpcFixtures.scalarProperty()),
            GrpcFixtures.splitTypology(), DtoConfig.DEFAULT);
        return new GrpcServiceClassGenerator(metadata, PROCESSOR, TransportBindingExtensions.empty(),
            BulkConfig.disabled(), splitWire()).generate().typeSpec;
    }

    private static String code(final TypeSpec type, final String name) {

        return type.methodSpecs.stream()
            .filter(candidate -> candidate.name.equals(name))
            .findFirst()
            .map(method -> method.code.toString())
            .orElseThrow();
    }

    private static EntityMetadata declaringGroups() {

        final DtoConfig config = new DtoConfig(DtoConfig.Mode.SPLIT, DtoConfig.UserSuppliedClasses.NONE,
            new ValidationGroupsConfig(List.of(ON_WRITE), List.of(ON_CREATE), List.of(ON_REPLACE)));
        return GrpcFixtures.topology(GrpcFixtures.fullPlan(), List.of(), GrpcFixtures.splitTypology(), config);
    }

    @Test
    void shouldValidateTheRequestRecordWithTheCreateGroupsWhenCreating() {

        final String create = code(mapped(GrpcFixtures.fullPlan()), CREATE_ORDER);

        assertThat(create).contains("final com.example.OrderRequest body = "
            + VALIDATED
            + REQUEST_BODY_ARG
            + DEFAULT
            + ", "
            + REQUIRED_ON_CREATE
            + ");");
    }

    @Test
    void shouldValidateTheRequestRecordWithTheReplacementGroupsWhenUpdating() {

        final String update = code(mapped(GrpcFixtures.fullPlan()), UPDATE_ORDER);

        assertThat(update).contains(VALIDATED + REQUEST_BODY_ARG + DEFAULT + ");").doesNotContain("RequiredOnCreate");
    }

    @Test
    void shouldValidateAgainstTheGroupsTheEntityDeclares() {

        final TypeSpec service = new GrpcServiceClassGenerator(declaringGroups(), PROCESSOR,
            TransportBindingExtensions.empty(), BulkConfig.disabled(), splitWire()).generate().typeSpec;

        assertThat(code(service, CREATE_ORDER)).as("the same groups, in the same order, as the REST create")
            .contains(String.join(", ", ON_WRITE + CLASS_LITERAL, REQUIRED_ON_CREATE, ON_CREATE + CLASS_LITERAL));
        assertThat(code(service, UPDATE_ORDER)).contains(ON_WRITE + CLASS_LITERAL + ", " + ON_REPLACE + CLASS_LITERAL);
    }

    @Test
    void shouldValidateTheRequestRecordOnTheReactiveStackToo() {

        final String create = code(mapped(GrpcFixtures.reactivePlan()), CREATE_ORDER);

        assertThat(create).contains(VALIDATED + REQUEST_BODY_ARG + DEFAULT + ", " + REQUIRED_ON_CREATE);
    }

    @Test
    void shouldValidateTheBuiltEntityWhenNoTopologyIsDeclared() {

        final TypeSpec service = new GrpcServiceClassGenerator(
            GrpcFixtures.metadata(GrpcFixtures.fullPlan(), List.of(GrpcFixtures.scalarProperty())), PROCESSOR)
            .generate().typeSpec;

        assertThat(code(service, CREATE_ORDER)).contains("final com.example.OrderEntity model = "
            + VALIDATED
            + "builder.build(), "
            + DEFAULT
            + ", "
            + REQUIRED_ON_CREATE
            + ");");
    }

    @Test
    void shouldInjectValidatorOnlyWhenProcedureReceivesPayload() {

        final AdapterPlan readsOnly = GrpcFixtures
            .planOf(new GrpcDirective("", "", EnumSet.of(GrpcOperation.FIND_BY_ID, GrpcOperation.DELETE_BY_ID)));

        final TypeSpec reads = mapped(readsOnly);

        assertThat(reads.fieldSpecs).extracting(field -> field.name).doesNotContain(VALIDATOR);
        assertThat(mapped(GrpcFixtures.fullPlan()).fieldSpecs).extracting(field -> field.type.toString())
            .contains("jakarta.validation.Validator");
    }
}
