/*
 * Copyright (C) 2026 daymor.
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

package dev.daymor.ultimanexus.kmp.client.generated

import dev.daymor.ultimanexus.kmp.client.KmpClientRequest
import dev.daymor.ultimanexus.kmp.client.KmpClientTransport
import dev.daymor.ultimanexus.kmp.client.KmpHttpMethod
import dev.daymor.ultimanexus.kmp.client.encodedBody
import dev.daymor.ultimanexus.kmp.client.sendForObject

/**
 * Generated multiplatform client for `Company`.
 *
 * Do not edit; regenerated on every build.
 */
public class CompanyClient(private val transport: KmpClientTransport) {

    public suspend fun findById(id: kotlin.String): CompanyEntity? {
        val request =
            KmpClientRequest(
                method = KmpHttpMethod.GET,
                service = "companies",
                pathTemplate = "/companies/{id}",
                pathVariables = mapOf("id" to id),
            )
        return transport.sendForObject<CompanyEntity>(request)
    }

    public suspend fun existsById(id: kotlin.String): kotlin.Boolean? {
        val request =
            KmpClientRequest(
                method = KmpHttpMethod.HEAD,
                service = "companies",
                pathTemplate = "/companies/{id}",
                pathVariables = mapOf("id" to id),
            )
        return transport.sendForObject<kotlin.Boolean>(request)
    }

    public suspend fun save(body: CompanyEntity): CompanyEntity? {
        val request =
            KmpClientRequest(
                method = KmpHttpMethod.POST,
                service = "companies",
                pathTemplate = "/companies",
                body = encodedBody(body),
            )
        return transport.sendForObject<CompanyEntity>(request)
    }

    public suspend fun updateById(id: kotlin.String, body: CompanyEntity): CompanyEntity? {
        val request =
            KmpClientRequest(
                method = KmpHttpMethod.PUT,
                service = "companies",
                pathTemplate = "/companies/{id}",
                pathVariables = mapOf("id" to id),
                body = encodedBody(body),
            )
        return transport.sendForObject<CompanyEntity>(request)
    }

    public suspend fun patchById(id: kotlin.String, body: CompanyEntity): CompanyEntity? {
        val request =
            KmpClientRequest(
                method = KmpHttpMethod.PATCH,
                service = "companies",
                pathTemplate = "/companies/{id}",
                pathVariables = mapOf("id" to id),
                body = encodedBody(body),
            )
        return transport.sendForObject<CompanyEntity>(request)
    }

    public suspend fun deleteById(id: kotlin.String): kotlin.Unit {
        val request =
            KmpClientRequest(
                method = KmpHttpMethod.DELETE,
                service = "companies",
                pathTemplate = "/companies/{id}",
                pathVariables = mapOf("id" to id),
            )
        transport.send(request)
    }
}
