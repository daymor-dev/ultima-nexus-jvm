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

import com.squareup.javapoet.ClassName;

/**
 * Constant pool of {@link ClassName} references for the business-action
 * runtime types the action generators emit.
 *
 * <p>
 * Centralised in its own helper rather than in {@code SpringClassNames}
 * so the (package, simple-name) pairs for the transport-neutral action
 * use-case base, the action input adapter, and the REST controller seam
 * stay together and the main pool does not exceed its file-length budget.
 * Generators reference these constants instead of recomputing the pair.
 * </p>
 *
 * {@snippet :
 * builder.addSuperinterface(
 *     ParameterizedTypeName.get(ActionClassNames.INPUT_PORT_ACTION, idType, domainType, commandType, resultType));
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SuppressWarnings("PMD.DataClass")
public final class ActionClassNames {

    /** Business-action contract package — home of {@code Invocable}. */
    private static final String CONTRACT_ACTION = "dev.daymor.ultimanexus.jvm.application.contract.action";

    /** Business-action input-port package. */
    private static final String IP_ACTION = "dev.daymor.ultimanexus.jvm.application.port.input.action";

    /** Business-action input-adapter package. */
    private static final String IA_ACTION = "dev.daymor.ultimanexus.jvm.adapter.input.action";

    /** Business-action Spring MVC controller package. */
    private static final String MVC_ACTION = "dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.action";

    /** Asynchronous operation runtime package. */
    private static final String MVC_ASYNC = "dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.async";

    /** Vendor-neutral filter-contract package — home of {@code FilterRequest}. */
    private static final String CONTRACT_FILTER = "dev.daymor.ultimanexus.jvm.application.contract.filter";

    /** Vendor-neutral bulk-contract package — home of the bulk result and response types. */
    private static final String CONTRACT_BULK = "dev.daymor.ultimanexus.jvm.application.contract.bulk";

    /** Spring web bind-annotation package. */
    private static final String SPRING_WEB_BIND = "org.springframework.web.bind.annotation";

    /** Spring transaction-annotation package. */
    private static final String SPRING_TX_ANNOTATION = "org.springframework.transaction.annotation";

    /** {@code @Transactional} — wraps a persisting action's use-case in a transaction. */
    public static final ClassName TRANSACTIONAL = ClassName.get(SPRING_TX_ANNOTATION, "Transactional");

    /** {@code @GetMapping} — used by query-shaped action endpoints. */
    public static final ClassName GET_MAPPING = ClassName.get(SPRING_WEB_BIND, "GetMapping");

    /** {@code @PathVariable} — binds the action target id from the URL. */
    public static final ClassName PATH_VARIABLE = ClassName.get(SPRING_WEB_BIND, "PathVariable");

    /** {@code @RequestBody} — binds the action command from the request body. */
    public static final ClassName REQUEST_BODY = ClassName.get(SPRING_WEB_BIND, "RequestBody");

    /** {@code @ModelAttribute} — binds a bulk action's typed filter from the query string. */
    public static final ClassName MODEL_ATTRIBUTE = ClassName.get(SPRING_WEB_BIND, "ModelAttribute");

    /** {@code Invocable} — the transport-neutral business-action use-case contract. */
    public static final ClassName INVOCABLE = ClassName.get(CONTRACT_ACTION, "Invocable");

    /** {@code InputPortAction} — the instance business-action use-case base. */
    public static final ClassName INPUT_PORT_ACTION = ClassName.get(IP_ACTION, "InputPortAction");

    /** {@code InputPortFactoryAction} — the static-factory business-action use-case base. */
    public static final ClassName INPUT_PORT_FACTORY_ACTION = ClassName.get(IP_ACTION, "InputPortFactoryAction");

    /** {@code InputPortStaticQueryAction} — the static-query (pure computation) use-case base. */
    public static final ClassName INPUT_PORT_STATIC_QUERY_ACTION
        = ClassName.get(IP_ACTION, "InputPortStaticQueryAction");

    /** {@code InputPortBulkAction} — the bulk-mutation (filtered-set) use-case base. */
    public static final ClassName INPUT_PORT_BULK_ACTION = ClassName.get(IP_ACTION, "InputPortBulkAction");

    /** {@code FilterRequest} — the vendor-neutral filter the bulk-action command carries. */
    public static final ClassName FILTER_REQUEST = ClassName.get(CONTRACT_FILTER, "FilterRequest");

    /** {@code BulkResult} — the aggregate result of a bulk-mutation action. */
    public static final ClassName BULK_RESULT = ClassName.get(CONTRACT_BULK, "BulkResult");

    /** {@code BulkResponseShaper} — folds a {@code BulkResult} into the wire response body. */
    public static final ClassName BULK_RESPONSE_SHAPER = ClassName.get(CONTRACT_BULK, "BulkResponseShaper");

    /** {@code BulkReturnRepresentation} — selects the bulk response detail level. */
    public static final ClassName BULK_RETURN_REPRESENTATION = ClassName.get(CONTRACT_BULK, "BulkReturnRepresentation");

    /** {@code InputAdapterAction} — the transport-generic business-action input adapter. */
    public static final ClassName INPUT_ADAPTER_ACTION = ClassName.get(IA_ACTION, "InputAdapterAction");

    /** {@code MvcControllerAction} — the REST-bound business-action controller seam. */
    public static final ClassName MVC_CONTROLLER_ACTION = ClassName.get(MVC_ACTION, "MvcControllerAction");

    /** {@code AsyncOperationResponder} — builds the 202 response a generated async operation returns. */
    public static final ClassName ASYNC_OPERATION_RESPONDER = ClassName.get(MVC_ASYNC, "AsyncOperationResponder");

    private ActionClassNames() {

        // Not instantiable
    }
}
