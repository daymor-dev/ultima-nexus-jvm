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

package dev.daymor.ultimanexus.jvm.processor.java.spring;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeName;

import dev.daymor.ultimanexus.jvm.processor.common.internal.Internal;

/**
 * Names the service methods a write weave overrides, and the type they return.
 *
 * <p>
 * A create and an update each reach the persistence port through two entry points:
 * the plain one returning the saved model, and the versioned one returning it
 * paired with the freshness snapshot a conditional-request controller needs. The
 * plain form delegates to the versioned one and discards the snapshot, which makes
 * the versioned method the single seam every write passes through — and therefore
 * the only one a weave has to override to decorate both. Weaving the plain form
 * instead would leave an entity whose controller asks for a snapshot undecorated,
 * since its adapter only ever calls the versioned form.
 * </p>
 *
 * {@snippet :
 * MethodSpec.methodBuilder(WriteSeam.SAVE).returns(WriteSeam.versionedResultOf(domain)).build();
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@Internal
public final class WriteSeam {

    /** The single save seam both save entry points route through. */
    public static final String SAVE = "saveVersioned";

    /** The single update seam both update entry points route through. */
    public static final String UPDATE_BY_ID = "updateByIdVersioned";

    private WriteSeam() {

        // Not instantiable
    }

    /**
     * Returns the {@code VersionedResult<Domain>} type a write seam returns.
     *
     * @param  domain the entity's domain model type
     * @return        the parameterized versioned-result type
     */
    public static TypeName versionedResultOf(final ClassName domain) {

        return ParameterizedTypeName.get(SpringClassNames.VERSIONED_RESULT, domain);
    }
}
