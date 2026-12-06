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

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.TypeName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.FrontendViewModel.FrontendFieldModel;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link ComposeRestrictedWrites}; the full rendering of a
 * restricted form is pinned, and compiled, through the checked-in fixture
 * {@link ComposeFixtureDriftTest} compares against.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ComposeRestrictedWritesTest {

    /** A rendered input. */
    private static final String INPUT = "        OutlinedTextField(\n            value = form.x,\n        )\n";

    /** A rendered save control. */
    private static final String SAVE = "        Button(onClick = {}) {\n        }";

    /** The restricted salary field. */
    private static final FrontendFieldModel SALARY = FrontendFieldModel.of(RestrictedWriteFixtures.SALARY, "Salary",
        ClassName.get("java.math", "BigDecimal"), false, true, false);

    /** A field anyone may write. */
    private static final FrontendFieldModel TAX_ID = FrontendFieldModel.of(RestrictedWriteFixtures.TAX_ID, "Tax Id",
        TypeName.get(String.class), false, true, false);

    @Test
    void shouldDrawRestrictedInputOnlyUnderTheViewersRoleCheck() {

        final String gated = restricted(true).gate(SALARY, INPUT);

        assertThat(gated.lines()).first().isEqualTo("        if (viewer.canPerform(setOf(\"PAYROLL\"))) {");
        assertThat(gated.lines()).last().isEqualTo("        }");
        assertThat(gated).contains("            OutlinedTextField(");
    }

    @Test
    void shouldLeaveAnInputAnyoneMayWriteUntouched() {

        assertThat(restricted(true).gate(TAX_ID, INPUT)).isEqualTo(INPUT);
        assertThat(restricted(true).requiredMark(TAX_ID, true)).isEmpty();
    }

    @Test
    void shouldMarkTheRequiredRestrictedFieldAlwaysWhenTheFormOnlyCreates() {

        assertThat(restricted(true).requiredMark(SALARY, false)).isEqualTo(" + \" *\"");
        assertThat(restricted(true).requiredMark(SALARY, true)).isEqualTo(" + if (id == null) \" *\" else \"\"");
    }

    @Test
    void shouldBlockEveryCreateOfFormThatOnlyCreates() {

        final String save = restricted(true).save(SAVE, false);

        assertThat(save).contains("if (restrictedCreateBlockers.isNotEmpty()) {")
            .contains("uiText(\"ultima-nexus.field.payroll.salary\", \"Salary\")"
                + ".takeUnless { viewer.canPerform(setOf(\"PAYROLL\")) },")
            .contains("            Button(onClick = {}) {");
    }

    @Test
    void shouldKeepTheSaveAsItWasWhenTheEntityRestrictsNothing() {

        assertThat(restricted(false).save(SAVE, true)).isEqualTo(SAVE);
        assertThat(restricted(false).gate(SALARY, INPUT)).isEqualTo(INPUT);
    }

    private static ComposeRestrictedWrites restricted(final boolean declared) {

        final EntityMetadata metadata = RestrictedWriteFixtures.payroll(RestrictedWriteFixtures.messaging(), declared);
        return new ComposeRestrictedWrites(metadata);
    }
}
