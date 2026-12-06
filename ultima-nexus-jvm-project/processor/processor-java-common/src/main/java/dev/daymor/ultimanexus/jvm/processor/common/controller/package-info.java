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

/**
 * The vendor-neutral single source of truth for a generated
 * {@code {Entity}Controller}'s collaborator set.
 *
 * <p>
 * {@link dev.daymor.ultimanexus.jvm.processor.common.controller.ControllerCollaboratorResolver}
 * resolves the ordered collaborators an entity's controller injects from
 * the {@link dev.daymor.ultimanexus.jvm.processor.common.controller.ControllerShapeInputs}
 * both the controller generator and the {@code @WebMvcTest} slice-test
 * emitter supply. The framework (Spring) types enter through the
 * {@link dev.daymor.ultimanexus.jvm.processor.common.controller.ControllerCollaboratorTypes}
 * carrier so this package stays free of any {@code org.springframework.*}
 * reference, satisfying the module's vendor-neutral layering contract.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.processor.common.controller;

import org.jspecify.annotations.NullMarked;
