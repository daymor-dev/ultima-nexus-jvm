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

package dev.daymor.ultimanexus.jvm.processor.common.controller;

import com.squareup.javapoet.TypeName;
import org.jspecify.annotations.Nullable;

/**
 * One constructor-injected collaborator of a generated
 * {@code {Entity}Controller}, fully describing the field and constructor
 * parameter the controller generator emits and the test slice mocks.
 *
 * <p>
 * The {@link ControllerCollaboratorResolver} produces the ordered list of
 * collaborators an entity's controller injects. Both the controller
 * generator (the producer — it adds each as a {@code private final} field
 * plus a constructor parameter) and the {@code @WebMvcTest} slice-test
 * emitter (the consumer — it declares each as a {@code @MockitoBean})
 * read the same list, so the two can never drift: the slice mocks exactly
 * what the controller requires.
 * </p>
 *
 * {@snippet :
 *
 * ControllerCollaborator patchParser
 *     = new ControllerCollaborator("mergeDtoPatchParser", parserType, "widgetMergeDtoPatchParser");
 * }
 *
 * @param  fieldName     the field / constructor-parameter name.
 * @param  type          the collaborator's JavaPoet type (already
 *                       parameterised — for example
 *                       {@code OnTheFlyFilterSpecBuilder<WidgetEntity>}).
 * @param  qualifierBean the Spring {@code @Qualifier} bean name the
 *                       constructor parameter carries, or {@code null}
 *                       when the collaborator is injected by type alone.
 * @author               Malcolm Rozé
 * @since                0.9.0
 */
public record ControllerCollaborator(String fieldName, TypeName type, @Nullable String qualifierBean) {

    /**
     * Creates a collaborator injected by type with no
     * {@code @Qualifier}.
     *
     * @param  fieldName the field / parameter name.
     * @param  type      the collaborator type.
     * @return           the collaborator.
     */
    public static ControllerCollaborator of(final String fieldName, final TypeName type) {

        return new ControllerCollaborator(fieldName, type, null);
    }

    /**
     * Creates a collaborator injected by a {@code @Qualifier} bean name.
     *
     * @param  fieldName     the field / parameter name.
     * @param  type          the collaborator type.
     * @param  qualifierBean the {@code @Qualifier} bean name.
     * @return               the collaborator.
     */
    public static
        ControllerCollaborator qualified(final String fieldName, final TypeName type, final String qualifierBean) {

        return new ControllerCollaborator(fieldName, type, qualifierBean);
    }
}
