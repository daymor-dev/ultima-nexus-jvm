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

package dev.daymor.ultimanexus.jvm.application.contract.privacy;

import java.util.Set;

/**
 * Decides who may export or erase a data subject's data.
 *
 * <p>
 * The generated privacy routes consult this before touching the port, so a data subject's routes are never open to
 * every signed-in caller. The framework's default admits the subject themself and any caller holding one of the
 * roles the subject entity names in {@code @PersonalData(accessRoles = ...)}, and refuses everyone else; an
 * application with a different rule (a delegated guardian, a support desk scoped to one tenant) declares its own bean
 * of this type and the default backs off.
 * </p>
 *
 * {@snippet :
 *
 * @Bean
 * SubjectAccessPolicy guardianPolicy(Guardians guardians) {
 *
 *     return (subject, roles) -> guardians.mayActFor(subject) ? SubjectAccess.ALLOWED : SubjectAccess.FORBIDDEN;
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    SubjectAccess
 * @since  0.9.0
 */
@FunctionalInterface
public interface SubjectAccessPolicy {

    /**
     * Decides whether the current caller may act on the subject.
     *
     * @param  subject     the data subject the request names.
     * @param  accessRoles the roles the subject entity admits besides the subject themself — empty when it names none.
     * @return             the decision; never {@code null}.
     */
    SubjectAccess decide(SubjectRef subject, Set<String> accessRoles);
}
