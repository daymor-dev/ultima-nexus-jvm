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

import dev.daymor.ultimanexus.jvm.annotation.FileDisposition;
import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.DtoTypology;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.InheritanceInfo;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceConfig;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceFlags;
import dev.daymor.ultimanexus.jvm.processor.common.SourceKind;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.AdapterPlan;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.InputAdapterKind;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.OutputAdapterKind;
import dev.daymor.ultimanexus.jvm.processor.common.security.OwnershipConfig;
import dev.daymor.ultimanexus.jvm.processor.common.storefile.AttachmentRole;
import dev.daymor.ultimanexus.jvm.processor.common.storefile.StoreFileConfig;
import dev.daymor.ultimanexus.jvm.processor.common.storefile.StoreFileConfigs;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceEnvironment;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceType;
import dev.daymor.ultimanexus.jvm.processor.source.SourceShape;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tests that an {@code @OwnedBy} entity serving files must declare the by-id read its file routes narrow the row
 * through, and that an unowned entity or one without files is not asked for it.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class FileOwnershipPreconditionTest {

    /** The package every fixture type lives in. */
    private static final String PACKAGE = "com.example";

    /** The entity under test. */
    private static final String ENTITY = "Manual";

    /** Operations without the by-id read. */
    private static final CrudOperationSet NO_FIND_BY_ID = CrudOperationSet.of("SAVE", "FIND_ALL");

    // Without the by-id read the routes could not narrow the row, and every caller the role admits would reach
    // every owner's files.
    @Test
    void shouldRefuseFilesOnOwnedEntityWithoutFindById() {

        final FakeSourceEnvironment environment = new FakeSourceEnvironment();

        assertThat(check(manual(true, NO_FIND_BY_ID), files(), environment)).isFalse();
        assertThat(environment.recorded().errors()).singleElement()
            .asString()
            .contains("@StoreFile")
            .contains("FIND_BY_ID");
    }

    @Test
    void shouldAcceptFilesOnOwnedEntityReadableById() {

        final FakeSourceEnvironment environment = new FakeSourceEnvironment();

        assertThat(check(manual(true, CrudOperationSet.all()), files(), environment)).isTrue();
        assertThat(environment.recorded().errors()).isEmpty();
    }

    @Test
    void shouldAcceptFilesOnUnownedEntityWithoutFindById() {

        assertThat(check(manual(false, NO_FIND_BY_ID), files(), new FakeSourceEnvironment())).isTrue();
    }

    @Test
    void shouldAcceptOwnedEntityWithoutFilesOrFindById() {

        assertThat(check(manual(true, NO_FIND_BY_ID), StoreFileConfigs.none(), new FakeSourceEnvironment())).isTrue();
    }

    private static boolean check(
        final EntityMetadata metadata, final StoreFileConfigs files, final FakeSourceEnvironment environment) {

        return OwnershipStorePrecondition.checkStoreFiles(metadata, files,
            FakeSourceType.of(PACKAGE + '.' + ENTITY, SourceShape.RECORD, List.of(), List.of()), environment);
    }

    private static StoreFileConfigs files() {

        return StoreFileConfigs.of(new StoreFileConfig(true, "files", "", "1MB", List.of("application/pdf"),
            FileDisposition.AUTO, new AttachmentRole(true, "", "", List.of())));
    }

    private static EntityMetadata manual(final boolean owned, final CrudOperationSet operations) {

        final OwnershipConfig ownership;

        if (owned) {

            ownership = new OwnershipConfig(true, "owner", List.of(), true, "", "");
        } else {

            ownership = OwnershipConfig.none();
        }
        final ClassName uuid = ClassName.get("java.util", "UUID");
        return EntityMetadata.builder()
            .naming(PACKAGE, ENTITY, ClassName.get(PACKAGE, ENTITY), ClassName.get(PACKAGE, ENTITY + "Entity"),
                DtoTypology.SAME)
            .idTypeInfo(uuid, uuid)
            .api(operations, "/manuals")
            .persistence("manual", SourceKind.RECORD, PersistenceFlags.withOwnership(false, false, false, ownership),
                new InheritanceInfo("NONE", "dtype", ""), PersistenceConfig.EMPTY)
            .propertyCatalog(List.of(), List.of())
            .adapterPlan(new AdapterPlan(EnumSet.of(InputAdapterKind.REST), EnumSet.of(OutputAdapterKind.JPA)))
            .build();
    }
}
