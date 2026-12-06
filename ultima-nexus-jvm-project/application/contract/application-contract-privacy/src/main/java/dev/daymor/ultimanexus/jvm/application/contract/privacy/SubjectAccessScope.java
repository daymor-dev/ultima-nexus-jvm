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
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * What a data-subject entity admits besides the subject themself, and the type name it answers to.
 *
 * <p>
 * The generated privacy controllers implement this, which is how the access check at the subject-data port learns the
 * roles each subject entity declared without a second registry: whoever calls the port, from a controller, a
 * frontend page, a resolver or a job, is judged against the same roles the controller for that entity names.
 * </p>
 *
 * {@snippet :
 *
 * final Set<String> roles = SubjectAccessScope.rolesFor(scopes, "Customer"); // the union of what Customer admits
 * }
 *
 * @author Malcolm Rozé
 * @see    SubjectAccessPolicy
 * @since  0.9.0
 */
public interface SubjectAccessScope {

    /**
     * Returns the simple name of the entity representing the data subject.
     *
     * @return the subject entity's simple name.
     */
    String getSubjectType();

    /**
     * Returns the roles admitted besides the subject themself.
     *
     * @return the role names, empty to admit only the subject.
     */
    default Set<String> getAccessRoles() {

        return Set.of();
    }

    /**
     * Returns the roles every scope of the type admits, together.
     *
     * @param  scopes      the scopes the application declares.
     * @param  subjectType the subject entity's simple name.
     * @return             the admitted roles; empty when no scope names the type, which admits only the subject.
     */
    static Set<String> rolesFor(final Stream<? extends SubjectAccessScope> scopes, final String subjectType) {

        return scopes.filter(scope -> subjectType.equals(scope.getSubjectType()))
            .flatMap(scope -> scope.getAccessRoles().stream())
            .collect(Collectors.toUnmodifiableSet());
    }
}
