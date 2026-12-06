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

package dev.daymor.ultimanexus.jvm.infrastructure.validation;

import java.util.List;
import java.util.Objects;

import jakarta.validation.Validator;

import dev.daymor.ultimanexus.jvm.application.contract.writable.CommandValidator;
import dev.daymor.ultimanexus.jvm.application.contract.writable.CommandWriteCheck;

/**
 * The Bean Validation {@link CommandValidator}, building each entity's
 * constraint check over the application's validator.
 *
 * <p>
 * Registered by the framework's validation auto-configuration beside the
 * validator itself, so a command transport validates exactly when a REST
 * body does.
 * </p>
 *
 * {@snippet :
 *
 * CommandValidator commands = new BeanCommandValidator(validator);
 *
 * CommandWriteCheck<OrderModel> check = commands.checking(createGroups, replaceGroups);
 * }
 *
 * @author Malcolm Rozé
 * @see    BeanCommandValidation
 * @since  0.9.0
 */
public final class BeanCommandValidator implements CommandValidator {

    /** The application's validator every check runs. */
    private final Validator validator;

    /**
     * Creates the validator over the application's Bean Validation provider.
     *
     * @param beanValidator the application's validator.
     */
    public BeanCommandValidator(final Validator beanValidator) {

        this.validator = Objects.requireNonNull(beanValidator, "beanValidator");
    }

    @Override
    public <M> CommandWriteCheck<M> checking(final List<Class<?>> createGroups, final List<Class<?>> replaceGroups) {

        return new BeanCommandValidation<>(validator, createGroups, replaceGroups);
    }
}
