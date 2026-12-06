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

import java.util.Objects;

/**
 * A check a command transport runs on the model it is about to write.
 *
 * <p>
 * A REST controller refuses a bad body before the use case runs: the
 * serializer rejects a restricted field the caller may not write, and
 * Spring's binding validates the body's constraints. A message consumer or a
 * command-line command rebuilds the model from its own payload, outside both,
 * and would otherwise hand it to the use case unchecked — so a value refused
 * over HTTP would be stored when it arrives over a broker. Each command
 * transport therefore runs its model through its checks, as a create, as a
 * replacement or as a patch, before calling the input port; a refused model fails the
 * command, naming what is wrong, exactly as the REST surface answers.
 * </p>
 *
 * <p>
 * The contract carries no dependency on a validation or security API: the
 * restricted-field check and the Bean Validation check implement it in the
 * layers that own those concerns, and a transport composes them with
 * {@link #andThen}.
 * </p>
 *
 * <p>
 * A patch names just the fields it changes, so it has its own entry point,
 * {@link #checkPatch}: a check judging a whole model - the constraints of a
 * required field the patch leaves out - accepts it, while the restricted-field
 * check still refuses a restricted field the patch does carry.
 * </p>
 *
 * {@snippet :
 *
 * CommandWriteCheck<OrderModel> checks = fieldAccess.andThen(beanValidation);
 *
 * checks.checkCreate(order); // refuses a restricted field, then any violated constraint
 * }
 *
 * @param  <M> the model type the command writes.
 * @author     Malcolm Rozé
 * @see        RequiredOnCreate
 * @since      0.9.0
 */
public interface CommandWriteCheck<M> {

    /**
     * Returns the check that accepts every model.
     *
     * {@snippet :
     *
     * CommandWriteCheck<OrderModel> checks = CommandWriteCheck.none();
     * }
     *
     * @param  <M> the model type.
     * @return     the accepting check.
     */
    static <M> CommandWriteCheck<M> none() {

        return new CommandWriteCheck<>() {

            @Override
            public void checkCreate(final M model) {

                // Accepts every model.
            }

            @Override
            public void checkReplace(final M model) {

                // Accepts every model.
            }

            @Override
            public void checkPatch(final M model) {

                // Accepts every model.
            }
        };
    }

    /**
     * Checks a model a command is about to create.
     *
     * {@snippet :
     *
     * checks.checkCreate(order);
     * savePort.save(order);
     * }
     *
     * @param model the model to create.
     */
    void checkCreate(M model);

    /**
     * Checks a model a command is about to write over a stored row.
     *
     * {@snippet :
     *
     * checks.checkReplace(order);
     * updatePort.updateById(id, order);
     * }
     *
     * @param model the replacement model.
     */
    void checkReplace(M model);

    /**
     * Checks the partial model a command is about to merge into a stored row.
     *
     * <p>
     * The model carries only the fields the patch changes; every other field
     * keeps its stored value, so a check judging a field the patch leaves out
     * has nothing to judge.
     * </p>
     *
     * {@snippet :
     *
     * checks.checkPatch(partialOrder);
     * patchPort.applyPatchById(id, MergeDtoPatch.of(partialOrder), applier);
     * }
     *
     * @param model the partial model.
     */
    void checkPatch(M model);

    /**
     * Returns the check running this one, then the given one.
     *
     * {@snippet :
     *
     * CommandWriteCheck<OrderModel> checks = fieldAccess.andThen(beanValidation);
     * }
     *
     * @param  next the check run once this one accepts the model.
     * @return      the combined check.
     */
    default CommandWriteCheck<M> andThen(final CommandWriteCheck<M> next) {

        Objects.requireNonNull(next, "next");
        final CommandWriteCheck<M> first = this;
        return new CommandWriteCheck<>() {

            @Override
            public void checkCreate(final M model) {

                first.checkCreate(model);
                next.checkCreate(model);
            }

            @Override
            public void checkReplace(final M model) {

                first.checkReplace(model);
                next.checkReplace(model);
            }

            @Override
            public void checkPatch(final M model) {

                first.checkPatch(model);
                next.checkPatch(model);
            }
        };
    }
}
