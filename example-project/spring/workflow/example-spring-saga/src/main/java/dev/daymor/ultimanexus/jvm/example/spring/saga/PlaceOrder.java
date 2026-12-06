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

package dev.daymor.ultimanexus.jvm.example.spring.saga;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

import org.springframework.stereotype.Component;

import dev.daymor.ultimanexus.jvm.annotation.Saga;
import dev.daymor.ultimanexus.jvm.annotation.SagaStep;
import dev.daymor.ultimanexus.jvm.annotation.SagaStepKind;

/**
 * A multi-service order placement, written as an orchestrated saga.
 *
 * <p>
 * Each step is an ordinary method. The framework supplies the ordering,
 * the durable record, and the reverse-order unwind; the business meaning
 * of doing and undoing stays code that can be called and tested
 * directly.
 * </p>
 *
 * <p>
 * The three step kinds are all exercised here, because the difference
 * between them is what keeps a distributed transaction from ending up
 * half-applied. Reserving stock is <em>compensatable</em> — it can be
 * released. Capturing payment is the <em>pivot</em>: once the money has
 * moved there is no unwinding it, so nothing before it is undone.
 * Scheduling shipping is <em>retriable</em>: it runs past the pivot, so
 * the only acceptable outcome is that it eventually succeeds.
 * </p>
 *
 * <p>
 * The stubbed collaborators keep the example self-contained; a real
 * application would call other services here, which is exactly what the
 * saga exists to coordinate.
 * </p>
 *
 * {@snippet :
 *
 * SagaResult result = coordinator.run(definition, SagaContext.of("sku", "SKU-1"));
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@Saga
@Component
public class PlaceOrder {

    /** The amount that makes the stubbed payment service decline. */
    private static final String DECLINE_AMOUNT = "DECLINE";

    /** The reservations currently held, newest last. */
    private final List<String> reservations = Collections.synchronizedList(new ArrayList<>());

    /** The payments captured, newest last. */
    private final List<String> payments = Collections.synchronizedList(new ArrayList<>());

    /** The shipments scheduled, newest last. */
    private final List<String> shipments = Collections.synchronizedList(new ArrayList<>());

    /**
     * Reserves stock for the order, returning the reservation to release
     * if a later step fails.
     *
     * @param  sku the item to reserve.
     * @return     the reservation's identifier.
     */
    @SagaStep(compensate = "releaseStock")
    public String reserveStock(final String sku) {

        final String reservationId = "RES-" + sku + '-' + UUID.randomUUID();
        reservations.add(reservationId);
        return reservationId;
    }

    /**
     * Releases the reservation the action took, undoing it.
     *
     * @param reserveStock the reservation the action published.
     */
    public void releaseStock(final String reserveStock) {

        reservations.remove(reserveStock);
    }

    /**
     * Captures payment for the order — the point of no return.
     *
     * <p>
     * Declining is how the example shows a failed pivot: the reservation
     * taken before it is released, because the crossing never happened.
     * </p>
     *
     * @param  amount the amount to capture.
     * @return        the receipt's identifier.
     */
    @SagaStep(kind = SagaStepKind.PIVOT)
    public String capturePayment(final String amount) {

        if (DECLINE_AMOUNT.equals(amount)) {

            throw new IllegalStateException("The payment was declined");
        }
        final String receiptId = "RCPT-" + UUID.randomUUID();
        payments.add(receiptId);
        return receiptId;
    }

    /**
     * Schedules shipping, which runs after the pivot and is retried
     * rather than compensated.
     *
     * @param  capturePayment the receipt the pivot published.
     * @return                the shipment's identifier.
     */
    @SagaStep(kind = SagaStepKind.RETRIABLE)
    public String scheduleShipping(final String capturePayment) {

        final String shipmentId = "SHIP-" + capturePayment;
        shipments.add(shipmentId);
        return shipmentId;
    }

    /**
     * Returns the reservations currently held.
     *
     * @return the held reservations, never {@code null}.
     */
    public List<String> heldReservations() {

        return List.copyOf(reservations);
    }

    /**
     * Returns the payments captured.
     *
     * @return the captured payments, never {@code null}.
     */
    public List<String> capturedPayments() {

        return List.copyOf(payments);
    }

    /**
     * Returns the shipments scheduled.
     *
     * @return the scheduled shipments, never {@code null}.
     */
    public List<String> scheduledShipments() {

        return List.copyOf(shipments);
    }
}
