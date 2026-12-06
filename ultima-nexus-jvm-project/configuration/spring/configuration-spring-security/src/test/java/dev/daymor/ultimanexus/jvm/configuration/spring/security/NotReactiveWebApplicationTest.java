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

package dev.daymor.ultimanexus.jvm.configuration.spring.security;

import org.junit.jupiter.api.Test;
import org.springframework.boot.web.context.reactive.AnnotationConfigReactiveWebApplicationContext;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.context.annotation.Condition;
import org.springframework.context.annotation.ConditionContext;
import org.springframework.core.io.ResourceLoader;
import org.springframework.core.type.AnnotatedTypeMetadata;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;

/**
 * Unit tests for {@link NotReactiveWebApplication}.
 *
 * <p>
 * Tested directly rather than through a context, because a context cannot show
 * the difference. Auto-configurations with no declared order are applied
 * alphabetically and {@code ReactiveSecurityAutoConfig} sorts ahead of
 * {@code SecurityAutoConfig}, so the reactive accessor registers first and
 * {@code @ConditionalOnMissingBean} suppresses the thread-local one whether this
 * condition is present or not. The guard against a rename flipping that order is
 * therefore only observable here.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class NotReactiveWebApplicationTest {

    /** The condition under test. */
    private final Condition condition = new NotReactiveWebApplication();

    /** Unused by this condition, so one shared instance is enough. */
    private final AnnotatedTypeMetadata metadata = mock(AnnotatedTypeMetadata.class);

    // The condition resolves the reactive context type through the loader the context hands it, so the
    // stub must supply this module's own loader. PMD's J2EE advice to prefer the thread context loader
    // targets deployed application code; here it would resolve against a different, wrong loader.
    @SuppressWarnings("PMD.UseProperClassLoader")
    private boolean matchesFor(final ResourceLoader resourceLoader) {

        final ConditionContext context = mock(ConditionContext.class);
        given(context.getClassLoader()).willReturn(getClass().getClassLoader());
        given(context.getResourceLoader()).willReturn(resourceLoader);
        return condition.matches(context, metadata);
    }

    @Test
    void shouldNotMatchTheReactiveWebStack() {

        assertThat(matchesFor(new AnnotationConfigReactiveWebApplicationContext())).isFalse();
    }

    @Test
    void shouldMatchThePlainApplication() {

        assertThat(matchesFor(new AnnotationConfigApplicationContext())).isTrue();
    }

    // A batch job or CLI reads the same thread-local holder a servlet request does, so the condition
    // must admit them rather than leaving them with no accessor at all.
    @Test
    void shouldMatchWhenTheContextIsNotAnyApplicationContext() {

        assertThat(matchesFor(mock(ResourceLoader.class))).isTrue();
    }
}
