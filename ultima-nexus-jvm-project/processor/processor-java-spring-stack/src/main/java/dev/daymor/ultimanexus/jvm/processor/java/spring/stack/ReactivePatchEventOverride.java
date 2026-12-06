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

import java.util.concurrent.Flow;
import java.util.function.Predicate;

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterSpec;
import com.squareup.javapoet.ParameterizedTypeName;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.java.spring.ReactorClassNames;
import dev.daymor.ultimanexus.jvm.processor.java.spring.SpringClassNames;

/**
 * The reactive service override that publishes the updated event after a patch.
 *
 * <p>
 * A patch is an update: the history trail and every subscriber to the updated event must see it, whether it
 * arrived as a single-row patch, as an item of a bulk patch or as one row of a filtered patch. Each of those
 * runs through the service's {@code applyPatchById}, so overriding it once covers them all.
 * </p>
 *
 * {@snippet :
 *
 * builder.addMethod(ReactivePatchEventOverride.unowned(metadata, domainType));
 * }
 *
 * @author Malcolm Rozé
 * @see    ReactiveServiceEventWeave
 * @since  0.9.0
 */
final class ReactivePatchEventOverride {

    /** The single-row patch the override replaces. */
    private static final String METHOD = "applyPatchById";

    /** The identifier parameter. */
    private static final String ID = "id";

    /** The patch document parameter. */
    private static final String PATCH = "patch";

    /** The patch applier parameter. */
    private static final String APPLIER = "applier";

    /** The version precondition parameter. */
    private static final String PRECONDITION = "precondition";

    /** The acting scope parameter of an owned entity. */
    private static final String SCOPE = "scope";

    /** The saved row the event announces. */
    private static final String SAVED = "saved";

    /** The publisher field. */
    private static final String PUBLISHER = "eventPublisher";

    /** The tail publishing the event and returning the saved row. */
    private static final String PUBLISH_AND_RETURN_TAIL
        = ".flatMap($N -> $T.toMono($N.publish(new $T($N))).thenReturn($N))))";

    private ReactivePatchEventOverride() {

        // Not instantiable
    }

    /**
     * The override of an unowned entity's service.
     *
     * @param  metadata the entity.
     * @param  domain   the domain type the service writes and returns.
     * @return          the override.
     */
    static MethodSpec unowned(final EntityMetadata metadata, final ClassName domain) {

        return signature(MethodSpec.methodBuilder(METHOD), metadata, domain)
            .addStatement(
                "return transactional($T.toFlow($T.toMono($T.super.applyPatchById($N, $N, $N, $N))"
                    + PUBLISH_AND_RETURN_TAIL,
                ReactorClassNames.REACTOR_FLOW, ReactorClassNames.REACTOR_FLOW,
                ReactiveStackClassNames.REACTIVE_SERVICE_PATCH_BY_ID, ID, PATCH, APPLIER, PRECONDITION, SAVED,
                ReactorClassNames.REACTOR_FLOW, PUBLISHER, updatedEvent(metadata), SAVED, SAVED)
            .build();
    }

    /**
     * The override of an owned entity's service, which implements the scope-taking patch.
     *
     * @param  metadata the entity.
     * @param  domain   the domain type the service writes and returns.
     * @return          the override.
     */
    static MethodSpec owned(final EntityMetadata metadata, final ClassName domain) {

        final MethodSpec.Builder method = MethodSpec.methodBuilder(METHOD)
            .addParameter(ParameterSpec.builder(R2dbcClassNames.OWNERSHIP_SCOPE, SCOPE, Modifier.FINAL).build());
        return signature(method, metadata, domain)
            .addStatement(
                "return transactional($T.toFlow($T.toMono($T.super.applyPatchById($N, $N, $N, $N, $N))"
                    + PUBLISH_AND_RETURN_TAIL,
                ReactorClassNames.REACTOR_FLOW, ReactorClassNames.REACTOR_FLOW,
                ReactiveStackClassNames.REACTIVE_SERVICE_PATCH_BY_ID_OWNED, SCOPE, ID, PATCH, APPLIER, PRECONDITION,
                SAVED, ReactorClassNames.REACTOR_FLOW, PUBLISHER, updatedEvent(metadata), SAVED, SAVED)
            .build();
    }

    private static MethodSpec.Builder signature(
        final MethodSpec.Builder method, final EntityMetadata metadata, final ClassName domain) {

        return method.addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(ParameterizedTypeName.get(ClassName.get(Flow.Publisher.class), domain))
            .addParameter(ParameterSpec.builder(metadata.boxedIdType(), ID, Modifier.FINAL).build())
            .addParameter(ParameterSpec.builder(SpringClassNames.PATCH, PATCH, Modifier.FINAL).build())
            .addParameter(ParameterSpec
                .builder(ParameterizedTypeName.get(SpringClassNames.PATCH_APPLIER, domain), APPLIER, Modifier.FINAL)
                .build())
            .addParameter(ParameterSpec
                .builder(ParameterizedTypeName.get(ClassName.get(Predicate.class), SpringClassNames.VERSION_SNAPSHOT),
                    PRECONDITION, Modifier.FINAL)
                .build());
    }

    private static ClassName updatedEvent(final EntityMetadata metadata) {

        return ClassName.get(metadata.packageName() + ".event", metadata.entitySimpleName() + "UpdatedEvent");
    }
}
