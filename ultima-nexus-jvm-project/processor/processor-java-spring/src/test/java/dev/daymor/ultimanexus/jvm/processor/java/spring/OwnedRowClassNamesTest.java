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

package dev.daymor.ultimanexus.jvm.processor.java.spring;

import java.util.List;

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.SourceKind;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link OwnedRowClassNames#serviceOf}, which every weave delegating
 * with {@code Service.super.method(...)} relies on to name a direct superinterface.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class OwnedRowClassNamesTest {

    @Test
    void shouldNameOwnerDecidingPeerWhenEntityIsOwned() {

        assertThat(OwnedRowClassNames.serviceOf(GeneratorTestHelper.ownedSplitMetadata(CrudOperationSet.all()),
            SpringClassNames.SERVICE_DELETE_ALL_BY_ID)).isEqualTo(OwnedRowClassNames.SERVICE_DELETE_ALL_BY_ID_OWNED);
    }

    @Test
    void shouldNamePlainServiceWhenEntityIsNotOwned() {

        assertThat(OwnedRowClassNames.serviceOf(
            GeneratorTestHelper.splitMetadata(CrudOperationSet.all(), List.of(), SourceKind.RECORD),
            SpringClassNames.SERVICE_SAVE_ALL)).isEqualTo(SpringClassNames.SERVICE_SAVE_ALL);
    }

    @Test
    void shouldNamePlainServiceWhenWriteHasNoOwnedPeer() {

        // A delete by id stores no row, so it has no owner to decide and keeps its plain service.
        assertThat(OwnedRowClassNames.serviceOf(GeneratorTestHelper.ownedSplitMetadata(CrudOperationSet.all()),
            SpringClassNames.SERVICE_DELETE_BY_ID)).isEqualTo(SpringClassNames.SERVICE_DELETE_BY_ID);
    }
}
