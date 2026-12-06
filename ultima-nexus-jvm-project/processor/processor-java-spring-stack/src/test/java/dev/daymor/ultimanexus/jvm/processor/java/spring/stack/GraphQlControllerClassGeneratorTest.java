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

import com.squareup.javapoet.ClassName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.annotation.BulkDeliverySemantic;
import dev.daymor.ultimanexus.jvm.annotation.CrudOperation;
import dev.daymor.ultimanexus.jvm.annotation.GraphQlOperation;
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
import dev.daymor.ultimanexus.jvm.processor.common.event.EventDeliveryPhase;
import dev.daymor.ultimanexus.jvm.processor.common.event.EventOperation;
import dev.daymor.ultimanexus.jvm.processor.common.event.EventsConfig;
import dev.daymor.ultimanexus.jvm.processor.common.querying.QueryConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link GraphQlControllerClassGenerator}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class GraphQlControllerClassGeneratorTest {

    /** Source package of the showcase entity. */
    private static final String PACKAGE_NAME = "com.example";

    /** Source simple name of the showcase entity. */
    private static final String ENTITY_NAME = "Order";

    /** Canonical processor name written to {@code @Generated}. */
    private static final String PROCESSOR_NAME = "test.Processor";

    /** The UUID id type the showcase entity is keyed by. */
    private static final ClassName UUID_TYPE = ClassName.get("java.util", "UUID");

    /** The REST path the entity is also exposed at. */
    private static final String REST_PATH = "/orders";

    /** The base table the entity persists to. */
    private static final String TABLE_BASE = "orders";

    /** The inheritance strategy the showcase entity uses. */
    private static final String INHERITANCE_NONE = "NONE";

    /** The discriminator column of the showcase entity. */
    private static final String DISCRIMINATOR = "dtype";

    /** The annotation marking a query resolver. */
    private static final String QUERY_MAPPING = "@QueryMapping";

    /** The annotation marking a mutation resolver. */
    private static final String MUTATION_MAPPING = "@MutationMapping";

    /** The annotation marking a subscription resolver. */
    private static final String SUBSCRIPTION_MAPPING = "@SubscriptionMapping";

    /** The suffix of the generated entity class. */
    private static final String ENTITY_SUFFIX = "Entity";

    @Test
    void shouldAnnotateTheResolverAsControllerWhenGenerated() {

        final String code = generate(fullPlan());

        assertThat(code).contains("@Controller");
        assertThat(code).contains("class OrderGraphQlController");
    }

    @Test
    void shouldDriveTheSameInputPortAsRestWhenResolvingQuery() {

        final String code = generate(fullPlan());

        // Calling the service rather than a repository is what keeps GraphQL and REST from drifting apart.
        assertThat(code).contains(QUERY_MAPPING);
        assertThat(code).contains("return service.findById(id)");
    }

    @Test
    void shouldEmitTheMutationsWhenTheWritesAreCarried() {

        final String code = generate(fullPlan());

        assertThat(code).contains(MUTATION_MAPPING);
        assertThat(code).contains("return service.save(model)");
        assertThat(code).contains("return service.updateById(id, model)");
        assertThat(code).contains("service.deleteById(id)");
        assertThat(code).as("the built model is checked as a REST body would be, before the use case runs")
            .contains("writeChecks().checkCreate(model);")
            .contains("writeChecks().checkReplace(model);")
            .contains("ObjectProvider<CommandValidator> commandValidators");
    }

    @Test
    void shouldCarryTheIdOnTheModelWhenUpdating() {

        final String code = generate(fullPlan());

        // The framework's update reads the identifier from the model, so passing it only as a separate argument
        // fails at runtime with "Can't update without an ID".
        assertThat(code).contains("builder.id(id)");
    }

    @Test
    void shouldBuildTheModelThroughItsBuilderWhenMutating() {

        final String code = generate(fullPlan());

        // The entity has no public constructor for the engine to bind onto, so the payload binds to the generated
        // input class and the resolver assembles the entity itself.
        assertThat(code).contains("OrderEntity.Builder builder = OrderEntity.builder()");
        assertThat(code).contains("@Argument final OrderGraphQlInput input");
    }

    @Test
    void shouldWithholdTheMutationsWhenScopedToReadsOnly() {

        final GraphQlDirective readsOnly = new GraphQlDirective("", EnumSet.of(GraphQlOperation.FIND_BY_ID), true);

        final String code = generate(planOf(readsOnly));

        assertThat(code).contains(QUERY_MAPPING);
        assertThat(code).doesNotContain(MUTATION_MAPPING).doesNotContain("writeChecks");
    }

    @Test
    void shouldBoundThePageSizeWhenResolvingTheListQuery() {

        final String code = generate(fullPlan());

        // The clamp lives in ConnectionRequest, so an unbounded "first" cannot ask for the whole table.
        assertThat(code).contains("new ConnectionRequest(first, after, last, before)");
        assertThat(code).contains("request.resolvedSize()");
    }

    @Test
    void shouldWithholdTheSubscriptionWhenTheEntityPublishesNoEvent() {

        final String code = generate(fullPlan());

        assertThat(code).doesNotContain(SUBSCRIPTION_MAPPING);
    }

    @Test
    void shouldReadTheTenantThroughTheStringAccessorWhenSubscribing() {

        final String code
            = new GraphQlControllerClassGenerator(eventPublishingMetadata(), QueryConfig.disabled(), PROCESSOR_NAME)
                .generate()
                .toString();

        // getCurrentTenant() returns an Optional; only getCurrentTenantId() yields the String the bridge takes,
        // and a string-matching test would not otherwise notice the emitted code failing to compile.
        assertThat(code).contains(SUBSCRIPTION_MAPPING);
        assertThat(code).contains("tenant.getCurrentTenantId()");
        assertThat(code).doesNotContain("tenant.getCurrentTenant()");
    }

    private static String generate(final AdapterPlan plan) {

        return new GraphQlControllerClassGenerator(metadata(plan), QueryConfig.disabled(), PROCESSOR_NAME).generate()
            .toString();
    }

    private static AdapterPlan fullPlan() {

        return planOf(new GraphQlDirective("", EnumSet.noneOf(GraphQlOperation.class), true));
    }

    private static AdapterPlan planOf(final GraphQlDirective directive) {

        return new AdapterPlan(EnumSet.of(InputAdapterKind.GRAPHQL), EnumSet.of(OutputAdapterKind.JPA),
            EnumSet.noneOf(CrudOperation.class), BulkDeliverySemantic.ATOMIC, null, null, null, null, null, null, null,
            directive);
    }

    private static EntityMetadata eventPublishingMetadata() {

        final EventsConfig events = new EventsConfig(true, EnumSet.allOf(EventOperation.class),
            EventDeliveryPhase.AFTER_COMMIT, false, false);
        final DtoContext context = new DtoContext(DtoContext.DEFAULT.dtoConfig(), DtoContext.DEFAULT.naming(),
            DtoContext.DEFAULT.securityConfig(), DtoContext.DEFAULT.observedConfig(), DtoContext.DEFAULT.loggedConfig(),
            DtoContext.DEFAULT.cachedConfig(), events);

        return EntityMetadata.builder()
            .naming(PACKAGE_NAME, ENTITY_NAME, ClassName.get(PACKAGE_NAME, ENTITY_NAME),
                ClassName.get(PACKAGE_NAME, ENTITY_NAME + ENTITY_SUFFIX))
            .idTypeInfo(UUID_TYPE, UUID_TYPE)
            .propertyCatalog(List.<PropertyDescriptor>of(), List.of())
            .api(CrudOperationSet.all(), REST_PATH)
            .persistence(TABLE_BASE, SourceKind.RECORD, PersistenceFlags.NONE,
                new InheritanceInfo(INHERITANCE_NONE, DISCRIMINATOR, ""), PersistenceConfig.EMPTY)
            .dtoContext(context)
            .adapterPlan(fullPlan())
            .build();
    }

    private static EntityMetadata metadata(final AdapterPlan adapterPlan) {

        return metadata(adapterPlan, List.of());
    }

    private static EntityMetadata metadata(final AdapterPlan adapterPlan, final List<PropertyDescriptor> properties) {

        return EntityMetadata.builder()
            .naming(PACKAGE_NAME, ENTITY_NAME, ClassName.get(PACKAGE_NAME, ENTITY_NAME),
                ClassName.get(PACKAGE_NAME, ENTITY_NAME + ENTITY_SUFFIX))
            .idTypeInfo(UUID_TYPE, UUID_TYPE)
            .propertyCatalog(properties, List.of())
            .api(CrudOperationSet.all(), REST_PATH)
            .persistence(TABLE_BASE, SourceKind.RECORD, PersistenceFlags.NONE,
                new InheritanceInfo(INHERITANCE_NONE, DISCRIMINATOR, ""), PersistenceConfig.EMPTY)
            .adapterPlan(adapterPlan)
            .build();
    }
}
