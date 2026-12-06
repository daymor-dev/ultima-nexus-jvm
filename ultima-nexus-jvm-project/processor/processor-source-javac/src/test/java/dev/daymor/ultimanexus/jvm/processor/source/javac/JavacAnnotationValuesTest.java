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

package dev.daymor.ultimanexus.jvm.processor.source.javac;

import java.util.List;

import javax.lang.model.element.AnnotationValue;
import javax.lang.model.element.AnnotationValueVisitor;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Verifies the annotation-value unwrapping helper.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class JavacAnnotationValuesTest {

    /** The constant the wrapping probes carry. */
    private static final String CONSTANT = "voucher";

    /** Seconds a fixed-point probe may take before it is treated as looping. */
    private static final int LOOP_TIMEOUT_SECONDS = 5;

    @Test
    @DisplayName("Should return a plain constant unchanged")
    void shouldReturnPlainConstantUnchanged() {

        // Assert
        assertThat(JavacAnnotationValues.unwrap(CONSTANT)).isEqualTo(CONSTANT);
    }

    @Test
    @DisplayName("Should strip an annotation-value wrapper")
    void shouldStripAnnotationValueWrapper() {

        // Assert
        assertThat(JavacAnnotationValues.unwrap(new FixedValue(CONSTANT))).isEqualTo(CONSTANT);
    }

    @Test
    @DisplayName("Should collapse a single-element list to its element")
    void shouldCollapseSingleElementList() {

        // Assert
        assertThat(JavacAnnotationValues.unwrap(List.of(new FixedValue(CONSTANT)))).isEqualTo(CONSTANT);
    }

    @Test
    @DisplayName("Should return an empty list unchanged rather than looping")
    void shouldReturnEmptyListUnchanged() {

        // Assert
        assertThat(JavacAnnotationValues.unwrap(List.of())).isEqualTo(List.of());
    }

    /**
     * A nested annotation is its own value: javac's compound attribute returns
     * {@code this} from {@code getValue()}. Unwrapping must reach that fixed
     * point and stop; before this was handled, the walk spun forever and hung
     * the whole annotation-processing round.
     */
    @Test
    @Timeout(LOOP_TIMEOUT_SECONDS)
    @DisplayName("Should stop at a self-returning value instead of looping forever")
    void shouldStopAtSelfReturningValue() {

        // Arrange
        final SelfReturningValue nested = new SelfReturningValue();

        // Assert
        assertThat(JavacAnnotationValues.unwrap(nested)).isSameAs(nested);
    }

    @Test
    @Timeout(LOOP_TIMEOUT_SECONDS)
    @DisplayName("Should stop at a self-returning value reached through a list")
    void shouldStopAtSelfReturningValueInsideList() {

        // Arrange
        final SelfReturningValue nested = new SelfReturningValue();

        // Assert
        assertThat(JavacAnnotationValues.unwrap(List.of(nested))).isSameAs(nested);
    }

    /** An annotation value carrying a fixed constant. */
    private static final class FixedValue implements AnnotationValue {

        /** The carried constant. */
        private final Object carried;

        FixedValue(final Object carried) {

            this.carried = carried;
        }

        @Override
        public Object getValue() {

            return carried;
        }

        @Override
        public <R, P> R accept(final AnnotationValueVisitor<R, P> visitor, final P parameter) {

            return visitor.visit(this, parameter);
        }
    }

    /** An annotation value that is its own value, as a nested annotation is. */
    private static final class SelfReturningValue implements AnnotationValue {

        @Override
        public Object getValue() {

            return this;
        }

        @Override
        public <R, P> R accept(final AnnotationValueVisitor<R, P> visitor, final P parameter) {

            return visitor.visit(this, parameter);
        }
    }
}
