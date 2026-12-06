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

package dev.daymor.ultimanexus.jvm.annotation;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Tests the {@link MaskFunction} SPI surface: built-in enum
 * constants implement the interface uniformly, user-supplied
 * implementations plug in without ceremony, and the
 * {@link MaskFunction.None} sentinel rejects instantiation.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class MaskFunctionTest {

    /** Sample account-number-shaped value reused across cases. */
    private static final String ACCOUNT = "ABC-DE-12345";

    /** Number of leading characters preserved by the custom function fixture. */
    private static final int PREFIX_LENGTH = 3;

    @Test
    void shouldExposeEveryEnumConstantAsMaskFunction() {

        for (final MaskStrategy strategy: MaskStrategy.values()) {

            final MaskFunction function = strategy;
            assertThat(function).as("strategy=%s", strategy).isNotNull();
        }
    }

    @Test
    void shouldDelegateApplyToEnumConstantMask() {

        assertThat(MaskApplier.apply(ACCOUNT, MaskStrategy.LAST_FOUR)).isEqualTo("***2345");
    }

    @Test
    void shouldDelegateApplyToCustomFunction() {

        final MaskFunction firstThreeOnly = MaskFunctionTest::keepPrefix;

        assertThat(MaskApplier.apply(ACCOUNT, firstThreeOnly)).isEqualTo("ABC***");
    }

    private static String keepPrefix(final String value) {

        if (value.length() <= PREFIX_LENGTH) {

            return "***";
        }
        return value.substring(0, PREFIX_LENGTH) + "***";
    }

    @Test
    void shouldPassNullInputThroughEvenForCustomFunction() {

        final MaskFunction neverReturnsNull = value -> "X";

        assertThat(MaskApplier.apply(null, neverReturnsNull)).isNull();
    }

    @Test
    void shouldRespectCustomFunctionReturningNull() {

        final MaskFunction dropper = value -> null;

        assertThat(MaskApplier.apply(ACCOUNT, dropper)).isNull();
    }

    @Test
    void shouldRejectInstantiationOfNoneSentinel() {

        assertThatThrownBy(MaskFunction.None::new).isInstanceOf(UnsupportedOperationException.class);
    }
}
