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
import com.squareup.javapoet.TypeName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;

import static org.assertj.core.api.Assertions.assertThat;

/** A partial must be able to omit any field, which a primitive component cannot express. */
class PatchShapeTest {

    @Test
    void shouldBoxEveryPrimitiveSoThePartialCanLeaveItOut() {

        final List<PropertyDescriptor> shaped = PatchShape
            .boxed(List.of(new PropertyDescriptor("position", TypeName.INT, List.of(), false, false, false, null),
                new PropertyDescriptor("enabled", TypeName.BOOLEAN, List.of(), false, false, false, null)));

        assertThat(shaped).extracting(PropertyDescriptor::type)
            .containsExactly(TypeName.INT.box(), TypeName.BOOLEAN.box());
    }

    @Test
    void shouldLeaveReferenceTypesAsTheyAre() {

        final PropertyDescriptor name
            = new PropertyDescriptor("name", ClassName.get(String.class), List.of(), false, false, false, null);

        assertThat(PatchShape.boxed(List.of(name))).containsExactly(name);
    }
}
