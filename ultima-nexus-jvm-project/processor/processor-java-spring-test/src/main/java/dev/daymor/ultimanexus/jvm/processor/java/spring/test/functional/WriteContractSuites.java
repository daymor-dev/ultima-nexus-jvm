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

package dev.daymor.ultimanexus.jvm.processor.java.spring.test.functional;

import java.util.ArrayList;
import java.util.List;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.TypeSpec;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.ControllerSurfaceFlags;

/**
 * Mixes the suites asserting what a create may and must carry into a
 * generated FT class.
 *
 * <p>
 * Groups the state-machine suite — a created entity starts in the machine's
 * initial state, whatever the body carried — the required-on-create suite
 * — a create missing a required field answers {@code 400} naming it — and its
 * bulk peer — a bulk create with such an item answers {@code 400} naming
 * {@code items[i].<field>} and stores nothing — behind one entry point, so
 * the FT emitter adds the write contract as a whole.
 * </p>
 *
 * {@snippet :
 * interfaces.addAll(WriteContractSuites.mixins(metadata, flags));
 * WriteContractSuites.addAll(typeBuilder, metadata, flags);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class WriteContractSuites {

    private WriteContractSuites() {

        // Not instantiable
    }

    /**
     * Returns the write-contract mixins that apply to the entity.
     *
     * @param  metadata the entity metadata
     * @param  flags    the resolved surface flags
     * @return          the mixins, in the order they are implemented
     */
    static List<ClassName> mixins(final EntityMetadata metadata, final ControllerSurfaceFlags flags) {

        final List<ClassName> mixins = new ArrayList<>(3);
        StateMachineAccessMethods.mixinOf(metadata, flags).ifPresent(mixins::add);
        RequiredOnCreateAccessMethods.mixinOf(metadata, flags).ifPresent(mixins::add);
        BulkRequiredFieldAccessMethods.mixinOf(metadata, flags).ifPresent(mixins::add);
        return mixins;
    }

    /**
     * Adds the override hooks of every applying write-contract suite.
     *
     * @param typeBuilder the FT class builder
     * @param metadata    the entity metadata
     * @param flags       the resolved surface flags
     */
    static void addAll(
        final TypeSpec.Builder typeBuilder, final EntityMetadata metadata, final ControllerSurfaceFlags flags) {

        StateMachineAccessMethods.addAll(typeBuilder, metadata, flags);
        RequiredOnCreateAccessMethods.addAll(typeBuilder, metadata, flags);
        BulkRequiredFieldAccessMethods.addAll(typeBuilder, metadata, flags);
    }
}
