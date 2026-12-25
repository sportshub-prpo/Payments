package si.sporthub.payments.persistence;

import io.quarkus.hibernate.orm.panache.PanacheRepositoryBase;
import io.quarkus.panache.common.Sort;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@ApplicationScoped
public class JpaPaymentRepository implements PaymentRepository {

    private final PaymentPanacheRepository panache;

    @Inject
    public JpaPaymentRepository(PaymentPanacheRepository panache) {
        this.panache = panache;
    }

    @Override
    public PaymentRecord save(PaymentRecord payment) {
        PaymentEntity existing = panache.findById(payment.id());
        if (existing == null) {
            PaymentEntity entity = new PaymentEntity(
                    payment.id(), payment.reservationId(), payment.userId(),
                    payment.amount(), payment.currency(), payment.status(),
                    payment.providerTxId(), payment.idempotencyKey(), payment.createdAt()
            );
            panache.persist(entity);
            return toRecord(entity);
        }
        existing.setStatus(payment.status());
        existing.setProviderTxId(payment.providerTxId());
        return toRecord(existing);
    }

    @Override
    public Optional<PaymentRecord> findById(UUID id) {
        return panache.findByIdOptional(id).map(this::toRecord);
    }

    @Override
    public Optional<PaymentRecord> findByIdempotencyKey(UUID idempotencyKey) {
        return panache.find("idempotencyKey", idempotencyKey)
                .firstResultOptional()
                .map(this::toRecord);
    }

    @Override
    public List<PaymentRecord> findAll(PaymentStatus statusFilter) {
        Sort sort = Sort.by("createdAt").and("id");
        List<PaymentEntity> entities = statusFilter == null
                ? panache.listAll(sort)
                : panache.list("status", sort, statusFilter);
        return entities.stream().map(this::toRecord).toList();
    }

    private PaymentRecord toRecord(PaymentEntity e) {
        return new PaymentRecord(
                e.getId(), e.getReservationId(), e.getUserId(), e.getAmount(),
                e.getCurrency(), e.getStatus(), e.getProviderTxId(),
                e.getIdempotencyKey(), e.getCreatedAt()
        );
    }

    @ApplicationScoped
    public static class PaymentPanacheRepository implements PanacheRepositoryBase<PaymentEntity, UUID> {
    }
}