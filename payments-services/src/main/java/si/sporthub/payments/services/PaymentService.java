package si.sporthub.payments.services;


import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;
import si.sporthub.payments.persistence.PaymentRecord;
import si.sporthub.payments.persistence.PaymentRepository;
import si.sporthub.payments.persistence.PaymentStatus;

import java.beans.Transient;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;


@ApplicationScoped
public class PaymentService {

    private final PaymentRepository paymentRepository;

    @Inject
    public PaymentService(PaymentRepository paymentRepository){
        this.paymentRepository = paymentRepository;
    }

    @Transactional
    public PaymentRecord createPayment(
            UUID idempotencyKey,
            UUID reservationId,
            UUID userId,
            BigDecimal amount,
            String currency
    )
    {
        Optional<PaymentRecord> existing = paymentRepository.findByIdempotencyKey(idempotencyKey);
        if(existing.isPresent()){
            PaymentRecord prev = existing.get();
            boolean samePayload = prev.reservationId().equals(reservationId) && prev.amount().compareTo(amount) == 0 && prev.currency().equals(currency);
            if(!samePayload){
                throw new PaymentConflictException("Idempotency-Key reused with different payment payload");
            }
            return prev;
        }

        PaymentRecord created = new PaymentRecord(
                UUID.randomUUID(),
                reservationId,
                userId,
                amount,
                currency,
                PaymentStatus.PENDING,
                null,
                idempotencyKey,
                OffsetDateTime.now()
        );
        return paymentRepository.save(created);

    }



    public PaymentRecord getPayment(UUID id) {
        return paymentRepository.findById(id)
                .orElseThrow(() -> new PaymentNotFoundException(id));
    }

    public PaymentPageResult listPayments(int limit, String after, PaymentStatus paymentStatus) {
        List<PaymentRecord> all = paymentRepository.findAll(paymentStatus);

        int startIdx = 0;
        if (after != null && !after.isBlank()) {
            for (int i = 0; i < all.size(); i++) {
                if (all.get(i).id().toString().equals(after)) {
                    startIdx = i + 1;
                    break;
                }
            }
        }

        int endIdx = Math.min(startIdx + limit, all.size());
        List<PaymentRecord> page = all.subList(startIdx, endIdx);
        String nextCursor = endIdx < all.size() ? page.getLast().id().toString() : null;
        return new PaymentPageResult(page, nextCursor);
    }

    @Transactional
    public PaymentRecord handleWebhook(UUID paymentId, String providerTxId, PaymentStatus paymentStatus) {
        PaymentRecord current = getPayment(paymentId);

        // so if we get succeded when we already marked it as such then its just returned back idempotently
        if (current.status() == paymentStatus) {
            return current;
        }
        if (current.status() != PaymentStatus.PENDING) { // we dont want to be changing from failed to succeeded or vice versa
            throw new PaymentConflictException(
                    "Payment " + paymentId + " already has status " + current.status());
        }

        PaymentRecord updated = new PaymentRecord(
                current.id(),
                current.reservationId(),
                current.userId(),
                current.amount(),
                current.currency(),
                paymentStatus,
                providerTxId,
                current.idempotencyKey(),
                current.createdAt()
        );
        return paymentRepository.save(updated);
    }
}
