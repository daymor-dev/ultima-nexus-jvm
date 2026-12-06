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

package dev.daymor.ultimanexus.jvm.test.functional.spring;

import java.lang.annotation.Annotation;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.ClassDescriptor;
import org.junit.jupiter.api.ClassOrdererContext;
import org.junit.jupiter.api.Test;
import org.junit.platform.commons.support.AnnotationSupport;
import org.springframework.context.annotation.Configuration;
import org.springframework.test.context.junit.jupiter.SpringJUnitConfig;

import static org.assertj.core.api.Assertions.assertThat;

class ContextConfigurationClassOrdererTest {

    @Test
    void shouldRunClassesSharingOneContextTogetherWhenTheyAreInterleaved() {

        final List<ClassDescriptor> classes = new ArrayList<>(
            List.of(new Descriptor(FirstOnAlpha.class), new Descriptor(Plain.class), new Descriptor(OnlyOnBeta.class),
                new Descriptor(SecondOnAlpha.class), new Descriptor(AnotherPlain.class)));

        new ContextConfigurationClassOrderer().orderClasses(new Context(classes));

        assertThat(classes).extracting(ClassDescriptor::getTestClass)
            .containsExactly(FirstOnAlpha.class, SecondOnAlpha.class, Plain.class, AnotherPlain.class,
                OnlyOnBeta.class);
    }

    @Test
    void shouldKeepTheOriginalOrderWhenEveryClassHasItsOwnContext() {

        final List<ClassDescriptor> classes
            = new ArrayList<>(List.of(new Descriptor(OnlyOnBeta.class), new Descriptor(FirstOnAlpha.class)));

        new ContextConfigurationClassOrderer().orderClasses(new Context(classes));

        assertThat(classes).extracting(ClassDescriptor::getTestClass)
            .containsExactly(OnlyOnBeta.class, FirstOnAlpha.class);
    }

    @Configuration(proxyBeanMethods = false)
    static class AlphaConfig {
        // Configuration marker: no beans needed.
    }

    @Configuration(proxyBeanMethods = false)
    static class BetaConfig {
        // Configuration marker: no beans needed.
    }

    @SpringJUnitConfig(AlphaConfig.class)
    static class FirstOnAlpha {
        // Grouped with SecondOnAlpha.
    }

    @SpringJUnitConfig(AlphaConfig.class)
    static class SecondOnAlpha {
        // Grouped with FirstOnAlpha.
    }

    @SpringJUnitConfig(BetaConfig.class)
    static class OnlyOnBeta {
        // Alone on its configuration.
    }

    static class Plain {
        // Boots no context.
    }

    static class AnotherPlain {
        // Boots no context.
    }

    private record Descriptor(Class<?> testClass) implements ClassDescriptor {

        @Override
        public Class<?> getTestClass() {

            return testClass;
        }

        @Override
        public String getDisplayName() {

            return testClass.getSimpleName();
        }

        @Override
        public boolean isAnnotated(final Class<? extends Annotation> annotationType) {

            return AnnotationSupport.isAnnotated(testClass, annotationType);
        }

        @Override
        public <A extends Annotation> Optional<A> findAnnotation(final Class<A> annotationType) {

            return AnnotationSupport.findAnnotation(testClass, annotationType);
        }

        @Override
        public <A extends Annotation> List<A> findRepeatableAnnotations(final Class<A> annotationType) {

            return AnnotationSupport.findRepeatableAnnotations(testClass, annotationType);
        }
    }

    private record Context(List<ClassDescriptor> classes) implements ClassOrdererContext {

        @Override
        public List<? extends ClassDescriptor> getClassDescriptors() {

            return classes;
        }

        @Override
        public Optional<String> getConfigurationParameter(final String key) {

            return Optional.empty();
        }
    }
}
