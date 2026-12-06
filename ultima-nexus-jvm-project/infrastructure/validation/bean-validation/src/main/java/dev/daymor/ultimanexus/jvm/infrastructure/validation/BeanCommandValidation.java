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

import dev.daymor.ultimanexus.jvm.application.contract.writable.CommandWriteCheck;

/**
 * The Bean Validation {@link CommandWriteCheck}, validating a command's model
 * against the groups its REST peer names.
 *
 * <p>
 * Built by {@link BeanCommandValidator} with the create and replacement
 * groups the generated wiring resolved at compile time, so a model refused
 * over REST is refused over every command transport, with the same field
 * messages.
 * </p>
 *
 * {@snippet :
 *
 * CommandWriteCheck<OrderModel> check
 *     = new BeanCommandValidation<>(validator, List.of(Default.class, RequiredOnCreate.class), List.of(Default.class));
 * }
 *
 * @param  <M>           the model type the command writes.
 * @param  validator     the application's validator.
 * @param  createGroups  the groups a create is validated against, in order.
 * @param  replaceGroups the groups a replacement is validated against, in order.
 * @author               Malcolm Rozé
 * @see                  BeanValidation
 * @since                0.9.0
 */
public record BeanCommandValidation<M>(Validator validator, List<Class<?>> createGroups, List<Class<?>> replaceGroups)
    implements CommandWriteCheck<M> {

    /**
     * Canonical constructor rejecting a missing collaborator and copying the
     * group lists.
     *
     * @param validator     the application's validator.
     * @param createGroups  the groups a create is validated against, in order.
     * @param replaceGroups the groups a replacement is validated against, in order.
     */
    public BeanCommandValidation {

        Objects.requireNonNull(validator, "validator");
        createGroups = List.copyOf(createGroups);
        replaceGroups = List.copyOf(replaceGroups);
    }

    @Override
    public void checkCreate(final M model) {

        BeanValidation.validated(validator, model, createGroups.toArray(Class<?>[]::new));
    }

    @Override
    public void checkReplace(final M model) {

        BeanValidation.validated(validator, model, replaceGroups.toArray(Class<?>[]::new));
    }

    @Override
    public void checkPatch(final M model) {

        // A patch names only the fields it changes: the constraints of a whole model, which would refuse a required
        // field the patch leaves out, do not apply to it.
    }
}
