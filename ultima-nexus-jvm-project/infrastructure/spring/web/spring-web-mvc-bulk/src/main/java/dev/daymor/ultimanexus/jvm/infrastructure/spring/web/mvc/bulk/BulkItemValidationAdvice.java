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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.bulk;

import java.util.List;
import java.util.Objects;

import jakarta.validation.Validator;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.validation.SmartValidator;
import org.springframework.validation.annotation.Validated;
import org.springframework.validation.beanvalidation.SpringValidatorAdapter;
import org.springframework.web.bind.WebDataBinder;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.InitBinder;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerMapping;

import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkRequest;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.bulk.BulkItemsValidator;

/**
 * Validates every item of a bulk request body before the bulk endpoint runs.
 *
 * <p>
 * Registers a {@link BulkItemsValidator} on the binder Spring MVC creates for
 * a {@code @RequestBody BulkRequest} — the body of the bulk create and bulk
 * replace endpoints — so the items are validated together with the envelope,
 * with the validation groups the body parameter declares and, when the
 * controller class declares its own groups with {@code @Validated}, those in
 * place of the default group. An invalid item fails the binding: Spring raises
 * its standard {@code MethodArgumentNotValidException}, answered as a
 * {@code 400 Bad Request} problem detail whose {@code errors} name each field
 * by item, e.g. {@code items[2].name}. The request never reaches the service,
 * so nothing is written.
 * </p>
 *
 * <p>
 * The item validator is the application's Bean Validation {@link Validator}
 * — the one validating single-row request bodies — looked up per request, so
 * an application with no Bean Validation provider validates neither.
 * </p>
 *
 * {@snippet :
 *
 * @Bean
 * BulkItemValidationAdvice bulkItemValidationAdvice(ObjectProvider<Validator> validators) {
 *
 *     return new BulkItemValidationAdvice(validators);
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    BulkItemsValidator
 * @since  0.9.0
 */
@ControllerAdvice
public class BulkItemValidationAdvice {

    /** The application's Bean Validation validators. */
    private final ObjectProvider<Validator> validators;

    /**
     * Creates the advice over the application's Bean Validation validators.
     *
     * @param validators the provider of the application's validator, never
     *                   {@code null}.
     */
    public BulkItemValidationAdvice(final ObjectProvider<Validator> validators) {

        this.validators = Objects.requireNonNull(validators, "validators");
    }

    /**
     * Adds the bulk item validator to the binder of a bulk request body; leaves
     * every other binder untouched.
     *
     * @param binder  the binder Spring MVC created for a handler argument.
     * @param request the current request, carrying the matched handler.
     */
    @InitBinder
    public void registerBulkItemsValidator(final WebDataBinder binder, final NativeWebRequest request) {

        if (!(binder.getTarget() instanceof BulkRequest<?>)) {

            return;
        }
        final Validator validator = validators.getIfUnique();

        if (validator != null) {

            binder.addValidators(new BulkItemsValidator(smart(validator), declaredGroups(request)));
        }
    }

    private static SmartValidator smart(final Validator validator) {

        if (validator instanceof final SmartValidator smartValidator) {

            return smartValidator;
        }
        return new SpringValidatorAdapter(validator);
    }

    private static List<Class<?>> declaredGroups(final NativeWebRequest request) {

        final Object handler
            = request.getAttribute(HandlerMapping.BEST_MATCHING_HANDLER_ATTRIBUTE, RequestAttributes.SCOPE_REQUEST);

        if (!(handler instanceof final HandlerMethod handlerMethod)) {

            return List.of();
        }
        final Validated validated
            = AnnotatedElementUtils.findMergedAnnotation(handlerMethod.getBeanType(), Validated.class);

        if (validated == null) {

            return List.of();
        }
        return List.of(validated.value());
    }
}
