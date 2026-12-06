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

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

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

import dev.daymor.ultimanexus.jvm.example.spring.transport.grpc.grpc.CreateMemoRequest;
import dev.daymor.ultimanexus.jvm.example.spring.transport.grpc.grpc.DeleteMemoRequest;
import dev.daymor.ultimanexus.jvm.example.spring.transport.grpc.grpc.GetMemoRequest;
import dev.daymor.ultimanexus.jvm.example.spring.transport.grpc.grpc.ListMemosRequest;
import dev.daymor.ultimanexus.jvm.example.spring.transport.grpc.grpc.ListMemosResponse;
import dev.daymor.ultimanexus.jvm.example.spring.transport.grpc.grpc.MemoServiceGrpc;
import dev.daymor.ultimanexus.jvm.example.spring.transport.grpc.grpc.UpdateMemoRequest;
import dev.daymor.ultimanexus.jvm.test.functional.spring.PostgresContainerTestConfig;
import dev.daymor.ultimanexus.jvm.test.functional.spring.security.JwtTestFactory;
import dev.daymor.ultimanexus.jvm.test.functional.spring.security.SecuredFtTestConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * End-to-end functional test proving that {@code @OwnedBy} narrows every
 * gRPC procedure to the calling subject on the blocking stack.
 *
 * <p>
 * Two callers hold the same role and differ only in subject, which is the one
 * arrangement that separates an enforced owner from a role check. Every case
 * asserts both halves in one outcome list — the owner's call succeeding and
 * the other subject's call refused — because a refusal on its own also passes
 * when nobody can reach anything.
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
class MemoGrpcOwnershipFT {

    /** The in-process channel the test transport serves. */
    private static final String CHANNEL = "inProcess";

    /** The role both callers hold, so only ownership can separate them. */
    private static final String USER = "USER";

    /** The first caller's subject. */
    private static final String ALICE = "memo-alice";

    /** The second caller's subject. */
    private static final String BOB = "memo-bob";

    /** The text every memo is created with. */
    private static final String TEXT = "Call the carrier";

    /** The text an update writes. */
    private static final String UPDATED_TEXT = "Carrier called";

    /** The owner a create leaves unset: protobuf carries an unset string as empty. */
    private static final String NO_OWNER = "";

    /** How many rows a read streams back at most. */
    private static final int PAGE_SIZE = 100;

    /** The channel factory the client starter provides. */
    @Autowired
    private GrpcChannelFactory channels;

    /** Mints a bearer token for any subject and roles. */
    @Autowired
    private JwtTestFactory tokens;

    @Test
    void shouldLetOnlyTheOwnerReadMemoById() {

        final String bobs = create(caller(BOB), NO_OWNER);

        assertThat(
            List.of(outcome(() -> caller(BOB).getMemo(get(bobs))), outcome(() -> caller(ALICE).getMemo(get(bobs)))))
            .containsExactly(Status.Code.OK, Status.Code.NOT_FOUND);
    }

    @Test
    void shouldStreamOnlyTheCallersOwnMemos() {

        final String alices = create(caller(ALICE), NO_OWNER);
        final String bobs = create(caller(BOB), NO_OWNER);

        assertThat(listedIds(caller(ALICE))).contains(alices).doesNotContain(bobs);
    }

    @Test
    void shouldLetOnlyTheOwnerUpdateMemo() {

        final String bobs = create(caller(BOB), NO_OWNER);

        assertThat(List.of(outcome(() -> caller(ALICE).updateMemo(update(bobs))),
            outcome(() -> caller(BOB).updateMemo(update(bobs)))))
            .containsExactly(Status.Code.NOT_FOUND, Status.Code.OK);
    }

    @Test
    void shouldLetOnlyTheOwnerDeleteMemo() {

        final String bobs = create(caller(BOB), NO_OWNER);

        // The owner's read between the two deletes proves the other subject's refused delete left the row
        // in place, rather than removing it and answering NOT_FOUND afterwards.
        assertThat(List.of(outcome(() -> caller(ALICE).deleteMemo(delete(bobs))),
            outcome(() -> caller(BOB).getMemo(get(bobs))), outcome(() -> caller(BOB).deleteMemo(delete(bobs)))))
            .containsExactly(Status.Code.NOT_FOUND, Status.Code.OK, Status.Code.OK);
    }

    @Test
    void shouldRefuseCreatingMemoOwnedBySomebodyElse() {

        assertThat(List.of(outcome(() -> create(caller(ALICE), BOB)), outcome(() -> create(caller(ALICE), ALICE))))
            .containsExactly(Status.Code.PERMISSION_DENIED, Status.Code.OK);
    }

    @Test
    void shouldFileOwnerLessMemoAsTheCallersOwn() {

        final String alices = create(caller(ALICE), NO_OWNER);

        assertThat(caller(ALICE).getMemo(get(alices)).getEntity().getOwner()).isEqualTo(ALICE);
    }

    private MemoServiceGrpc.MemoServiceBlockingStub caller(final String subject) {

        return MemoServiceGrpc.newBlockingStub(channels.createChannel(CHANNEL))
            .withInterceptors(new BearerTokenAuthenticationInterceptor(tokens.mintForSubject(subject, USER)));
    }

    private static String create(final MemoServiceGrpc.MemoServiceBlockingStub stub, final String owner) {

        final CreateMemoRequest.Builder create = CreateMemoRequest.newBuilder();
        create.getEntityBuilder().setText(TEXT).setOwner(owner);
        return stub.createMemo(create.build()).getEntity().getId();
    }

    private static GetMemoRequest get(final String id) {

        return GetMemoRequest.newBuilder().setId(id).build();
    }

    private static UpdateMemoRequest update(final String id) {

        final UpdateMemoRequest.Builder update = UpdateMemoRequest.newBuilder().setId(id);
        update.getEntityBuilder().setText(UPDATED_TEXT);
        return update.build();
    }

    private static DeleteMemoRequest delete(final String id) {

        return DeleteMemoRequest.newBuilder().setId(id).build();
    }

    private static List<String> listedIds(final MemoServiceGrpc.MemoServiceBlockingStub stub) {

        final Iterator<ListMemosResponse> rows
            = stub.listMemos(ListMemosRequest.newBuilder().setPageSize(PAGE_SIZE).build());
        final List<String> ids = new ArrayList<>();

        while (rows.hasNext()) {

            ids.add(rows.next().getEntity().getId());
        }
        return ids;
    }

    private static Status.Code outcome(final GrpcCall call) {

        try {

            call.invoke();
            return Status.Code.OK;
        } catch (final StatusRuntimeException failure) {

            return failure.getStatus().getCode();
        }
    }

    /** One blocking procedure call, whose status is the outcome under test. */
    @FunctionalInterface
    private interface GrpcCall {

        /** Performs the call, throwing its status when the server refuses it. */
        void invoke();
    }
}
