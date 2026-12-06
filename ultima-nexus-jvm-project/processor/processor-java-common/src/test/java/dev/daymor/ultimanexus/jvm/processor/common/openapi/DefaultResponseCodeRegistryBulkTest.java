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

package dev.daymor.ultimanexus.jvm.processor.common.openapi;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tests the bulk part of {@link DefaultResponseCodeRegistry}: the full and the partial success of every bulk
 * operation, and the {@code 422} of the filtered writes.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class DefaultResponseCodeRegistryBulkTest {

    /** The registry under test. */
    private static final ResponseCodeRegistry REGISTRY = DefaultResponseCodeRegistry.INSTANCE;

    /** The status of a fully written bulk request. */
    private static final int OK = 200;

    /** The status of a partially written bulk request. */
    private static final int MULTI_STATUS = 207;

    /** The status of a request refused by a safety policy. */
    private static final int UNPROCESSABLE_ENTITY = 422;

    @Test
    @DisplayName("Should document 200 and 207 with the bulk result for every bulk operation")
    void shouldDocumentTheFullSuccessOfEveryBulkOperationNextToThePartialOne() {

        for (final OperationKind kind: OperationKind.values()) {

            if (kind.isBulk()) {

                assertThat(REGISTRY.codesFor(bareDescriptor(kind)))
                    .as("%s answers 200 when every item was written and 207 when some were refused", kind)
                    .filteredOn(code -> code.status() == OK || code.status() == MULTI_STATUS)
                    .extracting(ResponseCode::schemaName)
                    .containsExactly(ResponseCode.SCHEMA_BULK_RESULT, ResponseCode.SCHEMA_BULK_RESULT);
            }
        }
    }

    @Test
    @DisplayName("Should document 422 on every filtered write for its unfiltered-write and affected-row refusals")
    void shouldEmitUnprocessableEntityOnEveryFilteredWriteForItsSafetyRefusals() {

        for (final OperationKind kind: List.of(OperationKind.UPDATE_FILTERED, OperationKind.PATCH_FILTERED,
            OperationKind.DELETE_FILTERED)) {

            assertThat(statuses(REGISTRY.codesFor(bareDescriptor(kind))))
                .as("%s is refused whole with 422 by the unfiltered-write policy or the affected-row cap", kind)
                .contains(UNPROCESSABLE_ENTITY);
        }
    }

    private static OperationDescriptor bareDescriptor(final OperationKind kind) {

        return new OperationDescriptor(kind, false, false, false, false, false, false);
    }

    private static Set<Integer> statuses(final Set<ResponseCode> codes) {

        return codes.stream().map(ResponseCode::status).collect(Collectors.toSet());
    }
}
