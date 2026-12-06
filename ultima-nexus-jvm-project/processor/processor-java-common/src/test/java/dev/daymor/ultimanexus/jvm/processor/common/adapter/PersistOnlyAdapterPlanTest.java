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

package dev.daymor.ultimanexus.jvm.processor.common.adapter;

import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceAnnotation;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceType;
import dev.daymor.ultimanexus.jvm.processor.source.SourceShape;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tests that {@code @PersistOnly} suppresses the transport default while leaving
 * the persistence default in place.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class PersistOnlyAdapterPlanTest {

    /** The package every adapter annotation lives in. */
    private static final String ANNOTATION_PACKAGE = "dev.daymor.ultimanexus.jvm.annotation.";

    /** The probe entity's fully qualified name. */
    private static final String VOUCHER_FQN = "com.acme.Voucher";

    /** The simple name of the persist-only marker. */
    private static final String PERSIST_ONLY = "PersistOnly";

    /** The simple name of the blocking REST adapter. */
    private static final String EXPOSE_REST = "ExposeRest";

    private static FakeSourceType voucher(final FakeSourceAnnotation... annotations) {

        FakeSourceType type = FakeSourceType.of(VOUCHER_FQN, SourceShape.RECORD, List.of("id"), List.of());

        for (final FakeSourceAnnotation annotation: annotations) {

            type = type.withAnnotation(annotation);
        }
        return type;
    }

    private static FakeSourceAnnotation adapter(final String simpleName) {

        return FakeSourceAnnotation.of(ANNOTATION_PACKAGE + simpleName);
    }

    @Test
    @DisplayName("Should apply no transport default when the entity is persist-only")
    void shouldApplyNoTransportDefaultWhenPersistOnly() {

        // Act
        final AdapterPlan plan
            = SourceAdapterPlanReader.resolve(voucher(adapter(PERSIST_ONLY)), DefaultPersistence.R2DBC);

        // Assert — the store is still resolved; nothing is reachable
        assertThat(plan.inputs()).isEmpty();
        assertThat(plan.hasAnyInput()).isFalse();
        assertThat(plan.outputs()).containsExactly(OutputAdapterKind.R2DBC);
    }

    @Test
    @DisplayName("Should still apply the blocking store default when the entity is persist-only")
    void shouldStillApplyBlockingStoreDefaultWhenPersistOnly() {

        // Act
        final AdapterPlan plan = SourceAdapterPlanReader.resolve(voucher(adapter(PERSIST_ONLY)));

        // Assert
        assertThat(plan.inputs()).isEmpty();
        assertThat(plan.outputs()).containsExactly(OutputAdapterKind.JPA);
    }

    @Test
    @DisplayName("Should report a persist-only entity as such")
    void shouldReportPersistOnlyEntity() {

        // Act, Assert
        assertThat(SourceAdapterPlanReader.isPersistOnly(voucher(adapter(PERSIST_ONLY)))).isTrue();
        assertThat(SourceAdapterPlanReader.isPersistOnly(voucher())).isFalse();
    }

    @Test
    @DisplayName("Should keep a named transport alongside persist-only so the contradiction is visible")
    void shouldKeepNamedTransportAlongsidePersistOnly() {

        // A contradictory pair must stay observable in the plan, because the
        // processor reports it as an error rather than silently picking one.
        final AdapterPlan plan = SourceAdapterPlanReader.resolve(voucher(adapter(PERSIST_ONLY), adapter(EXPOSE_REST)));

        // Assert
        assertThat(plan.inputs()).containsExactly(InputAdapterKind.REST);
    }
}
