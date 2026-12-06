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

import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.TypeName;

/**
 * Code-generation helper that emits the domain-invariant guard
 * wrapping the {@code Domain ↔ DTO} mapper invocation inside a
 * generated {@code {Entity}InputAdapter}.
 *
 * <p>
 * In SINGLE / SPLIT modes the input adapter's
 * {@code saveInputAdapters()} and {@code updateByIdInputAdapters()}
 * pipelines call the MapStruct mapper's {@code toDomain(dto)}
 * method to fold the wire-side request into the application-layer
 * domain type. When the domain type's canonical constructor (or any
 * domain-side validator the mapper transitively invokes) throws
 * {@link IllegalArgumentException} to refuse an illegal domain
 * state, that exception would otherwise bubble out as Spring's
 * default HTTP 500.
 * </p>
 *
 * <p>
 * This helper emits a {@code try / catch (IllegalArgumentException
 * ex) { throw new DomainInvariantException(ex.getMessage(), ex); }}
 * around the mapper call, so the framework's adapter-layer
 * {@code dev.daymor.ultimanexus.jvm.adapter.input.web.exception.WebAdapterException}
 * routes the failure to HTTP 422 Unprocessable Entity with an
 * RFC 9457 ProblemDetail body. NONE-mode (SAME topology) adapters
 * never invoke a mapper — the domain type IS the wire type — so
 * this helper is not used for them; their invariants surface at
 * Jackson deserialisation time and are mapped separately.
 * </p>
 *
 * {@snippet :
 * // Generated SAVE pipeline:
 * return Adaptable.from(dto -> {
 *
 *     try {
 *
 *         return dtoMapper.toDomain(dto);
 *     } catch (final IllegalArgumentException ex) {
 *
 *         throw new DomainInvariantException(ex.getMessage(), ex);
 *     }
 * });
 * }
 *
 * @author Malcolm Rozé
 * @see    "dev.daymor.ultimanexus.jvm.application.exception.DomainInvariantException"
 * @since  0.9.0
 */
public final class DomainInvariantInputAdapterSupport {

    /** Indented body returned from {@link #guardLambda(String)}. */
    private static final String LAMBDA_OPEN = "dto -> {\n";

    /** Opener for the generated {@code try} block. */
    private static final String TRY_OPEN = "try {\n";

    /** Generated body of the {@code try} block (parameterised by the mapper field). */
    private static final String RETURN_TO_DOMAIN = "return $N.toDomain(dto)";

    /** Generated {@code catch} opener with the formal type parameter slot. */
    private static final String CATCH_OPEN = "} catch (final $T ex) {\n";

    /** Generated rethrow inside the {@code catch} block (parameterised by the exception type). */
    private static final String THROW_DOMAIN_INVARIANT = "throw new $T(ex.getMessage(), ex)";

    /** Local-form assignment template: {@code final $T $N;}. */
    private static final String LOCAL_DECLARATION = "final $T $N";

    /** Local-form initialisation template: {@code $N = $N.toDomain($N);}. */
    private static final String LOCAL_ASSIGN_TO_DOMAIN = "$N = $N.toDomain($N)";

    /** Not instantiable. */
    private DomainInvariantInputAdapterSupport() {

        // Not instantiable.
    }

    /**
     * Returns the lambda body
     * {@code dto -> { try { return mapper.toDomain(dto); } catch
     * (IllegalArgumentException ex) { throw new
     * DomainInvariantException(ex.getMessage(), ex); } }} ready to
     * be passed as the argument of {@code Adaptable.from(...)} or
     * {@code BiAdaptable.from(Function.identity(), ...)}.
     *
     * @param  mapperField name of the MapStruct mapper field on
     *                     the enclosing {@code *InputAdapter}
     *                     class (typically {@code dtoMapper}).
     * @return             the lambda body as a {@link CodeBlock}.
     */
    public static CodeBlock guardLambda(final String mapperField) {

        return CodeBlock.builder()
            .add(LAMBDA_OPEN)
            .indent()
            .add(TRY_OPEN)
            .indent()
            .addStatement(RETURN_TO_DOMAIN, mapperField)
            .unindent()
            .add(CATCH_OPEN, IllegalArgumentException.class)
            .indent()
            .addStatement(THROW_DOMAIN_INVARIANT, SpringClassNames.DOMAIN_INVARIANT_EXCEPTION)
            .unindent()
            .add("}\n")
            .unindent()
            .add("}")
            .build();
    }

