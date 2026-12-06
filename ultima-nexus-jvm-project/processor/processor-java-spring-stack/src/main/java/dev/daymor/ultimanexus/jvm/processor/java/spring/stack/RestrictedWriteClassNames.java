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

import com.squareup.javapoet.ClassName;

/**
 * The framework types the generated restricted-field checks name, kept in one
 * place so each generator emitting a check refers to the same types.
 *
 * {@snippet :
 *
 * CodeBlock none = CodeBlock.of("$T.none()", RestrictedWriteClassNames.RESTRICTED_FIELD_WRITES);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class RestrictedWriteClassNames {

    /** {@code RestrictedFieldWrites} — the restricted fields of one entity and their check. */
    static final ClassName RESTRICTED_FIELD_WRITES = ClassName.get(Packages.SECURITY_CONTRACT, "RestrictedFieldWrites");

    /** {@code RestrictedFieldWrite} — one field only some roles may write. */
    static final ClassName RESTRICTED_FIELD_WRITE = ClassName.get(Packages.SECURITY_CONTRACT, "RestrictedFieldWrite");

    /** {@code MaskedReadWrite} — one field a principal without its roles reads masked. */
    static final ClassName MASKED_READ_WRITE = ClassName.get(Packages.SECURITY_CONTRACT, "MaskedReadWrite");

    /** {@code MaskStrategy} — how a read masks a field. */
    static final ClassName MASK_STRATEGY = ClassName.get("dev.daymor.ultimanexus.jvm.annotation", "MaskStrategy");

    /** {@code WriteKind} — whether a checked write creates a row or replaces part of one. */
    static final ClassName WRITE_KIND = ClassName.get(Packages.SECURITY_CONTRACT, "WriteKind");

    /** {@code CommandFieldAccess} — the restricted-field check a command surface applies to a model. */
    static final ClassName COMMAND_FIELD_ACCESS = ClassName.get(Packages.SECURITY_CONTRACT, "CommandFieldAccess");

    private RestrictedWriteClassNames() {

        // Not instantiable
    }

    /**
     * The package-name constants the class names are built from.
     *
     * @author Malcolm Rozé
     * @since  0.9.0
     */
    static final class Packages {

        /** The package of the vendor-neutral security contracts. */
        static final String SECURITY_CONTRACT = "dev.daymor.ultimanexus.jvm.application.contract.security";

        private Packages() {

            // Not instantiable
        }
    }
}
