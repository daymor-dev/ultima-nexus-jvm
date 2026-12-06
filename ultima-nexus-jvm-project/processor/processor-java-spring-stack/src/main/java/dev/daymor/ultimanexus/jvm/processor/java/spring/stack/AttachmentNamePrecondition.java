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

package dev.daymor.ultimanexus.jvm.processor.java.spring.stack;

import java.util.List;

import dev.daymor.ultimanexus.jvm.processor.common.storefile.SourceStoreFileConfigReader;
import dev.daymor.ultimanexus.jvm.processor.common.storefile.StoreFileConfigs;
import dev.daymor.ultimanexus.jvm.processor.source.SourceEnvironment;
import dev.daymor.ultimanexus.jvm.processor.source.SourceType;

/**
 * Validates that an entity's attachments carry distinct names.
 *
 * <p>
 * The name is the path segment and the source of every generated type name, so two attachments
 * sharing one would emit two controllers mapped to the same path and two metadata entities with
 * the same class name. The first fails at context startup with an ambiguous-mapping error naming
 * generated classes; the second does not compile. Neither points at the declaration that caused
 * it, so this rejects it where the author can see it.
 * </p>
 *
 * <p>
 * Rejected rather than reported, because there is no correct output to emit: whichever endpoint
 * won, the other attachment would be unreachable while appearing to be declared.
 * </p>
 *
 * {@snippet :
 *
 * boolean ok = AttachmentNamePrecondition.check(type, environment);
 * }
 *
 * @author Malcolm Rozé
 * @see    StoreFileConfigs
 * @since  0.9.0
 */
public final class AttachmentNamePrecondition {

    private AttachmentNamePrecondition() {

        // Not instantiable
    }

    /**
     * Verifies that every {@code @StoreFile} on the type carries a distinct name.
     *
     * @param  type        the source entity declaration, for diagnostics.
     * @param  environment the environment diagnostics are reported through.
     * @return             {@code true} when every name is distinct.
     */
    // PMD reads the compiler-diagnostic error(..) call below as an unguarded logger call.
    @SuppressWarnings("PMD.GuardLogStatement")
    public static boolean check(final SourceType type, final SourceEnvironment environment) {

        final List<String> duplicated = SourceStoreFileConfigReader.readAll(type).duplicatedNames();

        if (duplicated.isEmpty()) {

            return true;
        }
        environment.error("@StoreFile declares the name "
            + String.join(", ", duplicated)
            + " more than once. Each attachment's name is its path segment and the source of its"
            + " generated type names, so two sharing one would put two endpoints at the same path and"
            + " leave the second unreachable. Give each attachment its own name.", type);

        return false;
    }
}
