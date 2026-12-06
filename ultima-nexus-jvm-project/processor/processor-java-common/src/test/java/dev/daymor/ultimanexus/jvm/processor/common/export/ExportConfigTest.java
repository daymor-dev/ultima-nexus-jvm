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

package dev.daymor.ultimanexus.jvm.processor.common.export;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.annotation.ExportFormat;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link ExportConfig}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ExportConfigTest {

    /** A configured row ceiling used across the fixtures. */
    private static final long CEILING = 5_000L;

    /** A field name used across the fixtures. */
    private static final String NAME_FIELD = "name";

    @Test
    void shouldReportDisabledForTheSharedDisabledInstance() {

        final ExportConfig config = ExportConfig.disabled();

        assertThat(config.present()).isFalse();
        assertThat(config.isEnabled()).isFalse();
        assertThat(config.hasRowLimit()).isFalse();
    }

    @Test
    void shouldBeEnabledWhenPresentWithAtLeastOneFormat() {

        final ExportConfig config = new ExportConfig(true, EnumSet.of(ExportFormat.CSV), List.of(), "", -1);

        assertThat(config.isEnabled()).isTrue();
    }

    @Test
    void shouldNotBeEnabledWhenPresentButNoFormat() {

        final ExportConfig config = new ExportConfig(true, EnumSet.noneOf(ExportFormat.class), List.of(), "", -1);

        assertThat(config.isEnabled()).isFalse();
    }

    @Test
    void shouldReportRowLimitOnlyWhenPositive() {

        assertThat(new ExportConfig(true, EnumSet.of(ExportFormat.CSV), List.of(), "", CEILING).hasRowLimit()).isTrue();
        assertThat(new ExportConfig(true, EnumSet.of(ExportFormat.CSV), List.of(), "", 0).hasRowLimit()).isFalse();
    }

    @Test
    void shouldDefensivelyCopyTheFormatSet() {

        final Set<ExportFormat> source = EnumSet.of(ExportFormat.CSV);
        final ExportConfig config = new ExportConfig(true, source, List.of(), "", -1);

        source.add(ExportFormat.PDF);

        assertThat(config.formats()).containsExactly(ExportFormat.CSV);
    }

    @Test
    void shouldDefensivelyCopyTheFieldList() {

        final List<String> source = new ArrayList<>(List.of(NAME_FIELD));
        final ExportConfig config = new ExportConfig(true, EnumSet.of(ExportFormat.CSV), source, "", -1);

        source.add("email");

        assertThat(config.fields()).containsExactly(NAME_FIELD);
    }

    @Test
    void shouldRejectNullComponents() {

        assertThatThrownBy(() -> new ExportConfig(true, null, List.of(), "", -1))
            .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new ExportConfig(true, EnumSet.noneOf(ExportFormat.class), null, "", -1))
            .isInstanceOf(NullPointerException.class);
    }
}
