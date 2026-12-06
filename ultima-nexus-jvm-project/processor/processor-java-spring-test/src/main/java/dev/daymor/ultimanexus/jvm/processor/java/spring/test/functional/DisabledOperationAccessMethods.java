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
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.processor.java.spring.test.ControllerSurfaceFlags;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.SpringTestClassNames;

/**
 * Emits the {@code FTDisabledOperationTest} template-method overrides
 * on a generated {@code {Entity}FT} for a partial-CRUD entity.
 *
 * <p>
 * The suite proves that a CRUD verb excluded from
 * {@code @GenerateStack(operations = { ... })} is rejected with
 * {@code 405 Method Not Allowed} while an enabled verb still answers
 * {@code 2xx}. The {@code 405} (rather than {@code 404}) outcome
 * depends on the request reaching a <em>registered path</em> that
 * simply does not handle the method, so the disabled verb is always
 * chosen on a path another enabled operation registers — the by-id
 * path {@code /{base}/{id}} when any by-id operation is exposed, or the
 * collection path {@code /{base}} when a collection operation is.
 * </p>
 *
 * <p>
 * The enabled probe is a verb whose success is deterministic without a
 * request body: a {@code findAll} GET on the collection (an empty list
 * is still {@code 200}), else a {@code findById} GET against a row the
 * override persists on the fly. The suite is skipped when no such
 * enabled / disabled pair exists.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class DisabledOperationAccessMethods {

    /** {@code @Override} GET-method-returning template literal. */
    private static final String GET_METHOD = "return $T.GET";

    /** Codegen statement returning the entity base path verbatim. */
    private static final String RETURN_BASE_PATH = "return getBasePath()";

    /** Codegen statement template appending a non-existent id path segment to the base path. */
    private static final String RETURN_BASE_PATH_WITH_ID = "return getBasePath() + $S + getNonExistentIdPath()";

    private DisabledOperationAccessMethods() {

        // Not instantiable
    }

    /**
     * Returns whether the disabled-operation suite should be mixed in.
     *
     * <p>
     * Requires both a deterministically-{@code 2xx} enabled verb and a
     * disabled verb whose path another enabled operation registers (so
     * the rejection is {@code 405}, not {@code 404}).
     * </p>
     *
     * @param  flags the resolved surface flags
     * @return       {@code true} when the suite applies
     */
    static boolean applies(final ControllerSurfaceFlags flags) {

        return enabledPick(flags) != null && disabledPick(flags) != null;
    }

    /**
     * Adds the disabled-operation template-method overrides to the
     * builder when the suite applies; otherwise leaves the builder
     * untouched.
     *
     * @param typeBuilder the FT class builder
     * @param flags       the resolved surface flags
     */
    static void addAll(final TypeSpec.Builder typeBuilder, final ControllerSurfaceFlags flags) {

        final EnabledProbe enabled = enabledPick(flags);
        final DisabledProbe disabled = disabledPick(flags);

        if (enabled == null || disabled == null) {

            return;
        }
        typeBuilder.addMethod(enabledMethodOverride());
        typeBuilder.addMethod(enabledPathOverride(enabled));
        typeBuilder.addMethod(disabledMethodOverride(disabled));
        typeBuilder.addMethod(disabledPathOverride(disabled));
    }

    private static @Nullable EnabledProbe enabledPick(final ControllerSurfaceFlags flags) {

        if (flags.reads().hasFindAll()) {

            return EnabledProbe.COLLECTION_GET;
        }

        if (flags.reads().hasFindById()) {

            return EnabledProbe.BY_ID_GET;
        }
        return null;
    }

    private static @Nullable DisabledProbe disabledPick(final ControllerSurfaceFlags flags) {

        final DisabledProbe byIdProbe = byIdDisabledPick(flags);

        if (byIdProbe != null) {

            return byIdProbe;
        }

        if (collectionPathRegistered(flags) && !flags.writes().hasSave()) {

            return DisabledProbe.COLLECTION_POST;
        }
        return null;
    }

    private static @Nullable DisabledProbe byIdDisabledPick(final ControllerSurfaceFlags flags) {

        if (!byIdPathRegistered(flags)) {

            return null;
        }
        final DisabledProbe probe;

        if (flags.writes().hasDeleteById()) {

            probe = chooseFirstDisabledMutation(flags);
        } else {

            probe = DisabledProbe.BY_ID_DELETE;
        }
        return probe;
    }

    private static @Nullable DisabledProbe chooseFirstDisabledMutation(final ControllerSurfaceFlags flags) {

        DisabledProbe probe = null;

        if (flags.writes().hasUpdateById()) {

            if (!flags.writes().hasPatchById()) {

                probe = DisabledProbe.BY_ID_PATCH;
            }
        } else {

            probe = DisabledProbe.BY_ID_PUT;
        }
        return probe;
    }

    private static boolean byIdPathRegistered(final ControllerSurfaceFlags flags) {

        return flags.reads().hasFindById()
            || flags.reads().hasExistsById()
            || flags.writes().hasUpdateById()
            || flags.writes().hasPatchById()
            || flags.writes().hasDeleteById();
    }

    private static boolean collectionPathRegistered(final ControllerSurfaceFlags flags) {

        return flags.reads().hasFindAll() || flags.writes().hasSave();
    }

    private static MethodSpec enabledMethodOverride() {

        return MethodSpec.methodBuilder("getEnabledOperationMethod")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(SpringTestClassNames.HTTP_METHOD)
            .addStatement(GET_METHOD, SpringTestClassNames.HTTP_METHOD)
            .build();
    }

    private static MethodSpec enabledPathOverride(final EnabledProbe enabled) {

        final MethodSpec.Builder method = MethodSpec.methodBuilder("getEnabledOperationPath")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(String.class);

        if (enabled == EnabledProbe.BY_ID_GET) {

            return method.addStatement("return getBasePath() + $S + createAndPersistEntityReturningIdPath()", "/")
                .build();
        }
        return method.addStatement(RETURN_BASE_PATH).build();
    }

    private static MethodSpec disabledMethodOverride(final DisabledProbe disabled) {

        return MethodSpec.methodBuilder("getDisabledOperationMethod")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(SpringTestClassNames.HTTP_METHOD)
            .addStatement("return $T.$L", SpringTestClassNames.HTTP_METHOD, disabled.httpMethod)
            .build();
    }

    private static MethodSpec disabledPathOverride(final DisabledProbe disabled) {

        final MethodSpec.Builder method = MethodSpec.methodBuilder("getDisabledOperationPath")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(String.class);

        if (disabled == DisabledProbe.COLLECTION_POST) {

            return method.addStatement(RETURN_BASE_PATH).build();
        }
        return method.addStatement(RETURN_BASE_PATH_WITH_ID, "/").build();
    }

    /** The enabled-probe shape — a deterministically-{@code 2xx} GET. */
    private enum EnabledProbe {

        /** GET on the collection path — an empty list is still {@code 200}. */
        COLLECTION_GET,

        /** GET on a by-id path against a row persisted on the fly. */
        BY_ID_GET
    }

    /** The disabled-probe shape — a verb the controller does not handle on a registered path. */
    private enum DisabledProbe {

        /** {@code DELETE /{base}/{id}}. */
        BY_ID_DELETE("DELETE"),

        /** {@code PUT /{base}/{id}}. */
        BY_ID_PUT("PUT"),

        /** {@code PATCH /{base}/{id}}. */
        BY_ID_PATCH("PATCH"),

        /** {@code POST /{base}}. */
        COLLECTION_POST("POST");

        /** The {@code HttpMethod} enum-constant name. */
        private final String httpMethod;

        DisabledProbe(final String httpMethod) {

            this.httpMethod = httpMethod;
        }
    }
}
