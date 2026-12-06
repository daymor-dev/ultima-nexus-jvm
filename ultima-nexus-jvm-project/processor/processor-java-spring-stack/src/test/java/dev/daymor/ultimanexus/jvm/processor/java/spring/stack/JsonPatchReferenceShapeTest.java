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

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.adapter.AdapterPlan;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.InputAdapterKind;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.OutputAdapterKind;
import dev.daymor.ultimanexus.jvm.processor.java.spring.stack.JsonPatchRelationshipCases.ReferenceShape;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link ReferenceShape#of(AdapterPlan, boolean)}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class JsonPatchReferenceShapeTest {

    /** A plan persisting through Spring Data JDBC. */
    private static final AdapterPlan JDBC
        = new AdapterPlan(EnumSet.of(InputAdapterKind.REST), EnumSet.of(OutputAdapterKind.JDBC));

    @Test
    @DisplayName("Should wrap the id in a typed reference on a JDBC entity's own builder")
    void shouldWrapIdInTypedReferenceWhenJdbcPatchesEntity() {

        assertThat(ReferenceShape.of(JDBC, true)).isEqualTo(ReferenceShape.AGGREGATE_ID);
    }

    @Test
    @DisplayName("Should rebuild the related model from the id on a JDBC entity's generated model")
    void shouldRebuildRelatedModelFromIdWhenJdbcPatchesGeneratedModel() {

        assertThat(ReferenceShape.of(JDBC, false)).isEqualTo(ReferenceShape.ID_HOLDER);
    }
}
