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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.projection;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit test for the {@link FieldsParam} record, covering the
 * defensive copy / immutability of the canonical constructor, null
 * rejection, and the shared {@code empty()} instance.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class FieldsParamTest {

    /** Sample field name. */
    private static final String ID = "id";

    /** Sample field name. */
    private static final String NAME = "name";

    @Test
    void shouldExposeAbsentEmptySingleton() {

        final FieldsParam empty = FieldsParam.empty();

        assertThat(empty.present()).isFalse();
        assertThat(empty.fieldNames()).isEmpty();
        assertThat(FieldsParam.empty()).isSameAs(empty);
    }

    @Test
    void shouldDefensivelyCopyFieldNames() {

        final List<String> source = new ArrayList<>(List.of(ID, NAME));

        final FieldsParam param = new FieldsParam(source, true);
        source.add("mutated");

        assertThat(param.fieldNames()).containsExactly(ID, NAME);
    }

    @Test
    void shouldReturnUnmodifiableFieldNames() {

        final FieldsParam param = new FieldsParam(List.of(ID), true);

        assertThatThrownBy(() -> param.fieldNames().add(NAME)).isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void shouldRejectNullFieldNames() {

        assertThatThrownBy(() -> new FieldsParam(null, true)).isInstanceOf(NullPointerException.class);
    }
}
