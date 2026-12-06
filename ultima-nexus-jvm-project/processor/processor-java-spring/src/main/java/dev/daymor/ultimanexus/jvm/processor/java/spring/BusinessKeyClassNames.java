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

import com.squareup.javapoet.ClassName;

/**
 * Constant pool of {@link ClassName} references for the business-key
 * (natural-id) lookup runtime types the CRUD generators emit.
 *
 * <p>
 * Centralised in its own helper rather than in {@code SpringClassNames}
 * so the (package, simple-name) pairs for the {@code FindByBusinessKey}
 * surface stay together and the main pool does not exceed its file-length
 * budget. Generators reference these constants instead of recomputing the
 * pair.
 * </p>
 *
 * {@snippet :
 * builder.addSuperinterface(
 *     ParameterizedTypeName.get(BusinessKeyClassNames.MVC_CONTROLLER_FIND_BY_BUSINESS_KEY, keyType, entityType));
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SuppressWarnings({
    "PMD.DataClass", "PMD.LongVariable"
})
public final class BusinessKeyClassNames {

    /** Spring Data natural-id repository package. */
    private static final String REPO_NATURAL_ID = "dev.daymor.ultimanexus.jvm.infrastructure.spring.data.naturalid";

    /** Output port readable package. */
    private static final String OP_RD = "dev.daymor.ultimanexus.jvm.application.port.output.readable";

    /** Input port readable package. */
    private static final String IP_RD = "dev.daymor.ultimanexus.jvm.application.port.input.readable";

    /** Service readable package. */
    private static final String SVC_RD = "dev.daymor.ultimanexus.jvm.infrastructure.spring.service.readable";

    /** Input adapter readable package. */
    private static final String IA_RD = "dev.daymor.ultimanexus.jvm.adapter.input.readable";

    /** MVC controller readable package. */
    private static final String MVC_RD = "dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.readable";

    /** {@code RepositoryFindByBusinessKey}. */
    public static final ClassName REPOSITORY_FIND_BY_BUSINESS_KEY
        = ClassName.get(REPO_NATURAL_ID, "RepositoryFindByBusinessKey");

    /** {@code RepositoryFindByBusinessKeys} (compound). */
    public static final ClassName REPOSITORY_FIND_BY_BUSINESS_KEYS
        = ClassName.get(REPO_NATURAL_ID, "RepositoryFindByBusinessKeys");

    /** {@code OutputPortFindByBusinessKey}. */
    public static final ClassName OUTPUT_PORT_FIND_BY_BUSINESS_KEY
        = ClassName.get(OP_RD, "OutputPortFindByBusinessKey");

    /** {@code InputPortFindByBusinessKey}. */
    public static final ClassName INPUT_PORT_FIND_BY_BUSINESS_KEY = ClassName.get(IP_RD, "InputPortFindByBusinessKey");

    /** {@code ServiceFindByBusinessKey}. */
    public static final ClassName SERVICE_FIND_BY_BUSINESS_KEY = ClassName.get(SVC_RD, "ServiceFindByBusinessKey");

    /** {@code InputAdapterFindByBusinessKey}. */
    public static final ClassName INPUT_ADAPTER_FIND_BY_BUSINESS_KEY
        = ClassName.get(IA_RD, "InputAdapterFindByBusinessKey");

    /** {@code MvcControllerFindByBusinessKey}. */
    public static final ClassName MVC_CONTROLLER_FIND_BY_BUSINESS_KEY
        = ClassName.get(MVC_RD, "MvcControllerFindByBusinessKey");

    private BusinessKeyClassNames() {

        // Not instantiable
    }
}
