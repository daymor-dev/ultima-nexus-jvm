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

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.TypeSpec;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.ControllerSurfaceFlags;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.SpringTestClassNames;

/**
 * Decides which suites prove the to-one parent of an entity served without a
 * DTO layer is named by an id reference over JSON, and emits the strategy gates
 * they need.
 *
 * <p>
 * The persistence entity is what crosses the wire there, and a lazily loaded
 * parent crosses it as {@code {"id": "..."}} in both directions: a create names
 * it, a replacement and a patch swap it, and a read renders it. The suites seed
 * their parents through the hooks the sub-resource suites already need, so they
 * apply wherever those are emitted.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class ToOneReferenceAccessMethods {

    private ToOneReferenceAccessMethods() {

        // Not instantiable
    }

    /**
     * Returns the suites to mix in, empty when none applies.
     *
     * @param  metadata  the entity metadata
     * @param  flags     the entity's controller surface
     * @param  hasParent whether the entity has a to-one parent the sub-resource hooks seed
     * @return           the suite interfaces
     */
    static List<ClassName> suites(
        final EntityMetadata metadata, final ControllerSurfaceFlags flags, final boolean hasParent) {

        final List<ClassName> suites = new ArrayList<>();

        if (!servesReferenceAsIdOverJson(metadata, hasParent)) {

            return suites;
        }
        suites.add(SpringTestClassNames.FT_TO_ONE_REFERENCE_TEST);

        if (flags.writes().hasUpdateById()) {

            suites.add(SpringTestClassNames.FT_TO_ONE_REFERENCE_REPLACE_TEST);
        }

        if (patchApplies(metadata, flags)) {

            suites.add(SpringTestClassNames.FT_TO_ONE_REFERENCE_PATCH_TEST);
        }
        return suites;
    }

    /**
     * Disables, on the generated class, the patch strategies the entity does not accept.
     *
     * @param typeBuilder the FT class builder
     * @param metadata    the entity metadata
     * @param flags       the entity's controller surface
     * @param hasParent   whether the entity has a to-one parent the sub-resource hooks seed
     */
    static void addPatchGates(
        final TypeSpec.Builder typeBuilder, final EntityMetadata metadata, final ControllerSurfaceFlags flags,
        final boolean hasParent) {

        if (!servesReferenceAsIdOverJson(metadata, hasParent) || !patchApplies(metadata, flags)) {

            return;
        }

        if (!PatchAccessMethods.acceptsMergePatch(metadata)) {

            typeBuilder.addMethod(strategyDisabled("isReferenceMergePatchEnabled"));
        }

        if (!PatchAccessMethods.acceptsJsonPatch(metadata)) {

            typeBuilder.addMethod(strategyDisabled("isReferenceJsonPatchEnabled"));
        }
    }

    private static boolean servesReferenceAsIdOverJson(final EntityMetadata metadata, final boolean hasParent) {

        return hasParent && metadata.naming().dtoTypology().isSame() && metadata.adapterPlan().hasJpaOutput();
    }

    private static boolean patchApplies(final EntityMetadata metadata, final ControllerSurfaceFlags flags) {

        return flags.writes().hasPatchById()
            && (PatchAccessMethods.acceptsMergePatch(metadata) || PatchAccessMethods.acceptsJsonPatch(metadata));
    }

    private static MethodSpec strategyDisabled(final String name) {

        return MethodSpec.methodBuilder(name)
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(boolean.class)
            .addStatement("return false")
            .build();
    }
}
