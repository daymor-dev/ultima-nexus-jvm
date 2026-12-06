/*
 * Copyright (C) 2026 daymor.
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

import java.util.List;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.TypeName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.annotation.MergeNullSemantic;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.element.GetterNames;

import static org.assertj.core.api.Assertions.assertThat;

class MergeDtoMethodEmitterTest {

    /** The package both generated types live in. */
    private static final String PACKAGE = "example";

    /** The domain type the merge writes onto. */
    private static final ClassName TARGET = ClassName.get(PACKAGE, "LoadLineModel");

    /** The partial the merge reads from. */
    private static final ClassName PARTIAL = ClassName.get(PACKAGE, "LoadLineDto");

    /** The component whose primitiveness decides the guard. */
    private static final String QUANTITY = "quantity";

    @Test
    void shouldCopyThePrimitiveComponentWithoutTheGuardBecauseItCannotBeAbsent() {

        final MethodSpec method = new MergeDtoMethodEmitter(MergeNullSemantic.DELETE).build(TARGET, PARTIAL,
            List.of(descriptor(QUANTITY, TypeName.INT), descriptor("reference", ClassName.get(String.class))),
            GetterNames.OwnerShape.RECORD);

        assertThat(method.toString()).contains("builder.quantity(source.quantity());")
            .doesNotContain("source.quantity() != null")
            .contains("if (source.reference() != null)");
    }

    @Test
    void shouldGuardTheBoxedComponentBecauseTheRecordCanLeaveItOut() {

        final MethodSpec method = new MergeDtoMethodEmitter(MergeNullSemantic.IGNORE).build(TARGET, PARTIAL,
            List.of(descriptor(QUANTITY, TypeName.INT.box())), GetterNames.OwnerShape.RECORD);

        assertThat(method.toString()).contains("if (source.quantity() != null)");
    }

    private static PropertyDescriptor descriptor(final String name, final TypeName type) {

        return new PropertyDescriptor(name, type, List.of(), false, false, false, null);
    }
}
