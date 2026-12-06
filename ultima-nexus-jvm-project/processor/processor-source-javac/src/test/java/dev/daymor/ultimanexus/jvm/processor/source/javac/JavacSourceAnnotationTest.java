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
import java.util.Map;

import javax.lang.model.element.AnnotationMirror;
import javax.lang.model.element.AnnotationValue;
import javax.lang.model.element.AnnotationValueVisitor;
import javax.lang.model.element.ExecutableElement;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.junit.jupiter.MockitoExtension;

import dev.daymor.ultimanexus.jvm.processor.common.testing.ElementMocks;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;

/**
 * Unit tests for the {@code int[]} reads of {@link JavacSourceAnnotation}.
 *
 * <p>
 * javac hands an array attribute over as a list of annotation values, each wrapping one boxed constant; the
 * read has to unwrap every element and keep their order, which is the order an image rendition set lists
 * its sizes in.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@ExtendWith(MockitoExtension.class)
class JavacSourceAnnotationTest {

    /** The attribute the probes write. */
    private static final String SIZES = "sizes";

    /** The small size written. */
    private static final int SMALL = 144;

    /** The large size written. */
    private static final int LARGE = 512;

    @Test
    void shouldReadEveryElementInWrittenOrderWhenTheAttributeIsAnIntArray() {

        // Arrange
        final AnnotationMirror mirror
            = mirrorWith(new ConstantValue(List.of(new ConstantValue(LARGE), new ConstantValue(SMALL))));

        // Act
        final List<Integer> sizes = new JavacSourceAnnotation(mirror).intArrayValue(SIZES);

        // Assert
        assertThat(sizes).containsExactly(LARGE, SMALL);
    }

    @Test
    void shouldReadNothingWhenTheAttributeIsNotWritten() {

        // Arrange
        final AnnotationMirror mirror = mock(AnnotationMirror.class);
        doReturn(Map.of()).when(mirror).getElementValues();

        // Act
        final List<Integer> sizes = new JavacSourceAnnotation(mirror).intArrayValue(SIZES);

        // Assert
        assertThat(sizes).isEmpty();
    }

    private static AnnotationMirror mirrorWith(final AnnotationValue value) {

        final ExecutableElement member = mock(ExecutableElement.class);
        given(member.getSimpleName()).willReturn(ElementMocks.mockName(SIZES));
        final AnnotationMirror mirror = mock(AnnotationMirror.class);
        doReturn(Map.of(member, value)).when(mirror).getElementValues();

        return mirror;
    }

    /** An annotation value carrying a fixed constant, as javac's attribute values do. */
    private static final class ConstantValue implements AnnotationValue {

        /** The carried constant. */
        private final Object carried;

        ConstantValue(final Object carried) {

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
}
