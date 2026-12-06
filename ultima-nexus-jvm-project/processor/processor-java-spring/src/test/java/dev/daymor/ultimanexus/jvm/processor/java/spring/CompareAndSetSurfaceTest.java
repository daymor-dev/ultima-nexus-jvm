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

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.DtoContext;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link CompareAndSetSurface}: which blocking entities offer
 * the compare-and-set write.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class CompareAndSetSurfaceTest {

    /** The operation the write replaces a row through. */
    private static final String UPDATE_BY_ID = "UPDATE_BY_ID";

    @Test
    void shouldOfferWriteWhenRelationalEntityCanBeUpdated() {

        assertThat(CompareAndSetSurface.offeredBy(GeneratorTestHelper.metadata(CrudOperationSet.of(UPDATE_BY_ID))))
            .isTrue();
    }

    @Test
    void shouldNotOfferWriteWhenEntityCannotBeUpdated() {

        assertThat(CompareAndSetSurface.offeredBy(GeneratorTestHelper.metadata(CrudOperationSet.of("SAVE")))).isFalse();
    }

    @Test
    void shouldNotOfferWriteWhenEntityHasNoStoredRowToCompareAgainst() {

        assertThat(CompareAndSetSurface
            .offeredBy(GeneratorTestHelper.storeFreeMessagingMetadata(CrudOperationSet.all(), DtoContext.DEFAULT)))
            .isFalse();
    }

    @Test
    void shouldLeaveReactiveEntityToReactiveStack() {

        assertThat(CompareAndSetSurface.offeredBy(GeneratorTestHelper.reactiveMetadata(CrudOperationSet.all())))
            .isFalse();
    }

    @Test
    void shouldNotOfferWriteWhenEntityExtendsHandWrittenBaseType() {

        assertThat(CompareAndSetSurface.offeredBy(
            GeneratorTestHelper.metadataWithBaseInterface(CrudOperationSet.of(UPDATE_BY_ID), "CompanyOutputPort")))
            .isFalse();
    }
}
