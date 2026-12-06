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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.web.exception;

import java.net.URI;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.validation.BeanPropertyBindingResult;
import org.springframework.validation.BindingResult;
import org.springframework.validation.FieldError;

import dev.daymor.ultimanexus.jvm.annotation.ProblemType;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tests {@link ValidationProblemDetailFactory} for body-validation
 * problem-detail rendering.
 *
 * <p>
 * Driven through {@link BindingResult} rather than either stack's
 * exception, because that is the contract both the servlet
 * {@code MethodArgumentNotValidException} and the reactive
 * {@code WebExchangeBindException} hand it — pinning the neutral
 * entry point is what proves one body shape serves both.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ValidationProblemDetailFactoryTest {

    /** Sample base URI configured for the resolver under test. */
    private static final String BASE = "https://docs.example.com/errors/";

    /** Object-name used to construct the test BindingResult. */
    private static final String TARGET_NAME = "widget";

    /** Name of the field that triggers the synthetic validation failure. */
    private static final String FIELD = "name";

    /** Human-readable validation message for the synthetic failure. */
    private static final String MESSAGE = "must not be blank";

    /** Constraint code for the synthetic failure. */
    private static final String CODE = "NotBlank";

    /** The factory under test. */
    private ValidationProblemDetailFactory factory;

    @BeforeEach
    void setUp() {

        factory = new ValidationProblemDetailFactory(new ProblemTypeResolver(new ErrorResponseProperties(BASE)));
    }

    @Test
    void shouldBuildProblemDetailWithFieldErrorsExtension() {

        final BindingResult bindingResult = new BeanPropertyBindingResult(new WidgetRequest(""), TARGET_NAME);
        bindingResult.addError(new FieldError(TARGET_NAME, FIELD, "", false, new String[] {
            CODE
        }, null, MESSAGE));

        final ProblemDetail problem = factory.forBodyValidation(bindingResult);

        assertThat(problem.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST.value());
        assertThat(problem.getTitle()).isEqualTo("Validation Failed");
        assertThat(fieldErrors(problem)).singleElement()
            .isEqualTo(Map.of(ValidationProblemDetailFactory.FIELD_KEY, FIELD,
                ValidationProblemDetailFactory.MESSAGE_KEY, MESSAGE, ValidationProblemDetailFactory.CODE_KEY, CODE));
    }

    @Test
    void shouldSetTypeUriWhenCarrierHasAnnotationAndBaseUriConfigured() {

        final ProblemDetail problem = factory.forBodyValidation(rejected(new WidgetRequest("")));

        assertThat(problem.getType()).isEqualTo(URI.create("https://docs.example.com/errors/widget-validation"));
    }

    @Test
    void shouldOmitTypeWhenCarrierHasNoAnnotation() {

        final ProblemDetail problem = factory.forBodyValidation(rejected(new PlainRequest("")));

        assertThat(problem.getType()).isNull();
    }

    @Test
    void shouldOmitTypeWhenBaseUriUnsetEvenIfCarrierHasAnnotation() {

        final ValidationProblemDetailFactory noBase
            = new ValidationProblemDetailFactory(new ProblemTypeResolver(ErrorResponseProperties.DEFAULTS));

        final ProblemDetail problem = noBase.forBodyValidation(rejected(new WidgetRequest("")));

        assertThat(problem.getType()).isNull();
    }

    @Test
    void shouldNameTheObjectWhenTheRejectionIsGlobal() {

        final BindingResult bindingResult = new BeanPropertyBindingResult(new WidgetRequest(""), TARGET_NAME);
        bindingResult.reject(CODE, MESSAGE);

        final ProblemDetail problem = factory.forBodyValidation(bindingResult);

        assertThat(fieldErrors(problem)).singleElement()
            .satisfies(entry -> assertThat(entry).containsEntry(ValidationProblemDetailFactory.FIELD_KEY, TARGET_NAME))
            .satisfies(entry -> assertThat(entry).containsEntry(ValidationProblemDetailFactory.MESSAGE_KEY, MESSAGE));
    }

    private static BindingResult rejected(final Object target) {

        final BindingResult bindingResult = new BeanPropertyBindingResult(target, TARGET_NAME);
        bindingResult.addError(new FieldError(TARGET_NAME, FIELD, MESSAGE));

        return bindingResult;
    }

    @SuppressWarnings("unchecked")
    private static List<Map<String, Object>> fieldErrors(final ProblemDetail problem) {

        return (List<Map<String, Object>>) problem.getProperties().get(ValidationProblemDetailFactory.ERRORS_PROPERTY);
    }

    @ProblemType("widget-validation")
    private record WidgetRequest(String name) {}

    private record PlainRequest(String name) {}
}
