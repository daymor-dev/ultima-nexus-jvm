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

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.TypeName;
import com.squareup.javapoet.TypeSpec;

/**
 * Emits the generated-service override for entities whose identifier is
 * supplied by the caller on create (composite and natural keys).
 *
 * <p>
 * The default {@code InputPortSave.saveVersioned} rejects a model that
 * already carries an id, on the assumption the id is generated
 * server-side. A composite key is business data carried in the create
 * request body, so that check is wrong for it: the generated service
 * overrides {@code storeAssignsId()} to lift it, and every create path —
 * the plain save, the versioned save a conditional request uses — keeps
 * running the framework's write guards and server-managed values.
 * </p>
 *
 * {@snippet :
 * UserSuppliedIdServiceSupport.addStoreAssignsIdOverride(serviceBuilder);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class UserSuppliedIdServiceSupport {

    private UserSuppliedIdServiceSupport() {

        // Not instantiable
    }

    /**
     * Adds a {@code storeAssignsId()} override returning {@code false}, so a
     * create carrying the caller's identifier is accepted.
     *
     * @param builder The service type builder.
     */
    public static void addStoreAssignsIdOverride(final TypeSpec.Builder builder) {

        builder.addMethod(MethodSpec.methodBuilder("storeAssignsId")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(TypeName.BOOLEAN)
            .addStatement("return false")
            .build());
    }
}
