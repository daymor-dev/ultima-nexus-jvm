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

package dev.daymor.ultimanexus.jvm.application.contract.pagination;

import java.util.LinkedHashMap;
import java.util.Map;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link KeyValueCursor} and the
 * {@link PageRequest.Cursor#forKeyset(Map)} factory.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class KeyValueCursorTest {

    /** Property name of the primary cursor key. */
    private static final String NAME_PROPERTY = "name";

    /** Property name of the tiebreaker cursor key. */
    private static final String ID_PROPERTY = "id";

    /** First key value used throughout these tests. */
    private static final String NAME_VALUE = "Alice";

    /** Second key value used throughout these tests. */
    private static final long ID_VALUE = 42L;

    private static Map<String, Object> twoEntryKeyset() {

        final Map<String, Object> keyset = new LinkedHashMap<>();
        keyset.put(NAME_PROPERTY, NAME_VALUE);
        keyset.put(ID_PROPERTY, ID_VALUE);
        return keyset;
    }

    @Test
    void shouldBuildCursorWhenForKeysetCalledWithMap() {

        final PageRequest.Cursor cursor = PageRequest.Cursor.forKeyset(twoEntryKeyset());

        assertThat(cursor.size()).isEqualTo(2);
        assertThat(cursor.get(0)).isEqualTo(NAME_VALUE);
        assertThat(cursor.get(1)).isEqualTo(ID_VALUE);
        assertThat(cursor.elements()).containsExactly(NAME_VALUE, ID_VALUE);
        assertThat(cursor.keyset()).containsExactly(Map.entry(NAME_PROPERTY, NAME_VALUE),
            Map.entry(ID_PROPERTY, ID_VALUE));
    }

    @Test
    void shouldReturnUnmodifiableKeyset() {

        final PageRequest.Cursor cursor = PageRequest.Cursor.forKeyset(twoEntryKeyset());

        assertThatThrownBy(() -> cursor.keyset().put("x", "y")).isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void shouldDefensivelyCopyInputKeyset() {

        final String extraKey = "extra";
        final Map<String, Object> source = twoEntryKeyset();
        final PageRequest.Cursor cursor = PageRequest.Cursor.forKeyset(source);

        source.put(extraKey, "ignored");

        assertThat(cursor.size()).isEqualTo(2);
        assertThat(cursor.keyset()).doesNotContainKey(extraKey);
    }

    @Test
    void shouldThrowWhenForKeysetCalledWithEmptyMap() {

        assertThatThrownBy(() -> PageRequest.Cursor.forKeyset(Map.of())).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void shouldThrowWhenRecordConstructedWithEmptyKeyset() {

        assertThatThrownBy(() -> new KeyValueCursor(Map.of())).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void shouldThrowWhenGetIndexOutOfBounds() {

        final Map<String, Object> single = new LinkedHashMap<>();
        single.put(NAME_PROPERTY, NAME_VALUE);
        final PageRequest.Cursor cursor = PageRequest.Cursor.forKeyset(single);

        assertThatThrownBy(() -> {

            final Object ignored = cursor.get(1);
            assertThat(ignored).isNull();
        }).isInstanceOf(IndexOutOfBoundsException.class);
    }

    @Test
    void shouldBeEqualWhenKeysetsMatch() {

        final PageRequest.Cursor first = PageRequest.Cursor.forKeyset(twoEntryKeyset());
        final PageRequest.Cursor second = PageRequest.Cursor.forKeyset(twoEntryKeyset());

        assertThat(first).isEqualTo(second).hasSameHashCodeAs(second);
    }
}
