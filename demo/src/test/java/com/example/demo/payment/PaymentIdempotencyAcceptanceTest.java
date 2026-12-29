package com.example.demo.payment;

import com.example.demo.common.data.OrderDetails;
import com.example.demo.common.events.OrderPayedEvent;
import com.example.demo.common.events.OrderPaymentFailedEvent;
import com.example.demo.common.events.OrderProductStockVerifiedEvent;
import com.example.demo.payment.infra.adapters.repo.PaymentRecordSpringRepo;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.modulith.events.core.EventPublicationRegistry;
import org.springframework.modulith.test.ApplicationModuleTest;
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.List;

import static org.awaitility.Awaitility.await;
import static org.junit.jupiter.api.Assertions.assertEquals;

@ApplicationModuleTest(mode = ApplicationModuleTest.BootstrapMode.ALL_DEPENDENCIES)
@RecordApplicationEvents
class PaymentIdempotencyAcceptanceTest {

    private static final Integer ORDER_ID = 940_300;
    private static final Integer FAILED_ORDER_ID = 940_301;

    @Autowired
    private ApplicationEventPublisher eventPublisher;

    @Autowired
    private ApplicationEvents events;

    @Autowired
    private EventPublicationRegistry eventPublications;

    @Autowired
    private TransactionTemplate transactionTemplate;

    @Autowired
    private PaymentRecordSpringRepo paymentRecords;

    @AfterEach
    void removePaymentRecord() {
        deletePaymentRecord(ORDER_ID);
        deletePaymentRecord(FAILED_ORDER_ID);
    }

    @Test
    void duplicate_stock_verified_events_publish_only_one_payment_result() {
        OrderDetails orderDetails = new OrderDetails(
                ORDER_ID,
                940_300,
                "payment-token-940300",
                List.of(),
                null,
                BigDecimal.ZERO
        );
        OrderProductStockVerifiedEvent event = new OrderProductStockVerifiedEvent(orderDetails);

        publishEvent(event);
        awaitEventHandling(event);
        publishEvent(event);
        awaitEventHandling(event);

        long paymentResults = events.stream(OrderPayedEvent.class)
                .filter(paid -> ORDER_ID.equals(paid.orderDetails().orderId()))
                .count();
        assertEquals(1, paymentResults);
    }

    @Test
    void duplicate_stock_verified_events_publish_only_one_payment_failure() {
        OrderDetails orderDetails = new OrderDetails(
                FAILED_ORDER_ID,
                940_301,
                "",
                List.of(),
                null,
                BigDecimal.ZERO
        );
        OrderProductStockVerifiedEvent event = new OrderProductStockVerifiedEvent(orderDetails);

        publishEvent(event);
        awaitEventHandling(event);
        publishEvent(event);
        awaitEventHandling(event);

        long paymentFailures = events.stream(OrderPaymentFailedEvent.class)
                .filter(failed -> FAILED_ORDER_ID.equals(failed.orderDetails().orderId()))
                .count();
        assertEquals(1, paymentFailures);
    }

    private void deletePaymentRecord(Integer orderId) {
        if (paymentRecords.existsById(orderId)) {
            paymentRecords.deleteById(orderId);
        }
    }

    private void publishEvent(Object event) {
        transactionTemplate.executeWithoutResult(status -> eventPublisher.publishEvent(event));
    }

    private void awaitEventHandling(Object event) {
        await().atMost(Duration.ofSeconds(5)).until(() ->
                eventPublications.findIncompletePublications().stream()
                        .noneMatch(publication -> event.equals(publication.getEvent()))
        );
    }
}
