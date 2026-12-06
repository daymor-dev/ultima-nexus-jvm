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

package dev.daymor.ultimanexus.jvm.processor.java.jpa;

import dev.daymor.ultimanexus.jvm.processor.common.identity.AbstractIdentityMethodBuilder;

/**
 * Configuration record for
 * {@link JoinEntityClassGenerator}.
 *
 * <p>
 * The {@code identityMethodBuilder} drives the generated join
 * entity's {@code equals} / {@code hashCode} / {@code compareTo}
 * methods so that proxy-aware identity (Hibernate's
 * {@code HibernateProxy} unwrapping) is applied consistently with
 * the rest of the framework's generated entities.
 * </p>
 *
 * {@snippet :
 *
 * JoinEntityGeneratorConfig config = new JoinEntityGeneratorConfig("com.example",
 *     new JoinSide("Student", studentEntity, TypeName.get(UUID.class), false),
 *     new JoinSide("Course", courseEntity, TypeName.get(UUID.class), false), "com.example.Processor",
 *     identityMethodBuilder);
 * }
 *
 * @param  packageName           the package for generated classes
 * @param  left                  the left side of the join
 * @param  right                 the right side of the join
 * @param  processorName         the processor name for
 *                               {@code @Generated}
 * @param  identityMethodBuilder the identity-method builder used
 *                               for the generated join entity's
 *                               {@code equals} / {@code hashCode} /
 *                               {@code compareTo} methods
 * @param  jpaMapped             whether the join entity is mapped by JPA. A
 *                               store that writes the join table itself needs
 *                               the entity only as a key carrier, and mapping
 *                               it would make the persistence provider demand
 *                               that both sides be entities too
 * @author                       Malcolm Rozé
 * @since                        0.9.0
 */
public record JoinEntityGeneratorConfig(
    String packageName, JoinSide left, JoinSide right, String processorName,
    AbstractIdentityMethodBuilder identityMethodBuilder, boolean jpaMapped) {

    /**
     * Creates a configuration for a JPA-mapped join entity.
     *
     * @param  packageName           the package the files are emitted into.
     * @param  left                  the owning side.
     * @param  right                 the related side.
     * @param  processorName         the processor name.
     * @param  identityMethodBuilder the identity-method builder.
     * @return                       the configuration.
     */
    public static JoinEntityGeneratorConfig jpa(
        final String packageName, final JoinSide left, final JoinSide right, final String processorName,
        final AbstractIdentityMethodBuilder identityMethodBuilder) {

        return new JoinEntityGeneratorConfig(packageName, left, right, processorName, identityMethodBuilder, true);
    }
}
