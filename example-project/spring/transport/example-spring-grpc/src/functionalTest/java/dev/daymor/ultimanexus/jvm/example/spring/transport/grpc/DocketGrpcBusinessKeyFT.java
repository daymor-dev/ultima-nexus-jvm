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

package dev.daymor.ultimanexus.jvm.example.spring.transport.grpc;

import java.util.List;
import java.util.UUID;

import io.grpc.Status;
import io.grpc.StatusRuntimeException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.grpc.test.autoconfigure.AutoConfigureTestGrpcTransport;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.grpc.client.GrpcChannelFactory;
import org.springframework.grpc.client.interceptor.security.BearerTokenAuthenticationInterceptor;
import org.springframework.test.context.ActiveProfiles;

import dev.daymor.ultimanexus.jvm.example.spring.transport.grpc.grpc.CreateDocketRequest;
import dev.daymor.ultimanexus.jvm.example.spring.transport.grpc.grpc.Docket;
import dev.daymor.ultimanexus.jvm.example.spring.transport.grpc.grpc.DocketServiceGrpc;
import dev.daymor.ultimanexus.jvm.example.spring.transport.grpc.grpc.GetDocketByBusinessKeyRequest;
import dev.daymor.ultimanexus.jvm.test.functional.spring.PostgresContainerTestConfig;
import dev.daymor.ultimanexus.jvm.test.functional.spring.security.JwtTestFactory;
import dev.daymor.ultimanexus.jvm.test.functional.spring.security.SecuredFtTestConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * End-to-end functional test of the lookup by business key over gRPC, on an owned entity served through a DTO.
 *
 * <p>
 * Two callers hold the same role and differ only in subject, the one arrangement that separates an enforced owner from
 * a role check. Every case puts the owner's call and the other subject's call into one outcome list, because a refusal
 * alone also passes when nobody can reach anything.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SpringBootTest
@AutoConfigureTestGrpcTransport
@Import({
    PostgresContainerTestConfig.class, SecuredFtTestConfig.class
})
@ActiveProfiles("test")
class DocketGrpcBusinessKeyFT {

    /** The in-process channel the test transport serves. */
    private static final String CHANNEL = "inProcess";

    /** The role both callers hold, so only ownership can separate them. */
    private static final String USER = "USER";

    /** The first caller's subject. */
    private static final String ALICE = "docket-alice";

    /** The second caller's subject. */
    private static final String BOB = "docket-bob";

    /** The text every docket is filed with. */
    private static final String TEXT = "Customs papers";

    /** The channel factory the client starter provides. */
    @Autowired
    private GrpcChannelFactory channels;

    /** Mints a bearer token for any subject and roles. */
    @Autowired
    private JwtTestFactory tokens;

    @Test
    void shouldAnswerTheDocketToItsReferenceWhenTheCallerOwnsIt() {

        final String reference = reference();
        final String id = file(caller(ALICE), reference);

        final Docket found = caller(ALICE).getDocketByBusinessKey(lookup(reference)).getEntity();

        assertThat(found.getId()).isEqualTo(id);
        assertThat(found.getReference()).isEqualTo(reference);
        assertThat(found.getText()).isEqualTo(TEXT);
    }

    @Test
    void shouldAnswerNotFoundToAnotherSubjectExactlyAsToAnAbsentReference() {

        final String reference = reference();
        file(caller(BOB), reference);

        // The owner's own call in the same list proves the refusal is the scope, not an unreachable surface.
        assertThat(List.of(code(BOB, reference), code(ALICE, reference), code(ALICE, reference())))
            .containsExactly(Status.Code.OK, Status.Code.NOT_FOUND, Status.Code.NOT_FOUND);
    }

    @Test
    void shouldAnswerInvalidArgumentWhenTheReferenceIsUnset() {

        assertThat(code(ALICE, "")).isEqualTo(Status.Code.INVALID_ARGUMENT);
    }

    private Status.Code code(final String subject, final String reference) {

        try {

            caller(subject).getDocketByBusinessKey(lookup(reference));
            return Status.Code.OK;
        } catch (final StatusRuntimeException failure) {

            return failure.getStatus().getCode();
        }
    }

    private DocketServiceGrpc.DocketServiceBlockingStub caller(final String subject) {

        return DocketServiceGrpc.newBlockingStub(channels.createChannel(CHANNEL))
            .withInterceptors(new BearerTokenAuthenticationInterceptor(tokens.mintForSubject(subject, USER)));
    }

    private static String file(final DocketServiceGrpc.DocketServiceBlockingStub stub, final String reference) {

        final CreateDocketRequest.Builder create = CreateDocketRequest.newBuilder();
        create.getEntityBuilder().setReference(reference).setText(TEXT);
        return stub.createDocket(create.build()).getEntity().getId();
    }

    private static GetDocketByBusinessKeyRequest lookup(final String reference) {

        return GetDocketByBusinessKeyRequest.newBuilder().setReference(reference).build();
    }

    private static String reference() {

        return "DK-" + UUID.randomUUID();
    }
}
