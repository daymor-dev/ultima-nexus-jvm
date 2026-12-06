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

package dev.daymor.ultimanexus.jvm.processor.java.spring.file;

import java.time.Instant;
import java.util.UUID;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.TypeName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link OwnerIdKeys}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class OwnerIdKeysTest {

    /** The expression yielding a job's key. */
    private static final CodeBlock KEY = CodeBlock.of("job.key()");

    @Test
    void shouldSupportTheIdTypesWhoseTextReadsBackUnambiguously() {

        assertThat(OwnerIdKeys.isSupported(TypeName.get(UUID.class))
            && OwnerIdKeys.isSupported(TypeName.LONG)
            && OwnerIdKeys.isSupported(ClassName.get(Integer.class))
            && OwnerIdKeys.isSupported(ClassName.get(String.class))).isTrue();
    }

    @Test
    void shouldRefuseAnIdTypeWhoseTextCannotBeReadBack() {

        assertThat(OwnerIdKeys.isSupported(TypeName.get(Instant.class))).isFalse();
    }

    @Test
    void shouldParseUuidKeyWithFromString() {

        assertThat(OwnerIdKeys.parse(TypeName.get(UUID.class), KEY))
            .hasToString("java.util.UUID.fromString(job.key())");
    }

    @Test
    void shouldParseNumericKeyWithValueOf() {

        assertThat(OwnerIdKeys.parse(TypeName.LONG, KEY)).hasToString("java.lang.Long.valueOf(job.key())");
    }

    @Test
    void shouldUseStringKeyAsItIs() {

        assertThat(OwnerIdKeys.parse(ClassName.get(String.class), KEY)).isEqualTo(KEY);
    }
}
