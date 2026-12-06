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

package dev.daymor.ultimanexus.jvm.example.spring.reactive;

import java.math.BigDecimal;
import java.util.Set;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.annotation.Operator;
import dev.daymor.ultimanexus.jvm.application.contract.filter.FilterCriterion;
import dev.daymor.ultimanexus.jvm.application.contract.filter.FilterRequest;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;

/**
 * Spends part of a voucher's balance, deciding in the database that no two
 * redemptions spend the same balance.
 *
 * <p>
 * The one hand-written piece of this example, because the decision is business
 * logic no annotation describes: a redemption reads the voucher, checks the
 * balance covers the amount, and writes the reduced balance through the
 * generated service's compare-and-set — only while the stored balance is still
 * the one it read. Two concurrent redemptions of a ten-euro voucher both see ten
 * and both pass the check; the database lets exactly one of them write, and the
 * other is answered {@code 409} to try again. A plain read-then-save would let
 * both spend the same ten euros.
 * </p>
 *
 * <p>
 * The write is still a full, audited update: it publishes the voucher's
 * {@code Updated} event and records a history revision, like any other.
 * </p>
 *
 * <p>
 * Relabelling a voucher is the other kind of write: it changes the code and
 * nothing else, through the generated service's field write. The request does
 * not read the voucher, so there is no balance to write back; the statement
 * names the one column it sets, and a redemption that spends the balance at the
 * same moment is not undone by it.
 * </p>
 *
 * {@snippet :
 *
 * POST /api/vouchers/{id}/redemptions
 * {"amount": 4.00}
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@RestController
public class VoucherRedemptions {

    /** The property whose stored value the write compares. */
    private static final String BALANCE = "balance";

    /** The one property a relabel writes. */
    private static final String CODE = "code";

    /** The generated reactive voucher service. */
    private final VoucherService vouchers;

    /**
     * Creates the endpoint over the generated service.
     *
     * @param voucherService the generated reactive voucher service.
     */
    public VoucherRedemptions(final VoucherService voucherService) {

        this.vouchers = voucherService;
    }

    /**
     * Spends {@code amount} from the voucher's balance.
     *
     * <p>
     * Mapped without the API prefix, which the framework prepends to every
     * application REST controller.
     * </p>
     *
     * {@snippet :
     *
     * Mono<ResponseEntity<VoucherEntity>> redeemed = redemptions.redeem(id, new Redemption(new BigDecimal("4.00")));
     * }
     *
     * @param  id         the voucher.
     * @param  redemption the amount to spend.
     * @return            {@code 200} with the voucher after the redemption, or
     *                    {@code 409} when the balance does not cover the amount
     *                    or changed while the redemption was decided.
     */
    @PostMapping("/vouchers/{id}/redemptions")
    public Mono<ResponseEntity<VoucherEntity>> redeem(
        @PathVariable final UUID id, @RequestBody final Redemption redemption) {

        return ReactorFlow.toMono(vouchers.findById(id))
            .flatMap(stored -> spend(id, stored, redemption.amount()))
            .map(ResponseEntity::ok)
            .defaultIfEmpty(ResponseEntity.status(HttpStatus.CONFLICT).build());
    }

    private Mono<VoucherEntity> spend(final UUID id, final VoucherEntity stored, final BigDecimal amount) {

        final BigDecimal balance = stored.getBalance();

        if (balance.compareTo(amount) < 0) {

            return Mono.empty();
        }
        final FilterRequest unchanged = FilterRequest.of(FilterCriterion.of(BALANCE, Operator.EQ, balance));

        return ReactorFlow
            .toMono(vouchers.updateByIdIf(id, unchanged, stored.toBuilder().balance(balance.subtract(amount)).build()));
    }

    /**
     * Changes the voucher's code and nothing else.
     *
     * <p>
     * Mapped without the API prefix, which the framework prepends to every
     * application REST controller.
     * </p>
     *
     * {@snippet :
     *
     * Mono<ResponseEntity<VoucherEntity>> relabelled = redemptions.relabel(id, new Relabel("VCH-NEW"));
     * }
     *
     * @param  id      the voucher.
     * @param  relabel the new code.
     * @return         {@code 200} with the voucher as stored, or {@code 404} when there is none.
     */
    @PostMapping("/vouchers/{id}/relabel")
    public
        Mono<ResponseEntity<VoucherEntity>> relabel(@PathVariable final UUID id, @RequestBody final Relabel relabel) {

        final VoucherEntity named = VoucherEntity.builder().code(relabel.code()).build();

        return ReactorFlow.toMono(vouchers.updateFieldsByIdIf(id, FilterRequest.empty(), named, Set.of(CODE)))
            .map(ResponseEntity::ok)
            .defaultIfEmpty(ResponseEntity.notFound().build());
    }

    /**
     * A redemption request.
     *
     * @param amount the amount to spend.
     */
    public record Redemption(BigDecimal amount) {}

    /**
     * A relabel request.
     *
     * @param code the new voucher code.
     */
    public record Relabel(String code) {}
}
