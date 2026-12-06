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
 * Tests the freshness snapshot {@link ReactiveServiceClassGenerator} reports for a versioned or auditable entity.
 *
 * <p>
 * The patch flow checks {@code If-Match} and {@code If-Unmodified-Since} against the coordinates of the row it loaded,
 * and the reactive stack carries the stored entity as its model, so the service reads both off it: the version of a
 * versioned entity and the stamped last-modification instant of an auditable one.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ReactiveServiceSnapshotTest {

    /** The package of the showcase entity. */
    private static final String PACKAGE = "com.example";

    /** The simple name of the showcase entity. */
    private static final String ENTITY = "Account";

    @Test
    void shouldReportTheStoredInstantAsTheSnapshotWhenPatchingAuditableEntity() {

        final String code = generate(PersistenceFlags.of(false, true, false));

        assertThat(code).contains("public VersionSnapshot versionSnapshotOf(final AccountEntity model)")
            .contains("return new VersionSnapshot(null, model.getLastModifiedAt());");
    }

    @Test
    void shouldReportBothCoordinatesAsTheSnapshotWhenVersionedAndAuditable() {

        assertThat(generate(PersistenceFlags.of(true, true, false)))
            .contains("return new VersionSnapshot(model.getVersion(), model.getLastModifiedAt());");
    }

    @Test
    void shouldReportOnlyTheVersionAsTheSnapshotWhenVersionedAndNotAuditable() {

        assertThat(generate(PersistenceFlags.of(true, false, false)))
            .contains("return new VersionSnapshot(model.getVersion(), null);");
    }

    @Test
    void shouldDeclareNoSnapshotWhenTheEntityIsNeitherVersionedNorAuditable() {

        assertThat(generate(PersistenceFlags.NONE)).doesNotContain("versionSnapshotOf");
    }

    private static String generate(final PersistenceFlags flags) {

        final AdapterPlan plan
            = new AdapterPlan(EnumSet.of(InputAdapterKind.REACTIVE_REST), EnumSet.of(OutputAdapterKind.R2DBC),
                EnumSet.noneOf(CrudOperation.class), BulkDeliverySemantic.ATOMIC, null, null);
        final ClassName uuid = ClassName.get("java.util", "UUID");
        final List<PropertyDescriptor> scalars = List.of(new PropertyDescriptor("reference",
            ClassName.get("java.lang", "String"), List.of(), false, false, false, null));
        final EntityMetadata entity = EntityMetadata.builder()
            .naming(PACKAGE, ENTITY, ClassName.get(PACKAGE, ENTITY), ClassName.get(PACKAGE, ENTITY + "Entity"))
            .idTypeInfo(uuid, uuid)
            .propertyCatalog(scalars, List.of())
            .api(CrudOperationSet.all(), "/accounts")
            .persistence("account", SourceKind.RECORD, flags, new InheritanceInfo("NONE", "dtype", ""),
                PersistenceConfig.EMPTY)
            .adapterPlan(plan)
            .build();

        return new ReactiveServiceClassGenerator(entity, "test.Processor", true, false).generate().toString();
    }
}
