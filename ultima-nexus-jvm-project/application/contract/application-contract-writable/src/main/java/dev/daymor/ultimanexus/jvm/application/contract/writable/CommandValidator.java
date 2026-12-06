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

package dev.daymor.ultimanexus.jvm.application.contract.writable;

import java.util.List;

/**
 * Builds the constraint check a command transport runs on the model it
 * writes, for the validation groups the entity's REST peer names.
 *
 * <p>
 * The application's validation configuration provides one, backed by its
 * Bean Validation provider; the generated message consumers and command-line
 * commands ask it for a {@link CommandWriteCheck} per entity with the create
 * and replacement groups resolved at compile time, so a model refused over
 * REST is refused over every command transport. An application that
 * configures no validation uses {@link #none()} — its REST bodies go
 * unvalidated then too.
 * </p>
 *
 * {@snippet :
 *
 * CommandWriteCheck<OrderModel> check
 *     = validator.checking(List.of(Default.class, RequiredOnCreate.class), List.of(Default.class));
 * }
 *
 * @author Malcolm Rozé
 * @see    CommandWriteCheck
 * @since  0.9.0
 */
public interface CommandValidator {

    /**
     * Returns the validator whose every check accepts every model.
     *
     * {@snippet :
     *
     * CommandValidator validator = validators.getIfAvailable(CommandValidator::none);
     * }
     *
     * @return the accepting validator.
     */
    static CommandValidator none() {

        return new CommandValidator() {

            @Override
            public <M> CommandWriteCheck<M> checking(
                final List<Class<?>> createGroups, final List<Class<?>> replaceGroups) {

                return CommandWriteCheck.none();
            }
        };
    }

    /**
     * Returns the check validating a create against the create groups and a
     * replacement against the replacement groups.
     *
     * {@snippet :
     *
     * CommandWriteCheck<OrderModel> check = validator.checking(createGroups, replaceGroups);
     * }
     *
     * @param  <M>           the model type.
     * @param  createGroups  the groups a create is validated against, in order.
     * @param  replaceGroups the groups a replacement is validated against, in order.
     * @return               the check.
     */
    <M> CommandWriteCheck<M> checking(List<Class<?>> createGroups, List<Class<?>> replaceGroups);
}
