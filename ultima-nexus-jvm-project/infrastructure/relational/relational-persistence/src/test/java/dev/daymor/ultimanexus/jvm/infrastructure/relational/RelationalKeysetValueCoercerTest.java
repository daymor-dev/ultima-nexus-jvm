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

package dev.daymor.ultimanexus.jvm.infrastructure.relational;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.core.convert.ConversionService;
import org.springframework.data.relational.core.mapping.RelationalPersistentEntity;
import org.springframework.data.relational.core.mapping.RelationalPersistentProperty;

import dev.daymor.ultimanexus.jvm.application.contract.pagination.PageRequest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willReturn;

/**
 * Unit tests for {@link RelationalKeysetValueCoercer}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@ExtendWith(MockitoExtension.class)
class RelationalKeysetValueCoercerTest {

    /** The keyset property naming the id column. */
    private static final String ID_PROPERTY = "id";

    /** The keyset property naming an unmapped column. */
    private static final String UNMAPPED_PROPERTY = "unmapped";

    /** The first key of the order-preservation fixture. */
    private static final String FIRST_KEY = "first";

    /** The second key of the order-preservation fixture. */
    private static final String SECOND_KEY = "second";

    /** The third key of the order-preservation fixture. */
    private static final String THIRD_KEY = "third";

    /** The mapped entity supplying the keyset property types. */
    @Mock
    private RelationalPersistentEntity<?> entity;

    /** The service converting a decoded value to its property type. */
    @Mock
    private ConversionService conversionService;

    /** The mapped id property the coercer retypes against. */
    @Mock
    private RelationalPersistentProperty idProperty;

    @Test
    void shouldConvertStringToPropertyTypeWhenValueTypeDiffers() {

        final UUID expected = UUID.randomUUID();
        final String encoded = expected.toString();
        given(entity.getPersistentProperty(ID_PROPERTY)).willReturn(idProperty);
        doReturnUuidType();
        given(conversionService.convert(encoded, UUID.class)).willReturn(expected);

        final PageRequest.Cursor coerced = coerce(ID_PROPERTY, encoded);

        assertThat(coerced.keyset()).containsExactly(Map.entry(ID_PROPERTY, expected));
    }

    @Test
    void shouldLeaveValueUnchangedWhenAlreadyPropertyType() {

        final UUID alreadyTyped = UUID.randomUUID();
        given(entity.getPersistentProperty(ID_PROPERTY)).willReturn(idProperty);
        doReturnUuidType();

        final PageRequest.Cursor coerced = coerce(ID_PROPERTY, alreadyTyped);

        assertThat(coerced.keyset()).containsExactly(Map.entry(ID_PROPERTY, alreadyTyped));
    }

    @Test
    void shouldLeaveValueUnchangedWhenPropertyIsNotMapped() {

        given(entity.getPersistentProperty(UNMAPPED_PROPERTY)).willReturn(null);

        final PageRequest.Cursor coerced = coerce(UNMAPPED_PROPERTY, "raw");

        assertThat(coerced.keyset()).containsExactly(Map.entry(UNMAPPED_PROPERTY, "raw"));
    }

    @Test
    void shouldPreserveKeyOrderWhenCoercingMultipleKeys() {

        final Map<String, Object> keyset = new LinkedHashMap<>();
        keyset.put(FIRST_KEY, "a");
        keyset.put(SECOND_KEY, "b");
        keyset.put(THIRD_KEY, "c");
        given(entity.getPersistentProperty(FIRST_KEY)).willReturn(null);
        given(entity.getPersistentProperty(SECOND_KEY)).willReturn(null);
        given(entity.getPersistentProperty(THIRD_KEY)).willReturn(null);

        final PageRequest.Cursor coerced
            = new RelationalKeysetValueCoercer(entity, conversionService).coerce(PageRequest.Cursor.forKeyset(keyset));

        assertThat(coerced.keyset().keySet()).containsExactly(FIRST_KEY, SECOND_KEY, THIRD_KEY);
    }

    private void doReturnUuidType() {

        // The raw-typed getType() needs the doReturn form: given(...) cannot infer Class<UUID>
        // against the wildcard-captured Class<?> the property declares.
        willReturn(UUID.class).given(idProperty).getType();
    }

    private PageRequest.Cursor coerce(final String property, final Object value) {

        final Map<String, Object> keyset = new LinkedHashMap<>();
        keyset.put(property, value);
        return new RelationalKeysetValueCoercer(entity, conversionService).coerce(PageRequest.Cursor.forKeyset(keyset));
    }
}
