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
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.JavaFile;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.TypeName;
import com.squareup.javapoet.TypeSpec;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import dev.daymor.ultimanexus.jvm.annotation.BulkDeliverySemantic;
import dev.daymor.ultimanexus.jvm.annotation.CrudOperation;
import dev.daymor.ultimanexus.jvm.processor.common.BusinessKeyField;
import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.InheritanceInfo;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceConfig;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceFlags;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.SourceKind;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.AdapterPlan;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.InputAdapterKind;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.OutputAdapterKind;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link MessageLookupBeans}: when the messaging surface carries the lookup, the request/reply function
 * it declares on the blocking and the reactive stack, and that the generated bean compiles.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class MessageLookupBeansTest {

    /** The entity's simple name. */
    private static final String ENTITY = "Dispatch";

    /** The first key property. */
    private static final String REGION = "region";

    /** The second key property. */
    private static final String SERIAL = "serial";

    /** The text type. */
    private static final ClassName TEXT = ClassName.get(String.class);

    /** The integer type. */
    private static final ClassName INTEGER = ClassName.get(Integer.class);

    /** The key type of a compound key's service. */
    private static final String MAP_KEY = "java.util.Map<String, Object>";

    /** The key type of a one-property key's service. */
    private static final String TEXT_KEY = "String";

    @Test
    void shouldNameBeanAfterEntityWhenItDeclaresKey() {

        assertThat(MessageLookupBeans.carried(single(blockingPlan(Set.of())))).isTrue();
        assertThat(MessageLookupBeans.beanName(single(blockingPlan(Set.of())))).isEqualTo("dispatchFindByBusinessKey");
    }

    @Test
    void shouldNotCarryTheLookupWhenTheEntityDeclaresNoKey() {

        assertThat(MessageLookupBeans.carried(keyed(blockingPlan(Set.of()), BusinessKeyField.NONE, List.of())))
            .isFalse();
    }

    @Test
    void shouldNotCarryTheLookupWhenTheSurfaceIsScopedToWrites() {

        assertThat(MessageLookupBeans.carried(single(blockingPlan(Set.of(CrudOperation.SAVE))))).isFalse();
    }

    @Test
    void shouldCarryTheLookupWhenTheSurfaceIsScopedToTheReadOfOneRow() {

        assertThat(MessageLookupBeans.carried(single(blockingPlan(Set.of(CrudOperation.FIND_BY_ID))))).isTrue();
    }

    @Test
    void shouldAnswerThroughTheServiceAsTheMessagingPrincipalWhenBlocking() {

        final String code = render(MessageLookupBeans.blocking(single(blockingPlan(Set.of()))));

        assertThat(code).contains("Function<Message<LookupRequest>, Message<LookupReply>> dispatchFindByBusinessKey(")
            .contains("new MessageLookupDispatcher<String, DispatchEntity>(serializer, DispatchEntity.class,")
            .contains("model -> model.getRegion()")
            .contains("\"DispatchEntity\", service")
            .contains("principal.getIfAvailable(MessagingPrincipal::anonymous)")
            .contains(".function()");
    }

    @Test
    void shouldReadOrderedMapOfCompoundKeyWhenBlocking() {

        final String code = render(MessageLookupBeans.blocking(compound(blockingPlan(Set.of()))));

        assertThat(code).contains("key.put(\"region\", model.getRegion())")
            .contains("key.put(\"serial\", model.getSerial())")
            .contains("if (model.getRegion() == null)");
    }

    @Test
    void shouldPumpThePublisherWhenReactive() {

        final String code = render(MessageLookupBeans.reactive(single(reactivePlan())));

        assertThat(code).contains("ReactiveMessageLookupDispatcher<String, DispatchEntity>")
            .contains("key -> service.findByBusinessKey(key)")
            .contains("new ReactiveInboundActing(");
    }

    @Test
    void shouldCompileBlockingBeanOfOnePropertyKey(@TempDir final Path directory) throws IOException {

        final EntityMetadata metadata = single(blockingPlan(Set.of()));

        assertThat(
            MessageLookupStubs.errors(directory, MessageLookupBeans.blocking(metadata), metadata, TEXT_KEY, false))
            .isEmpty();
    }

    @Test
    void shouldCompileBlockingBeanOfCompoundKey(@TempDir final Path directory) throws IOException {

        final EntityMetadata metadata = compound(blockingPlan(Set.of()));

        assertThat(
            MessageLookupStubs.errors(directory, MessageLookupBeans.blocking(metadata), metadata, MAP_KEY, false))
            .isEmpty();
    }

    @Test
    void shouldCompileReactiveBeanOfCompoundKey(@TempDir final Path directory) throws IOException {

        final EntityMetadata metadata = compound(reactivePlan());

        assertThat(MessageLookupStubs.errors(directory, MessageLookupBeans.reactive(metadata), metadata, MAP_KEY, true))
            .isEmpty();
    }

    @Test
    void shouldReportTypeErrorWhenTheServiceTakesAnotherKeyType(@TempDir final Path directory) throws IOException {

        final EntityMetadata metadata = compound(blockingPlan(Set.of()));

        // Proves the harness bites: a map handed to a service keyed by a string.
        assertThat(
            MessageLookupStubs.errors(directory, MessageLookupBeans.blocking(metadata), metadata, TEXT_KEY, false))
            .isNotEmpty();
    }

    private static String render(final MethodSpec bean) {

        return JavaFile.builder(MessageLookupStubs.PACKAGE, TypeSpec.classBuilder("Holder").addMethod(bean).build())
            .build()
            .toString();
    }

    private static AdapterPlan blockingPlan(final Set<CrudOperation> scope) {

        return plan(InputAdapterKind.MESSAGING, OutputAdapterKind.JPA, scope);
    }

    private static AdapterPlan reactivePlan() {

        return plan(InputAdapterKind.REACTIVE_MESSAGING, OutputAdapterKind.R2DBC, Set.of());
    }

    private static
        AdapterPlan plan(final InputAdapterKind input, final OutputAdapterKind output, final Set<CrudOperation> scope) {

        final Set<CrudOperation> carried = EnumSet.noneOf(CrudOperation.class);
        carried.addAll(scope);
        return new AdapterPlan(EnumSet.of(input), EnumSet.of(output), carried, BulkDeliverySemantic.ATOMIC);
    }

    private static EntityMetadata single(final AdapterPlan plan) {

        return keyed(plan, BusinessKeyField.of(List.of(new BusinessKeyField.Component(REGION, TEXT))),
            List.of(property(REGION, TEXT)));
    }

    private static EntityMetadata compound(final AdapterPlan plan) {

        return keyed(plan,
            BusinessKeyField.of(
                List.of(new BusinessKeyField.Component(REGION, TEXT), new BusinessKeyField.Component(SERIAL, INTEGER))),
            List.of(property(REGION, TEXT), property(SERIAL, INTEGER)));
    }

    private static PropertyDescriptor property(final String name, final TypeName type) {

        return new PropertyDescriptor(name, type, List.of(), false, false, false, null);
    }

    private static EntityMetadata keyed(
        final AdapterPlan plan, final BusinessKeyField key, final List<PropertyDescriptor> properties) {

        final ClassName uuid = ClassName.get(UUID.class);

        return EntityMetadata.builder()
            .naming(MessageLookupStubs.PACKAGE, ENTITY, ClassName.get(MessageLookupStubs.PACKAGE, ENTITY),
                ClassName.get(MessageLookupStubs.PACKAGE, ENTITY + "Entity"))
            .idTypeInfo(uuid, uuid)
            .propertyCatalog(properties, List.of())
            .api(CrudOperationSet.all(), "/dispatches")
            .persistence("dispatch", SourceKind.RECORD, PersistenceFlags.NONE, new InheritanceInfo("NONE", "dtype", ""),
                PersistenceConfig.EMPTY)
            .adapterPlan(plan)
            .businessKey(key)
            .build();
    }
}
