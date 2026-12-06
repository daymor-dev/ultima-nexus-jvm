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

import java.util.List;

import com.squareup.javapoet.ClassName;

import dev.daymor.ultimanexus.jvm.processor.common.client.ClientOperationDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.client.ClientOperationKind;
import dev.daymor.ultimanexus.jvm.processor.common.client.ClientParameter;
import dev.daymor.ultimanexus.jvm.processor.common.client.ClientPathBase;
import dev.daymor.ultimanexus.jvm.processor.common.privacy.PersonalDataConfig;

/**
 * Plans the typed client's data-privacy methods for the entity that is the
 * data subject.
 *
 * <p>
 * Appends the two methods a client calls against the generated privacy
 * endpoints — {@code exportSubject(id)} returning everything held about the
 * person, and {@code eraseSubject(id, request)} returning the record of what
 * was removed. Only the subject entity gets them, because that is the only
 * entity the endpoints are mounted on.
 * </p>
 *
 * {@snippet :
 *
 * ClientPrivacyPlanner.plan(operations, personalDataConfig);
 * }
 *
 * @author Malcolm Rozé
 * @see    ClientHistoryPlanner
 * @since  0.9.0
 */
final class ClientPrivacyPlanner {

    /** The HTTP method a read uses. */
    private static final String GET = "GET";

    /** The HTTP method an erasure uses. */
    private static final String POST = "POST";

    /** The path parameter naming the data subject. */
    private static final String SUBJECT_ID = "subjectId";

    /** The path the subject's data is exported from. */
    private static final String EXPORT_PATH = "/privacy/subjects/{subjectId}/export";

    /** The path an erasure is requested at. */
    private static final String ERASE_PATH = "/privacy/subjects/{subjectId}/erase";

    private ClientPrivacyPlanner() {

        // Not instantiable
    }

    /**
     * Appends the privacy methods when the entity is the data subject.
     *
     * @param operations the accumulating operation list.
     * @param config     the entity's resolved personal-data configuration.
     */
    static void plan(final List<ClientOperationDescriptor> operations, final PersonalDataConfig config) {

        if (!config.subject()) {

            return;
        }
        final ClientParameter subjectId = new ClientParameter(SUBJECT_ID, ClassName.get(String.class), SUBJECT_ID);
        operations.add(new ClientOperationDescriptor("exportSubject", GET, EXPORT_PATH, List.of(subjectId), List.of(),
            null, ClientClassNames.SUBJECT_EXPORT, null, ClientOperationKind.EXCHANGE, ClientPathBase.ENTITY));
        operations.add(new ClientOperationDescriptor("eraseSubject", POST, ERASE_PATH, List.of(subjectId), List.of(),
            ClientClassNames.ERASURE_REQUEST, ClientClassNames.ERASURE_REPORT, null, ClientOperationKind.EXCHANGE,
            ClientPathBase.ENTITY));
    }
}
