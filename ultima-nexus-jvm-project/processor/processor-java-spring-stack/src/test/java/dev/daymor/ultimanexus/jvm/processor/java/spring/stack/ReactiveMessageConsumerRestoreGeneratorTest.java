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
import com.squareup.javapoet.TypeName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.annotation.BulkDeliverySemantic;
import dev.daymor.ultimanexus.jvm.annotation.CrudOperation;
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
import dev.daymor.ultimanexus.jvm.processor.common.security.OwnershipConfig;
import dev.daymor.ultimanexus.jvm.processor.common.tenancy.TenantScope;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for the restore function {@link ReactiveMessageConsumerConfigGenerator} emits for a soft-deleting,
 * restorable reactive entity, driven through the scope-taking ports when the entity is owned.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ReactiveMessageConsumerRestoreGeneratorTest {

    /** The restore function bean of the sample entity. */
    private static final String RESTORE_BEAN = "accountRestore";

    /** The assertion label of the restore function bean. */
    private static final String RESTORE_FUNCTION = "restore function bean";

    /** The package of the sample entity. */
    private static final String PACKAGE = "com.example";

    /** The simple name of the sample entity. */
    private static final String ACCOUNT = "Account";

    /** The ports bundle of an entity that has no restore. */
    private static final String PORTS_WITHOUT_RESTORE = "new ReactiveWritePorts<>(service, service, service)";

    /** The ports bundle that must not appear for an owned entity. */
    private static final String UNSCOPED_PORTS = "new ReactiveWritePorts";

    /** The inheritance discriminator the builder requires but the entity does not use. */
    private static final String INHERITANCE_NONE = "NONE";

    /** The owner property of an owned entity. */
    private static final String OWNER = "owner";

    @Test
    void shouldEmitRestoreFunctionWhenSoftDeletingEntityIsRestorable() {

        final String code = generate(OwnershipConfig.none(), true);

        assertThat(code).as(RESTORE_FUNCTION)
            .contains("Function<Flux<Message<EventMessage>>, Mono<Void>> " + RESTORE_BEAN);
        assertThat(code).as("restore delegates").contains("return dispatcher.restoreFunction()");
        assertThat(code).as("the service is bundled as the restore port")
            .contains("new ReactiveWritePorts<>(service, service, service, service)");
    }

    @Test
    void shouldDriveTheScopeTakingRestoreWhenRestorableEntityIsOwned() {

        final String code = generate(new OwnershipConfig(true, OWNER, List.of(), true, "", ""), true);

        assertThat(code).as(RESTORE_FUNCTION).contains(RESTORE_BEAN);
        assertThat(code).as("the scope-taking restore port is bundled")
            .contains("new ReactiveOwnedWritePorts<>(service, service, service, service)");
        assertThat(code).as("no unscoped ports").doesNotContain(UNSCOPED_PORTS);
    }

    @Test
    void shouldNotEmitRestoreFunctionWhenEntityIsNotRestorable() {

        final String code = generate(OwnershipConfig.none(), false);

        assertThat(code).as("no restore function").doesNotContain(RESTORE_BEAN).doesNotContain("restoreFunction");
        assertThat(code).as("three ports, as before").contains(PORTS_WITHOUT_RESTORE);
    }

    private static String generate(final OwnershipConfig ownership, final boolean restorable) {

        return new ReactiveMessageConsumerConfigGenerator(metadata(ownership, restorable), "test.Processor").generate()
            .toString();
    }

    private static EntityMetadata metadata(final OwnershipConfig ownership, final boolean restorable) {

        final AdapterPlan plan
            = new AdapterPlan(EnumSet.of(InputAdapterKind.REACTIVE_MESSAGING), EnumSet.of(OutputAdapterKind.R2DBC),
                EnumSet.noneOf(CrudOperation.class), BulkDeliverySemantic.ATOMIC, null, null);
        final ClassName uuid = ClassName.get("java.util", "UUID");
        final List<PropertyDescriptor> scalars = List
            .of(new PropertyDescriptor("reference", ClassName.get(String.class), List.of(), false, false, false, null));
        final TypeName idType = uuid;
        return EntityMetadata.builder()
            .naming(PACKAGE, ACCOUNT, ClassName.get(PACKAGE, ACCOUNT), ClassName.get(PACKAGE, ACCOUNT + "Entity"))
            .idTypeInfo(idType, idType)
            .propertyCatalog(scalars, List.of())
            .api(CrudOperationSet.all(), "/accounts")
            .persistence("account", SourceKind.RECORD,
                new PersistenceFlags(false, false, restorable, TenantScope.NONE, ownership),
                new InheritanceInfo(INHERITANCE_NONE, "dtype", ""),
                new PersistenceConfig(false, false, false, List.of(), List.of(), restorable,
                    PersistenceConfig.EMPTY.tableShape()))
            .adapterPlan(plan)
            .build();
    }
}
