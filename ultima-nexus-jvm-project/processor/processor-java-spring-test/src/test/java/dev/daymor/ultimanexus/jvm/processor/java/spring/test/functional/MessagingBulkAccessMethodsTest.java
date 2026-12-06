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

package dev.daymor.ultimanexus.jvm.processor.java.spring.test.functional;

import java.util.EnumSet;
import java.util.List;
import java.util.UUID;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.TypeName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.annotation.BulkOperation;
import dev.daymor.ultimanexus.jvm.annotation.BulkStrategy;
import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.InheritanceInfo;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceConfig;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceFlags;
import dev.daymor.ultimanexus.jvm.processor.common.SourceKind;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.AdapterPlan;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.InputAdapterKind;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.OutputAdapterKind;
import dev.daymor.ultimanexus.jvm.processor.common.bulk.BulkConfig;
import dev.daymor.ultimanexus.jvm.processor.common.bulk.BulkSafetyPolicies;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for when {@link MessagingBulkAccessMethods} applies the bulk message
 * suite — exactly when the bulk consumers it drives are generated.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class MessagingBulkAccessMethodsTest {

    /** The package the probe entity lives in. */
    private static final String PACKAGE = "com.example";

    /** The probe entity's simple name. */
    private static final String MANIFEST = "Manifest";

    /** A {@code @Bulk} block enabling the save-all and delete-all commands. */
    private static final BulkConfig SAVE_AND_DELETE_ALL
        = new BulkConfig(EnumSet.of(BulkOperation.SAVE_ALL, BulkOperation.DELETE_ALL_BY_ID), BulkStrategy.PARTIAL, -1,
            -1, BulkSafetyPolicies.inheritAll(), true, false);

    @Test
    void shouldApplyWhenMessageDrivenEntityPersistsThroughJpa() {

        final EntityMetadata metadata
            = manifestWith(new AdapterPlan(EnumSet.of(InputAdapterKind.MESSAGING), EnumSet.of(OutputAdapterKind.JPA)));

        assertThat(MessagingBulkAccessMethods.applies(metadata, SAVE_AND_DELETE_ALL)).isTrue();
    }

    @Test
    void shouldNotApplyWhenStoreFreeRelayHasNoBulkConsumer() {

        final EntityMetadata metadata = manifestWith(
            new AdapterPlan(EnumSet.of(InputAdapterKind.MESSAGING), EnumSet.of(OutputAdapterKind.MESSAGING)));

        assertThat(MessagingBulkAccessMethods.applies(metadata, SAVE_AND_DELETE_ALL)).isFalse();
    }

    private static EntityMetadata manifestWith(final AdapterPlan plan) {

        final TypeName uuid = ClassName.get(UUID.class);
        return EntityMetadata.builder()
            .naming(PACKAGE, MANIFEST, ClassName.get(PACKAGE, MANIFEST), ClassName.get(PACKAGE, MANIFEST + "Entity"))
            .idTypeInfo(uuid, uuid)
            .propertyCatalog(List.of(), List.of())
            .api(CrudOperationSet.all(), "/manifests")
            .persistence("manifest", SourceKind.RECORD, PersistenceFlags.NONE, InheritanceInfo.NONE,
                PersistenceConfig.EMPTY)
            .adapterPlan(plan)
            .build();
    }
}
