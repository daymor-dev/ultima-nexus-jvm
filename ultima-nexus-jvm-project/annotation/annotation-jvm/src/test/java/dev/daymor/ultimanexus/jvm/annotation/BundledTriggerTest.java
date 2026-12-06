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

import java.lang.annotation.Annotation;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Verifies the annotations a bundle may carry survive the jar boundary.
 *
 * <p>
 * A bundling annotation such as {@link CrudApi} declares a whole stack
 * by carrying the individual triggers, and a bundle such as
 * {@link SecuredCrudApi} carries another bundle in turn. Both halves of that must hold at
 * once: a carried annotation needs {@link ElementType#ANNOTATION_TYPE}
 * to be written on the bundle at all, and {@link RetentionPolicy#CLASS}
 * to still be readable from the bundle's class file. Source retention
 * compiles cleanly and then erases the trigger, so a bundle shipped in a
 * jar carries nothing and no code is generated for the types using it.
 * </p>
 *
 * <p>
 * That a bundle really does carry a trigger cannot be asserted here:
 * class-file retention is invisible to reflection, by design. It is
 * covered where it matters, by compiling a bundled entity against the
 * generators.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class BundledTriggerTest {

    static List<Class<? extends Annotation>> carriedAnnotations() {

        return List.of(GenerateStack.class, Queryable.class, Persistence.class, Cached.class, CrudApi.class,
            Secured.class, Observed.class);
    }

    @ParameterizedTest
    @MethodSource("carriedAnnotations")
    @DisplayName("Should keep a carried annotation readable from a bundle's class file")
    void shouldKeepCarriedAnnotationInClassFile(final Class<? extends Annotation> carried) {

        // Arrange
        final Retention retention = carried.getAnnotation(Retention.class);

        // Act / Assert
        assertThat(retention).isNotNull();
        assertThat(retention.value()).isEqualTo(RetentionPolicy.CLASS);
    }

    @ParameterizedTest
    @MethodSource("carriedAnnotations")
    @DisplayName("Should allow a carried annotation to be written on a bundle")
    void shouldAllowCarriedAnnotationOnBundle(final Class<? extends Annotation> carried) {

        // Arrange
        final Target target = carried.getAnnotation(Target.class);

        // Act / Assert
        assertThat(target).isNotNull();
        assertThat(target.value()).contains(ElementType.ANNOTATION_TYPE);
    }
}
