package si.sporthub.payments.api;

import java.time.OffsetDateTime;
import java.util.UUID;

public record PaymentEvent(
        UUID eventId,
        String eventType,
        UUID paymentId,
        UUID reservationId,
        UUID userId,
        String amount,
        String currency,
        String reason,
        OffsetDateTime occurredAt
) {
}