    /**
     * Returns the SAVE-side full statement
     * {@code return Adaptable.from(<guardLambda>)} suitable for
     * {@code MethodSpec.Builder.addCode(...)}.
     *
     * @param  mapperField name of the MapStruct mapper field on
     *                     the enclosing class.
     * @return             the full {@code return} statement.
     */
    public static CodeBlock guardedSaveReturn(final String mapperField) {

        return CodeBlock.builder()
            .add("return $T.from(", SpringClassNames.ADAPTABLE)
            .add(guardLambda(mapperField))
            .addStatement(")")
            .build();
    }

    /**
     * Returns the UPDATE-side full statement
     * {@code return BiAdaptable.from(Function.identity(),
     * <guardLambda>)} suitable for
     * {@code MethodSpec.Builder.addCode(...)}. The first
     * {@code Function.identity()} threads the request ID through
     * unchanged.
     *
     * @param  mapperField name of the MapStruct mapper field on
     *                     the enclosing class.
     * @return             the full {@code return} statement.
     */
    public static CodeBlock guardedUpdateReturn(final String mapperField) {

        return CodeBlock.builder()
            .add("return $T.from($T.identity(), ", SpringClassNames.BI_ADAPTABLE, JdkClassNames.FUNCTION)
            .add(guardLambda(mapperField))
            .addStatement(")")
            .build();
    }

    /**
     * Returns the UPDATE-side full statement that — in addition to
     * the standard domain-invariant guard — injects the URL path id
     * onto the mapped domain by calling
     * {@code mapper.toDomain(dto).toBuilder().id(id).build()}.
     *
     * <p>
     * Used when the request DTO omits the {@code id} field (the
     * default for SINGLE / SPLIT topologies, where the id is
     * server-allocated and only appears on the response shape) so
     * that {@code InputPortUpdateById.validateForUpdate} sees a
     * non-null id matching the path. Requires the domain type to
     * expose {@code toBuilder().id(...).build()} — either via Lombok
     * {@code @Builder(toBuilder = true)} or a hand-written builder
     * with the same shape. The framework-generated {@code *Model}
     * for plain-record sources always satisfies this.
     * </p>
     *
     * @param  mapperField name of the MapStruct mapper field on
     *                     the enclosing class.
     * @return             the full {@code return} statement.
     */
    public static CodeBlock guardedUpdateReturnWithIdInjection(final String mapperField) {

        return CodeBlock.builder()
            .add("return (id, dto) -> {\n")
            .indent()
            .add(TRY_OPEN)
            .indent()
            .addStatement("return $T.continueWith(id, $N.toDomain(dto).toBuilder().id(id).build())",
                SpringClassNames.BI_ADAPTABLE_RESULT, mapperField)
            .unindent()
            .add(CATCH_OPEN, IllegalArgumentException.class)
            .indent()
            .addStatement(THROW_DOMAIN_INVARIANT, SpringClassNames.DOMAIN_INVARIANT_EXCEPTION)
            .unindent()
            .add("}\n")
            .unindent()
            .addStatement("}")
            .build();
    }

    /**
     * Returns a sequence of statements declaring a {@code final} local
     * holding the guarded {@code mapper.toDomain(requestParam)}
     * result, suitable for use in a generated method body that needs
     * to read the domain instance as an expression in subsequent
     * statements (for example a versioned-write override).
     *
     * @param  domainType   the domain type bound to the local
     *                      variable.
     * @param  localName    the local variable name to declare.
     * @param  mapperField  name of the MapStruct mapper field on the
     *                      enclosing class.
     * @param  requestParam name of the inbound DTO parameter.
     * @return              the multi-statement block.
     */
    public static CodeBlock guardedLocal(
        final TypeName domainType, final String localName, final String mapperField, final String requestParam) {

        return CodeBlock.builder()
            .addStatement(LOCAL_DECLARATION, domainType, localName)
            .add(TRY_OPEN)
            .indent()
            .addStatement(LOCAL_ASSIGN_TO_DOMAIN, localName, mapperField, requestParam)
            .unindent()
            .add(CATCH_OPEN, IllegalArgumentException.class)
            .indent()
            .addStatement(THROW_DOMAIN_INVARIANT, SpringClassNames.DOMAIN_INVARIANT_EXCEPTION)
            .unindent()
            .add("}\n")
            .build();
    }
}
