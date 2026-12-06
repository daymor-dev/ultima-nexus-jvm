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

package dev.daymor.ultimanexus.kmp.client

import dev.daymor.ultimanexus.kmp.client.generated.CompanyClient
import dev.daymor.ultimanexus.kmp.client.generated.CompanyEntity
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.test.runTest

/**
 * Proves that the source [dev.daymor.ultimanexus.jvm.processor.java.spring.stack.KmpClientGenerator] emits both
 * compiles against this runtime and actually sends what it claims.
 *
 * The client under test is a checked-in copy of real generator output, so a change that makes the generator emit source
 * this runtime cannot compile fails here rather than in a consumer's build. A unit test asserting the generated *text*
 * cannot catch that — only compiling it can.
 */
class GeneratedClientCompilesAndSendsTest {

    private companion object {

        /** The logical service the generated client targets. */
        private const val SERVICE = "companies"

        /** The base URL the transport resolves that service to. */
        private const val BASE_URL = "https://api.example.test"

        /** The identifier used across the request assertions. */
        private const val ID = "11111111-2222-3333-4444-555555555555"
    }

    private fun transport(
        status: HttpStatusCode = HttpStatusCode.OK,
        body: String = "",
        record: MutableList<String> = mutableListOf(),
    ): KmpClientTransport {
        val engine = MockEngine { request ->
            record.add("${request.method.value} ${request.url.encodedPath}")
            respond(body, status, headersOf(HttpHeaders.ContentType, "application/json"))
        }

        return KtorClientTransport(HttpClient(engine), mapOf(SERVICE to BASE_URL))
    }

    @Test
    fun shouldExpandThePathTemplateWhenSendingAReadById() = runTest {
        val calls = mutableListOf<String>()
        val client = CompanyClient(transport(body = """{"id":"$ID","name":"Acme"}""", record = calls))

        client.findById(ID)

        assertEquals(listOf("GET /companies/$ID"), calls)
    }

    @Test
    fun shouldDecodeTheResponseBodyIntoTheGeneratedType() = runTest {
        val client = CompanyClient(transport(body = """{"id":"$ID","name":"Acme"}"""))

        val company = client.findById(ID)

        assertEquals(CompanyEntity(ID, "Acme"), company)
    }

    @Test
    fun shouldReturnNullWhenTheServerAnswersWithNoBody() = runTest {
        val client = CompanyClient(transport(status = HttpStatusCode.NoContent))

        assertNull(client.findById(ID))
    }

    @Test
    fun shouldPostTheBodyWhenSaving() = runTest {
        val calls = mutableListOf<String>()
        val client = CompanyClient(transport(body = """{"id":"$ID","name":"Acme"}""", record = calls))

        client.save(CompanyEntity(null, "Acme"))

        assertEquals(listOf("POST /companies"), calls)
    }

    @Test
    fun shouldReplaceTheAddressedRowWhenTheBodyOmitsItsId() = runTest {
        val calls = mutableListOf<String>()
        val client = CompanyClient(transport(body = """{"id":"$ID","name":"Renamed"}""", record = calls))

        val replaced = client.updateById(ID, CompanyEntity(null, "Renamed"))

        assertEquals(listOf("PUT /companies/$ID"), calls)
        assertEquals(CompanyEntity(ID, "Renamed"), replaced)
    }

    @Test
    fun shouldRaiseTheServersRefusalWhenTheBodyNamesAnotherId() = runTest {
        val detail = """{"detail":"Can't update when different ID are provided : Company"}"""
        val client = CompanyClient(transport(status = HttpStatusCode.BadRequest, body = detail))

        val failure =
            assertFailsWith<KmpClientException> { client.updateById(ID, CompanyEntity("other-id", "Renamed")) }

        assertTrue(failure.message!!.contains("different ID"), "the refusal names the cause; was '${failure.message}'")
    }

    @Test
    fun shouldSendDeleteWithoutExpectingABody() = runTest {
        val calls = mutableListOf<String>()
        val client = CompanyClient(transport(status = HttpStatusCode.NoContent, record = calls))

        client.deleteById(ID)

        assertEquals(listOf("DELETE /companies/$ID"), calls)
    }

    @Test
    fun shouldRaiseWhenTheServerRejectsTheRequest() = runTest {
        val client = CompanyClient(transport(status = HttpStatusCode.NotFound))

        val failure = assertFailsWith<KmpClientException> { client.findById(ID) }

        assertTrue(failure.message!!.contains("404"))
    }

    @Test
    fun shouldCarryTheServersOwnExplanationWhenItRejectsTheRequest() = runTest {
        val detail = """{"detail":"name must not be blank"}"""
        val client = CompanyClient(transport(status = HttpStatusCode.BadRequest, body = detail))

        val failure = assertFailsWith<KmpClientException> { client.findById(ID) }

        assertTrue(
            failure.message!!.contains("name must not be blank"),
            "the response body is where the server names the field at fault; was '${failure.message}'",
        )
    }

    @Test
    fun shouldRaiseWhenTheServiceHasNoConfiguredBaseUrl() = runTest {
        val transport = KtorClientTransport(HttpClient(MockEngine { respond("", HttpStatusCode.OK) }), emptyMap())

        val failure = assertFailsWith<KmpClientException> { CompanyClient(transport).findById(ID) }

        assertTrue(failure.message!!.contains(SERVICE))
    }
}
