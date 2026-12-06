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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.webflux.bulk;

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
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.reactive.HandlerMapping;
import org.springframework.web.server.ServerWebExchange;

import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkRequest;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.bulk.BulkItemsValidator;

/**
 * Cascades the validation of a reactive bulk request body into its items.
 *
 * <p>
 * The reactive peer of the blocking {@code BulkItemValidationAdvice}. A {@link BulkRequest} carries its items
 * in a generic list, which bean validation does not descend into by itself, so an invalid item would be stored.
 * This advice attaches a {@link BulkItemsValidator} to the data binder of every bulk request body: each item is
 * validated with the groups the endpoint declares (the controller's own validation groups included), and a
 * violation answers {@code 400 Bad Request} naming the field by position, such as {@code items[2].name}, before
 * anything is written.
 * </p>
 *
 * {@snippet :
 *
 * @Bean
 * ReactiveBulkItemValidationAdvice bulkItemValidationAdvice(ObjectProvider<Validator> validators) {
 *
 *     return new ReactiveBulkItemValidationAdvice(validators);
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    BulkItemsValidator
 * @since  0.9.0
 */
@ControllerAdvice
public class ReactiveBulkItemValidationAdvice {

    /** The validators the bulk items are cascaded through, resolved lazily. */
    private final ObjectProvider<Validator> validators;

    /**
     * Creates the advice.
     *
     * @param validators the application's bean validators; the advice stays inert unless exactly one exists.
     */
    public ReactiveBulkItemValidationAdvice(final ObjectProvider<Validator> validators) {

        this.validators = Objects.requireNonNull(validators, "validators");
    }

    /**
     * Attaches the item validator to the binder of a bulk request body.
     *
     * @param binder   the data binder of the request body being bound.
     * @param exchange the current exchange, read for the handler's validation groups.
     */
    @InitBinder
    public void registerBulkItemsValidator(final WebDataBinder binder, final ServerWebExchange exchange) {

        if (!(binder.getTarget() instanceof BulkRequest<?>)) {

            return;
        }
        final Validator validator = validators.getIfUnique();

        if (validator != null) {

            binder.addValidators(new BulkItemsValidator(smart(validator), declaredGroups(exchange)));
        }
    }

    private static SmartValidator smart(final Validator validator) {

        if (validator instanceof final SmartValidator smartValidator) {

            return smartValidator;
        }
        return new SpringValidatorAdapter(validator);
    }

    private static List<Class<?>> declaredGroups(final ServerWebExchange exchange) {

        final Object handler = exchange.getAttribute(HandlerMapping.BEST_MATCHING_HANDLER_ATTRIBUTE);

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
