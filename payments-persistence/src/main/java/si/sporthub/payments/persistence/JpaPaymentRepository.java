package si.sporthub.payments.persistence;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;
import jakarta.persistence.TypedQuery;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@ApplicationScoped
public class JpaPaymentRepository implements PaymentRepository {

    private final EntityManager em;

    @Inject
    public JpaPaymentRepository(EntityManager em) {
        this.em = em;
    }

    @Override
    public PaymentRecord save(PaymentRecord payment) {
        PaymentEntity existing = em.find(PaymentEntity.class, payment.id());
        if (existing == null) {
            PaymentEntity entity = new PaymentEntity(
                    payment.id(),
                    payment.reservationId(),
                    payment.userId(),
                    payment.amount(),
                    payment.currency(),
                    payment.status(),
                    payment.providerTxId(),
                    payment.idempotencyKey(),
                    payment.createdAt()
            );
            em.persist(entity);
            return toRecord(entity);
        }
        existing.setStatus(payment.status());
        existing.setProviderTxId(payment.providerTxId());
        return toRecord(existing);
    }

    @Override
    public Optional<PaymentRecord> findById(UUID id) {
        return Optional.ofNullable(em.find(PaymentEntity.class, id))
                .map(this::toRecord);
    }

    @Override
    public Optional<PaymentRecord> findByIdempotencyKey(UUID idempotencyKey) {
        List<PaymentEntity> results = em.createQuery(
                        "SELECT p FROM PaymentEntity p WHERE p.idempotencyKey = :key",
                        PaymentEntity.class)
                .setParameter("key", idempotencyKey)
                .getResultList();
        return results.stream().findFirst().map(this::toRecord);
    }

    @Override
    public List<PaymentRecord> findAll(PaymentStatus statusFilter) {
        String jpql = statusFilter == null
                ? "SELECT p FROM PaymentEntity p ORDER BY p.createdAt, p.id"
                : "SELECT p FROM PaymentEntity p WHERE p.status = :status ORDER BY p.createdAt, p.id";

        TypedQuery<PaymentEntity> query = em.createQuery(jpql, PaymentEntity.class);
        if (statusFilter != null) {
            query.setParameter("status", statusFilter);
        }
        return query.getResultList().stream().map(this::toRecord).toList();
    }

    private PaymentRecord toRecord(PaymentEntity e) {
        return new PaymentRecord(
                e.getId(),
                e.getReservationId(),
                e.getUserId(),
                e.getAmount(),
                e.getCurrency(),
                e.getStatus(),
                e.getProviderTxId(),
                e.getIdempotencyKey(),
                e.getCreatedAt()
        );
    }
}