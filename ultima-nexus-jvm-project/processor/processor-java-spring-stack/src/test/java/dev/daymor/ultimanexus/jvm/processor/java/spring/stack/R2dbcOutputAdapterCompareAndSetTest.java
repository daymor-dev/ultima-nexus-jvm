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

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tests the compare-and-set write a generated reactive R2DBC adapter offers.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class R2dbcOutputAdapterCompareAndSetTest {

    /** The unconditional update the id-addressed write replaces. */
    private static final String UPDATE_WITH_ID = "template.update(withId)";

    /** The replacement the emitted write hands the writer, pinned to the addressed id. */
    private static final String PINNED_MODEL = "conditionalWriter.updateIf(model.toBuilder().id(id).build(), ";

    /** The caller's condition as the unowned write hands it to the writer, closing the call. */
    private static final String UNOWNED_CONDITION = "RelationalCriteriaFactory.toCriteria(expected))";

    /** The start of the owner narrowing the condition goes through. */
    private static final String NARROW_HEAD = "ownership.narrow(\"Account\", \"";

    /** The end of the owner narrowing: the scope, the condition, and the closing of both calls. */
    private static final String NARROW_TAIL = "\", \"\", scope, RelationalCriteriaFactory.toCriteria(expected)))";

    /** The field-selecting write handed the pinned model and the field names. */
    private static final String PINNED_FIELDS
        = "conditionalWriter.updateFieldsIf(model.toBuilder().id(id).build(), fields, ";

    @Test
    void shouldHandConditionToWriterWhenEntityIsUnowned() {

        final String code = R2dbcAdapterFixtures.generate();

        assertThat(code).as("the port the service reaches the write through")
            .contains("ReactiveOutputPortUpdateByIdIf<UUID, AccountEntity>");
        assertThat(code).as("one writer per adapter, built from the shared template")
            .contains("private final R2dbcConditionalWriter<AccountEntity> conditionalWriter;")
            .contains("this.conditionalWriter = new R2dbcConditionalWriter<>(template, AccountEntity.class);");
        assertThat(code).as("the caller's condition becomes criteria of the same write")
            .contains("public Flow.Publisher<AccountEntity> updateByIdIf(final UUID id")
            .contains("final FilterRequest expected")
            .contains(PINNED_MODEL + UNOWNED_CONDITION);
    }

    @Test
    void shouldJoinCallerScopeToConditionWhenEntityIsOwned() {

        final String code = R2dbcAdapterFixtures.generateOwned();

        // A condition alone would let a caller holding an id set another subject's row whenever that
        // row happened to match; the scope has to be part of the statement that writes.
        assertThat(code).as("the owned port, taking the scope first like every narrowed method")
            .contains("ReactiveOutputPortUpdateByIdIfOwned<UUID, AccountEntity>")
            .contains("updateByIdIf(final OwnershipScope scope");
        assertThat(code).as("the condition narrowed with the composition every owned read uses")
            .contains(PINNED_MODEL + NARROW_HEAD + R2dbcAdapterFixtures.OWNER_PROPERTY + NARROW_TAIL);
    }

    @Test
    void shouldWriteThroughTheVersionCheckingWriterWhenEntityIsVersioned() {

        final String code = R2dbcAdapterFixtures.generateVersioned();

        assertThat(code).as("a replacement is applied only to the version it was read at")
            .contains("conditionalWriter.updateWithin(withId, Criteria.empty())")
            .doesNotContain(UPDATE_WITH_ID);
    }

    @Test
    void shouldUpdateWithTheTemplateWhenEntityIsNotVersioned() {

        assertThat(R2dbcAdapterFixtures.generate()).contains(UPDATE_WITH_ID)
            .doesNotContain("updateWithin(withId, Criteria.empty())");
    }

    @Test
    void shouldHandNamedFieldsAndConditionToWriterWhenEntityIsUnowned() {

        final String code = R2dbcAdapterFixtures.generate();

        assertThat(code).as("the field write is the same statement shape, naming the columns it sets")
            .contains("public Flow.Publisher<AccountEntity> updateFieldsByIdIf(final UUID id")
            .contains("final Set<String> fields")
            .contains(PINNED_FIELDS + UNOWNED_CONDITION);
    }

    @Test
    void shouldJoinCallerScopeToConditionOfFieldWriteWhenEntityIsOwned() {

        final String code = R2dbcAdapterFixtures.generateOwned();

        assertThat(code).as("a field write must not reach a row the caller may not change")
            .contains("updateFieldsByIdIf(final OwnershipScope scope")
            .contains(PINNED_FIELDS + NARROW_HEAD + R2dbcAdapterFixtures.OWNER_PROPERTY + NARROW_TAIL);
    }
}
