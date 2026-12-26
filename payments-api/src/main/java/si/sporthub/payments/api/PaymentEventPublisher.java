package si.sporthub.payments.api;

import io.smallrye.reactive.messaging.rabbitmq.OutgoingRabbitMQMetadata;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import org.eclipse.microprofile.reactive.messaging.Channel;
import org.eclipse.microprofile.reactive.messaging.Emitter;
import org.eclipse.microprofile.reactive.messaging.Message;
import si.sporthub.payments.persistence.PaymentRecord;
import si.sporthub.payments.persistence.PaymentStatus;

import java.time.OffsetDateTime;
import java.util.UUID;

@ApplicationScoped
public class PaymentEventPublisher {

    private final Emitter<PaymentEvent> emitter;

    @Inject
    public PaymentEventPublisher(@Channel("payments-events") Emitter<PaymentEvent> emitter) {
        this.emitter = emitter;
    }

    public void publish(PaymentRecord payment, String reason) {
        boolean succeeded = payment.status() == PaymentStatus.SUCCEEDED;
        String eventType = succeeded ? "PaymentSucceeded" : "PaymentFailed";
        String routingKey = succeeded ? "payment.succeeded" : "payment.failed";

        PaymentEvent event = new PaymentEvent(
                UUID.randomUUID(), // for idempotency
                eventType,
                payment.id(),
                payment.reservationId(),
                payment.userId(),
                payment.amount().toPlainString(),
                payment.currency(),
                succeeded ? null : reason,
                OffsetDateTime.now()
        );

        OutgoingRabbitMQMetadata metadata = OutgoingRabbitMQMetadata.builder()
                .withRoutingKey(routingKey)
                .build();

        emitter.send(Message.of(event).addMetadata(metadata));
    }
}