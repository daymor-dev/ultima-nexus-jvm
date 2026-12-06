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

package dev.daymor.ultimanexus.jvm.processor.java.spring.action;

import java.util.List;

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.TypeSpec;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.action.ActionDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.action.ActionEndpoint;
import dev.daymor.ultimanexus.jvm.processor.common.action.ActionShape;
import dev.daymor.ultimanexus.jvm.processor.java.spring.statemachine.StateMachineActionFixtures;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for the HTTP verb {@link ActionControllerWeave} serves an action with.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ActionControllerWeaveVerbTest {

    /** The probe action's method. */
    private static final String RETITLE = "retitle";

    @Test
    void shouldServeEachDeclaredVerbWithItsOwnMapping() {

        assertThat(withVerb("GET")).contains("GetMapping(\"/{id}/retitle\")");
        assertThat(withVerb("PUT")).contains("PutMapping(\"/{id}/retitle\")");
        assertThat(withVerb("PATCH")).contains("PatchMapping(\"/{id}/retitle\")").doesNotContain("PostMapping");
        assertThat(withVerb("DELETE")).contains("DeleteMapping(\"/{id}/retitle\")");
        assertThat(withVerb("POST")).contains("PostMapping(\"/{id}/retitle\")");
    }

    private static String withVerb(final String verb) {

        final ActionDescriptor action = ActionDescriptor.of(RETITLE, ActionShape.SELF_MUTATION, List.of(),
            ClassName.get("com.example", "Order"), new ActionEndpoint(RETITLE, verb, "", List.of(), false, "", "AUTO"));
        final EntityMetadata metadata = StateMachineActionFixtures.plainOrderWith(List.of(action));
        final TypeSpec.Builder type = TypeSpec.classBuilder("Probe").addModifiers(Modifier.PUBLIC);
        new ActionControllerWeave(metadata, new ActionNaming(metadata)).addEndpoints(type);
        return type.build().toString().replaceAll("\\s+", " ");
    }
}
