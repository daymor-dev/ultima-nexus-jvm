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
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.annotation.BulkDeliverySemantic;
import dev.daymor.ultimanexus.jvm.annotation.CrudOperation;
import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadataBuilder;
import dev.daymor.ultimanexus.jvm.processor.common.InheritanceInfo;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceConfig;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceFlags;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.SourceKind;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.AdapterPlan;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.FrontendDirective;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.InputAdapterKind;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.OutputAdapterKind;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link FrontendRestoreAccessorGenerator}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class FrontendRestoreAccessorGeneratorTest {

    /** Source package of the showcase entity. */
    private static final String PACKAGE_NAME = "com.example";

    /** Frontend subpackage the accessor is emitted into. */
    private static final String FRONTEND_PACKAGE = "com.example.frontend";

    /** Source simple name of the showcase entity. */
    private static final String ENTITY_NAME = "Ticket";

    /** Canonical processor name written to {@code @Generated}. */
    private static final String PROCESSOR_NAME = "test.Processor";

    /** The generated accessor simple name. */
    private static final String ACCESSOR_NAME = "TicketFrontendRestoreAccessor";

    /** The UUID id type the showcase entity is keyed by. */
    private static final ClassName UUID_TYPE = ClassName.get("java.util", "UUID");

    /** The inheritance discriminator the builder requires but the entity does not use. */
    private static final String INHERITANCE_NONE = "NONE";

    /** The data-access mode binding the views to the service. */
    private static final String SERVICE_BINDING = "SERVICE";

    /** The data-access mode binding the views to the typed client. */
    private static final String CLIENT_BINDING = "CLIENT";

    /** A single Vaadin backend, the only one the restore control renders on. */
    private static final List<String> VAADIN = List.of("vaadin");

    /** The generated trash-list body, identical for both bindings (the delegate serves each). */
    private static final String FIND_ALL_DELETED_BODY = "return delegate.findAllDeleted()";

    /** The generated restore body, identical for both bindings. */
    private static final String RESTORE_BODY = "delegate.restoreById(id)";

    @Test
    void shouldEmitComponentImplementingTheNeutralRestoreSeamOverTheService() {

        final String code = generate(SERVICE_BINDING);

        assertThat(code).as("package").contains("package com.example.frontend");
        assertThat(code).as("spring component").contains("@Component");
        assertThat(code).as("implements the neutral seam")
            .contains("implements FrontendRestoreAccessor<TicketEntity, UUID>");
        assertThat(code).as("holds the service delegate").contains("private final TicketService delegate");
        assertThat(code).as("lists the deleted rows through the service").contains(FIND_ALL_DELETED_BODY);
        assertThat(code).as("restores through the service").contains(RESTORE_BODY);
    }

    @Test
    void shouldEmitClientBoundRestoreAccessorOverTheTransport() {

        final String code = generate(CLIENT_BINDING);

        assertThat(code).as("holds the typed client delegate").contains("private final TicketClient delegate");
        assertThat(code).as("builds the client from the transport")
            .contains("this.delegate = new TicketClient(transport)");
        assertThat(code).as("lists the deleted rows over the client").contains(FIND_ALL_DELETED_BODY);
        assertThat(code).as("restores over the client").contains(RESTORE_BODY);
    }

    @Test
    void shouldCollectTheReactiveServiceWhenTheEntityIsReactive() {

        final String code = generate(SERVICE_BINDING, reactiveMetadata());

        // A reactive service answers with publishers, which a Vaadin view cannot render: the bridge collects them
        // on the caller's thread with a bounded wait instead of the view learning how.
        assertThat(code).as("the trash is collected through the bridge")
            .contains("return ReactiveFrontendBridge.collect(delegate.findAllDeleted())");
        assertThat(code).as("the restore awaits completion through the bridge")
            .contains("ReactiveFrontendBridge.awaitCompletion(delegate.restoreById(id))");
    }

    @Test
    void shouldCallTheTypedClientDirectlyWhenReactiveEntityIsClientBound() {

        final String code = generate(CLIENT_BINDING, reactiveMetadata());

        assertThat(code).as("the typed client answers synchronously whatever stack serves it")
            .contains(FIND_ALL_DELETED_BODY)
            .contains(RESTORE_BODY)
            .doesNotContain("ReactiveFrontendBridge");
    }

    private static String generate(final String dataAccess) {

        return generate(dataAccess, metadata());
    }

    private static String generate(final String dataAccess, final EntityMetadata metadata) {

        final FrontendDirective directive = FrontendDirective.of("", dataAccess, VAADIN, false, false);
        final FrontendBinding binding = new FrontendBinding(metadata, directive);
        return new FrontendRestoreAccessorGenerator(metadata, PROCESSOR_NAME, binding, FRONTEND_PACKAGE, ACCESSOR_NAME)
            .generate()
            .toString();
    }

    private static EntityMetadata reactiveMetadata() {

        final AdapterPlan reactive
            = new AdapterPlan(EnumSet.of(InputAdapterKind.REACTIVE_REST), EnumSet.of(OutputAdapterKind.R2DBC),
                EnumSet.noneOf(CrudOperation.class), BulkDeliverySemantic.ATOMIC, null, null);

        return metadata(reactive);
    }

    private static EntityMetadata metadata() {

        return metadata(null);
    }

    private static EntityMetadata metadata(final @Nullable AdapterPlan plan) {

        final ClassName entityType = ClassName.get(PACKAGE_NAME, ENTITY_NAME + "Entity");
        final PersistenceFlags softDelete = PersistenceFlags.of(false, false, true);
        final PersistenceConfig restorable = new PersistenceConfig(false, false, false, List.of(), List.of(), true);

        final EntityMetadataBuilder builder = EntityMetadata.builder()
            .naming(PACKAGE_NAME, ENTITY_NAME, ClassName.get(PACKAGE_NAME, ENTITY_NAME), entityType)
            .idTypeInfo(UUID_TYPE, UUID_TYPE)
            .propertyCatalog(List.<PropertyDescriptor>of(), List.of())
            .api(CrudOperationSet.all(), "/tickets")
            .persistence("ticket", SourceKind.RECORD, softDelete, new InheritanceInfo(INHERITANCE_NONE, "dtype", ""),
                restorable);

        if (plan != null) {

            builder.adapterPlan(plan);
        }
        return builder.build();
    }
}
