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

import java.util.EnumSet;
import java.util.List;
import java.util.Map;

import com.squareup.javapoet.ClassName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.annotation.BulkDeliverySemantic;
import dev.daymor.ultimanexus.jvm.annotation.CrudOperation;
import dev.daymor.ultimanexus.jvm.annotation.CsrfMode;
import dev.daymor.ultimanexus.jvm.annotation.GraphQlOperation;
import dev.daymor.ultimanexus.jvm.processor.common.BusinessKeyField;
import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.DtoContext;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.InheritanceInfo;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceConfig;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceFlags;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.SourceKind;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.AdapterPlan;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.GraphQlDirective;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.InputAdapterKind;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.OutputAdapterKind;
import dev.daymor.ultimanexus.jvm.processor.common.querying.QueryConfig;
import dev.daymor.ultimanexus.jvm.processor.common.security.SecurityConfig;
import dev.daymor.ultimanexus.jvm.processor.common.security.SecurityCorsConfig;
import dev.daymor.ultimanexus.jvm.processor.common.security.SecurityPreAuthConfig;
import dev.daymor.ultimanexus.jvm.processor.common.security.SecurityRoleMatrix;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for the role guard and the reactive shape of the resolver
 * {@link GraphQlControllerClassGenerator} emits.
 *
 * <p>
 * The guard is what holds a secured entity's role matrix over GraphQL, and
 * on the reactive stack it holds only because every resolver returns a
 * publisher: reactive method security evaluates a guard when the returned
 * publisher is subscribed, never on a method returning a plain value.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class GraphQlControllerGuardAndReactiveTest {

    /** Source package of the showcase entity. */
    private static final String PACKAGE_NAME = "com.example";

    /** Source simple name of the showcase entity. */
    private static final String ENTITY_NAME = "Order";

    /** The UUID id type the showcase entity is keyed by. */
    private static final ClassName UUID_TYPE = ClassName.get("java.util", "UUID");

    /** The property of the one-property key. */
    private static final String REFERENCE = "reference";

    /** The one-property key. */
    private static final BusinessKeyField SINGLE_KEY
        = BusinessKeyField.of(List.of(new BusinessKeyField.Component(REFERENCE, ClassName.get(String.class))));

    /** The compound key. */
    private static final BusinessKeyField COMPOUND_KEY
        = BusinessKeyField.of(List.of(new BusinessKeyField.Component(REFERENCE, ClassName.get(String.class)),
            new BusinessKeyField.Component("revision", ClassName.get(Integer.class))));

    /** The role the showcase entity's reads require. */
    private static final String READER = "READER";

    /** The role the showcase entity's writes require. */
    private static final String WRITER = "WRITER";

    @Test
    void shouldGuardEveryQueryAndMutationWithTheirOperationsRoles() {

        final String code = generate(OutputAdapterKind.JPA, secured());

        assertThat(code).as("reads admit the read roles").contains("@PreAuthorize(\"hasAnyRole('READER')\")");
        assertThat(code).as("writes admit the write roles").contains("@PreAuthorize(\"hasAnyRole('WRITER')\")");
    }

    @Test
    void shouldLeaveAnUnsecuredEntityUnguarded() {

        final String code = generate(OutputAdapterKind.JPA, SecurityConfig.disabled());

        assertThat(code).doesNotContain("@PreAuthorize");
    }

    @Test
    void shouldAnswerEveryQueryWithPublisherOnTheReactiveStack() {

        final String code = generate(OutputAdapterKind.R2DBC, SecurityConfig.disabled());

        assertThat(code).contains("public Mono<OrderEntity> order(")
            .contains("return ReactorFlow.toMono(service.findById(id))")
            .contains("public Mono<Connection<OrderEntity>> orders(")
            .contains("ReactorFlow.toMono(service.findAllPage(criteria, query)).map(connectionAssembler::assemble)");
    }

    @Test
    void shouldAnswerEveryMutationWithPublisherOnTheReactiveStack() {

        final String code = generate(OutputAdapterKind.R2DBC, SecurityConfig.disabled());

        assertThat(code).contains("return ReactorFlow.toMono(service.save(model))")
            .contains("return ReactorFlow.toMono(service.updateById(id, model))")
            .contains("public Mono<Boolean> deleteOrder(")
            .contains("return ReactorFlow.toMono(service.deleteById(id)).thenReturn(true)");
    }

    @Test
    void shouldGuardThePublisherReturningResolversOnTheReactiveStack() {

        final String code = generate(OutputAdapterKind.R2DBC, secured());

        assertThat(code).contains("@PreAuthorize(\"hasAnyRole('READER')\")\n    public Mono<OrderEntity> order(");
    }

    @Test
    void shouldResolveTheReadByBusinessKeyFromOneArgumentPerKeyProperty() {

        final String code = generate(OutputAdapterKind.JPA, SecurityConfig.disabled(), COMPOUND_KEY);

        assertThat(code).contains("public OrderEntity orderByBusinessKey(@Argument final String reference,")
            .contains("@Argument final Integer revision)")
            .contains("businessKey.put(\"" + REFERENCE + "\", reference);")
            .contains("businessKey.put(\"revision\", revision);")
            .contains("return service.findByBusinessKey(businessKey);");
    }

    @Test
    void shouldPassTheValueOfOnePropertyKeyStraightToTheService() {

        final String code = generate(OutputAdapterKind.JPA, SecurityConfig.disabled(), SINGLE_KEY);

        assertThat(code).contains("public OrderEntity orderByBusinessKey(@Argument final String reference)")
            .contains("return service.findByBusinessKey(reference);");
    }

    @Test
    void shouldGuardTheReadByBusinessKeyWithTheReadRoles() {

        final String code = generate(OutputAdapterKind.JPA, secured(), SINGLE_KEY);

        assertThat(code)
            .contains("@PreAuthorize(\"hasAnyRole('READER')\")\n    public OrderEntity orderByBusinessKey(");
    }

    @Test
    void shouldAnswerTheReadByBusinessKeyWithPublisherOnTheReactiveStack() {

        final String code = generate(OutputAdapterKind.R2DBC, SecurityConfig.disabled(), SINGLE_KEY);

        assertThat(code).contains("public Mono<OrderEntity> orderByBusinessKey(")
            .contains("return ReactorFlow.toMono(service.findByBusinessKey(reference))");
    }

    @Test
    void shouldResolveNoReadByBusinessKeyWhenTheEntityDeclaresNone() {

        assertThat(generate(OutputAdapterKind.JPA, SecurityConfig.disabled())).doesNotContain("BusinessKey");
    }

    private static SecurityConfig secured() {

        return new SecurityConfig(true, new SecurityRoleMatrix(List.of(READER), List.of(WRITER), List.of(WRITER)),
            SecurityPreAuthConfig.none(), false, CsrfMode.DISABLED, SecurityCorsConfig.inherit(), Map.of());
    }

    private static String generate(final OutputAdapterKind store, final SecurityConfig security) {

        return generate(store, security, BusinessKeyField.NONE);
    }

    private static
        String generate(final OutputAdapterKind store, final SecurityConfig security, final BusinessKeyField key) {

        final AdapterPlan plan = new AdapterPlan(EnumSet.of(InputAdapterKind.GRAPHQL), EnumSet.of(store),
            EnumSet.noneOf(CrudOperation.class), BulkDeliverySemantic.ATOMIC, null, null, null, null, null, null, null,
            new GraphQlDirective("", EnumSet.noneOf(GraphQlOperation.class), true));
        final DtoContext defaults = DtoContext.DEFAULT;
        final EntityMetadata metadata = EntityMetadata.builder()
            .naming(PACKAGE_NAME, ENTITY_NAME, ClassName.get(PACKAGE_NAME, ENTITY_NAME),
                ClassName.get(PACKAGE_NAME, ENTITY_NAME + "Entity"))
            .idTypeInfo(UUID_TYPE, UUID_TYPE)
            .propertyCatalog(List.<PropertyDescriptor>of(), List.of())
            .api(CrudOperationSet.all(), "/orders")
            .persistence("orders", SourceKind.RECORD, PersistenceFlags.NONE, new InheritanceInfo("NONE", "dtype", ""),
                PersistenceConfig.EMPTY)
            .dtoContext(new DtoContext(defaults.dtoConfig(), defaults.naming(), security, defaults.observedConfig(),
                defaults.loggedConfig(), defaults.cachedConfig(), defaults.eventsConfig()))
            .adapterPlan(plan)
            .businessKey(key)
            .build();
        return new GraphQlControllerClassGenerator(metadata, QueryConfig.disabled(), "test.Processor").generate()
            .toString();
    }
}
