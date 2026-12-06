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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.projection;

import java.lang.reflect.Method;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.core.MethodParameter;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.context.request.ServletWebRequest;

import dev.daymor.ultimanexus.jvm.application.exception.InvalidInputException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link FieldsParamArgumentResolver} backed by a
 * {@link MockHttpServletRequest} so the resolver exercises real
 * query-string parsing instead of mocked stubs. Covers the
 * repeated / comma-separated / blank-token shapes, request-order
 * preservation, the absent-parameter empty result, and the
 * {@code ?fields=} + {@code ?expand=} conflict rejection.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class FieldsParamArgumentResolverTest {

    /** Field-selection parameter name. */
    private static final String FIELDS_PARAM = "fields";

    /** Eager-fetch parameter name. */
    private static final String EXPAND_PARAM = "expand";

    /** Sample field name. */
    private static final String ID = "id";

    /** Sample field name. */
    private static final String NAME = "name";

    /** Sample relationship name used by the expand-conflict tests. */
    private static final String COMPANY = "company";

    /** Resolver under test. */
    private FieldsParamArgumentResolver resolver;

    /** Mocked servlet request feeding query parameters. */
    private MockHttpServletRequest servletRequest;

    @BeforeEach
    void setUp() {

        resolver = new FieldsParamArgumentResolver();
        servletRequest = new MockHttpServletRequest();
    }

    private FieldsParam resolve() {

        return (FieldsParam) resolver.resolveArgument(null, null, new ServletWebRequest(servletRequest), null);
    }

    private static MethodParameter parameterOf(final String methodName, final Class<?> argType) {

        try {

            final Method method = Handler.class.getDeclaredMethod(methodName, argType);
            return new MethodParameter(method, 0);
        } catch (final NoSuchMethodException exception) {

            throw new IllegalStateException(exception);
        }
    }

    /** Controller-shaped fixture whose method signatures back the supportsParameter reflection lookups. */
    static final class Handler {

        void accepts(final FieldsParam fields) {

            // Reflection target only — resolved by parameterOf
        }

        void rejects(final String other) {

            // Reflection target only — resolved by parameterOf
        }
    }

    @Nested
    class SupportsParameter {

        @Test
        void shouldSupportFieldsParamParameter() {

            assertThat(resolver.supportsParameter(parameterOf("accepts", FieldsParam.class))).isTrue();
        }

        @Test
        void shouldNotSupportOtherParameterTypes() {

            assertThat(resolver.supportsParameter(parameterOf("rejects", String.class))).isFalse();
        }
    }

    @Nested
    class Resolution {

        @Test
        void shouldReturnAbsentEmptyWhenNoFieldsParameter() {

            final FieldsParam result = resolve();

            assertThat(result.present()).isFalse();
            assertThat(result.fieldNames()).isEmpty();
        }

        @Test
        void shouldBindRepeatedFieldsValues() {

            servletRequest.addParameter(FIELDS_PARAM, ID);
            servletRequest.addParameter(FIELDS_PARAM, NAME);

            final FieldsParam result = resolve();

            assertThat(result.present()).isTrue();
            assertThat(result.fieldNames()).containsExactly(ID, NAME);
        }

        @Test
        void shouldBindCommaSeparatedFieldsValue() {

            servletRequest.addParameter(FIELDS_PARAM, ID + ',' + NAME);

            final FieldsParam result = resolve();

            assertThat(result.fieldNames()).containsExactly(ID, NAME);
        }

        @Test
        void shouldTrimAndDropBlankTokens() {

            servletRequest.addParameter(FIELDS_PARAM, " " + ID + " , , " + NAME + " ");

            final FieldsParam result = resolve();

            assertThat(result.fieldNames()).containsExactly(ID, NAME);
        }

        @Test
        void shouldPreserveRequestOrder() {

            servletRequest.addParameter(FIELDS_PARAM, NAME + ',' + ID);

            final FieldsParam result = resolve();

            assertThat(result.fieldNames()).containsExactly(NAME, ID);
        }

        @Test
        void shouldMarkPresentWithEmptyListWhenAllTokensBlank() {

            servletRequest.addParameter(FIELDS_PARAM, " , ");

            final FieldsParam result = resolve();

            assertThat(result.present()).isTrue();
            assertThat(result.fieldNames()).isEmpty();
        }
    }

    @Nested
    class ExpandConflict {

        @Test
        void shouldRejectWhenFieldsAndExpandBothPresent() {

            servletRequest.addParameter(FIELDS_PARAM, ID);
            servletRequest.addParameter(EXPAND_PARAM, COMPANY);

            assertThatThrownBy(FieldsParamArgumentResolverTest.this::resolve).isInstanceOf(InvalidInputException.class)
                .hasMessageContaining("cannot be combined");
        }

        @Test
        void shouldNotRejectWhenExpandIsBlank() {

            servletRequest.addParameter(FIELDS_PARAM, ID);
            servletRequest.addParameter(EXPAND_PARAM, "  ");

            final FieldsParam result = resolve();

            assertThat(result.fieldNames()).containsExactly(ID);
        }

        @Test
        void shouldNotRejectWhenFieldsResolvesToEmpty() {

            servletRequest.addParameter(FIELDS_PARAM, " , ");
            servletRequest.addParameter(EXPAND_PARAM, COMPANY);

            final FieldsParam result = resolve();

            assertThat(result.fieldNames()).isEmpty();
        }
    }
}
