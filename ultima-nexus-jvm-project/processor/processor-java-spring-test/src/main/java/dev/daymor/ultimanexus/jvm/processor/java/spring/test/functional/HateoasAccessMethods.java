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

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.TypeSpec;

import dev.daymor.ultimanexus.jvm.processor.java.spring.test.ControllerSurfaceFlags;

/**
 * Emits the {@code FTHateoasLinksTest} template-method overrides on a
 * generated {@code {Entity}FT} for a {@code @Queryable(hateoas =
 * true)} entity.
 *
 * <p>
 * The HATEOAS link suites read the HAL {@code self} / {@code edit}
 * rels off a single-resource body and the {@code _embedded} envelope
 * off the collection body, all using template methods the functional
 * emitter already supplies. The only override this contributes is
 * {@code isWritable()} — the IANA {@code edit} link is only present
 * when the resource exposes a write surface, so a read-only resource
 * carries no {@code edit} link, and the edit-link suite asserts that
 * absence.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class HateoasAccessMethods {

    private HateoasAccessMethods() {

        // Not instantiable
    }

    /**
     * Returns whether the HATEOAS link suite should be mixed in.
     *
     * <p>
     * The suite needs a single-resource read (the {@code self} /
     * {@code edit} rels live on a GET-by-id body); the HATEOAS starter
     * must also be on the test classpath. The {@code _embedded}
     * collection assertion is its own suite, {@link #embeddedApplies}, so
     * an entity whose operations omit {@code FIND_ALL} still contributes
     * the single-resource link assertions.
     * </p>
     *
     * @param  flags the resolved surface flags
     * @return       {@code true} when the suite applies
     */
    static boolean applies(final ControllerSurfaceFlags flags) {

        return flags.behaviour().isHateoasEnabled() && flags.classpath().hateoas() && flags.reads().hasFindById();
    }

    /**
     * Returns whether the {@code _embedded} collection suite should be mixed in: the link suite applies and the
     * entity exposes a {@code findAll} collection endpoint to carry the block.
     *
     * @param  flags the resolved surface flags
     * @return       {@code true} when the suite applies
     */
    static boolean embeddedApplies(final ControllerSurfaceFlags flags) {

        return applies(flags) && flags.reads().hasFindAll();
    }

    /**
     * Adds the HATEOAS template-method overrides to the builder when
     * the suite applies; otherwise leaves the builder untouched.
     *
     * <p>
     * The {@code edit} rel is present exactly when the entity exposes a write surface: the generated suite
     * authenticates with every read and write role the entity declares, so a write restricted to a role is still
     * one the caller may make, and the link builder offers the rel to a caller holding that role.
     * </p>
     *
     * @param typeBuilder the FT class builder
     * @param flags       the resolved surface flags
     */
    static void addAll(final TypeSpec.Builder typeBuilder, final ControllerSurfaceFlags flags) {

        if (applies(flags)) {

            typeBuilder.addMethod(writableOverride(hasWriteSurface(flags)));
        }
    }

    private static boolean hasWriteSurface(final ControllerSurfaceFlags flags) {

        final ControllerSurfaceFlags.Writes writes = flags.writes();
        return writes.hasSave() || writes.hasUpdateById() || writes.hasPatchById() || writes.hasDeleteById();
    }

    private static MethodSpec writableOverride(final boolean value) {

        return MethodSpec.methodBuilder("isWritable")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(boolean.class)
            .addStatement("return $L", value)
            .build();
    }
}
