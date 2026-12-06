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

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.annotation.BulkOperation;
import dev.daymor.ultimanexus.jvm.annotation.BulkStrategy;
import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.bulk.BulkConfig;
import dev.daymor.ultimanexus.jvm.processor.common.bulk.BulkSafetyPolicies;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceEnvironment;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceType;
import dev.daymor.ultimanexus.jvm.processor.source.SourceShape;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link InternalSavePrecondition}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class InternalSavePreconditionTest {

    /** The internal-save operation name. */
    private static final String SAVE_INTERNAL = "SAVE_INTERNAL";

    @Test
    void shouldRefuseBulkSaveAllWhenTheSaveIsInternal() {

        final FakeSourceEnvironment environment = new FakeSourceEnvironment();

        final boolean ok = InternalSavePrecondition.check(CrudOperationSet.of(SAVE_INTERNAL, "FIND_BY_ID"),
            bulk(BulkOperation.SAVE_ALL), type(), environment);

        assertThat(ok).isFalse();
        assertThat(environment.recorded().errors()).singleElement()
            .asString()
            .contains("CrudOperation.SAVE_INTERNAL")
            .contains("SAVE_ALL");
    }

    @Test
    void shouldAcceptBulkOperationsWithoutSaveAllWhenTheSaveIsInternal() {

        final FakeSourceEnvironment environment = new FakeSourceEnvironment();

        final boolean ok = InternalSavePrecondition.check(CrudOperationSet.of(SAVE_INTERNAL),
            bulk(BulkOperation.DELETE_ALL_BY_ID), type(), environment);

        assertThat(ok).isTrue();
        assertThat(environment.recorded().errors()).isEmpty();
    }

    @Test
    void shouldAcceptBulkSaveAllWhenTheSaveIsExposed() {

        final FakeSourceEnvironment environment = new FakeSourceEnvironment();

        final boolean ok
            = InternalSavePrecondition.check(CrudOperationSet.all(), bulk(BulkOperation.SAVE_ALL), type(), environment);

        assertThat(ok).isTrue();
        assertThat(environment.recorded().errors()).isEmpty();
    }

    private static BulkConfig bulk(final BulkOperation operation) {

        return new BulkConfig(EnumSet.of(operation), BulkStrategy.PARTIAL, -1, -1, BulkSafetyPolicies.inheritAll(),
            true, false);
    }

    private static FakeSourceType type() {

        return FakeSourceType.of("com.example.Share", SourceShape.RECORD, List.of(), List.of());
    }
}
