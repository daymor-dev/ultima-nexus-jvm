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

package dev.daymor.ultimanexus.jvm.processor.common.migration;

import java.util.List;

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.schemadoc.SchemaModel;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for the {@code CHECK} constraints {@link DdlRenderer} emits.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class DdlRendererChecksTest {

    /** The expression both fixtures check. */
    private static final String WEIGHT_LIMIT = "weight_kg <= 1000";

    /** The entity every fixture renders. */
    private static final String ENTITY = "Pallet";

    /** The table every fixture renders. */
    private static final String TABLE = "pallet";

    /** The key column every fixture carries. */
    private static final SchemaModel.Column ID = new SchemaModel.Column("id", "uuid", false, true, false);

    /** The renderer under test. */
    private final DdlRenderer renderer = new DdlRenderer();

    @Test
    void shouldRenderUnnamedCheckAsTableConstraint() {

        final String ddl = render(new SchemaModel.Check("", WEIGHT_LIMIT));

        assertThat(ddl).contains("  CHECK (weight_kg <= 1000)\n);");
    }

    @Test
    void shouldRenderNamedCheckUnderItsName() {

        final String ddl = render(new SchemaModel.Check("chk_pallet_weight", WEIGHT_LIMIT));

        assertThat(ddl).contains("CONSTRAINT chk_pallet_weight CHECK (weight_kg <= 1000)");
    }

    @Test
    void shouldCloseThePrimaryKeyClauseBeforeTheCheck() {

        final String ddl = render(new SchemaModel.Check("", WEIGHT_LIMIT));

        assertThat(ddl).containsSubsequence("PRIMARY KEY (id),\n", "CHECK (");
    }

    @Test
    void shouldRenderNoCheckWhenNoneIsDeclared() {

        final SchemaModel model = new SchemaModel(ENTITY, TABLE, List.of(ID), List.of());

        assertThat(renderer.render(model, MigrationDirective.defaults(), List.of())).doesNotContain("CHECK");
    }

    private String render(final SchemaModel.Check check) {

        final SchemaModel model = new SchemaModel(ENTITY, TABLE,
            List.of(ID, new SchemaModel.Column("weightKg", "integer", false, false, false)), List.of(), List.of(),
            new SchemaModel.Shape(List.of(), List.of(), List.of(check)));
        return renderer.render(model, MigrationDirective.defaults(), List.of());
    }
}
