package si.sporthub.payments.services;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import si.sporthub.payments.persistence.PaymentRecord;
import si.sporthub.payments.persistence.PaymentRepository;
import si.sporthub.payments.persistence.PaymentStatus;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PaymentServiceTest {

    @Mock
    PaymentRepository paymentRepository;

    @InjectMocks
    PaymentService service;
    /*
    PaymentService service;

    @BeforeEach
    void setUp() {
        service = new PaymentService(paymentRepository);
    }
    */


    // check if unused idempotency key creates a pending payment and calls save once
    @Test
    void createPayment_savesNewPendingPaymentWhenKeyIsUnused() {
        UUID key = UUID.randomUUID();
        UUID reservationId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();

        when(paymentRepository.findByIdempotencyKey(key)).thenReturn(Optional.empty());
        when(paymentRepository.save(any(PaymentRecord.class))).thenAnswer(inv -> inv.getArgument(0));

        PaymentRecord created = service.createPayment(key, reservationId, userId, new BigDecimal("12.50"), "EUR"); // when the save is called with our mock repo the when definition is used

        assertEquals(PaymentStatus.PENDING, created.status());
        assertEquals(key, created.idempotencyKey());
        verify(paymentRepository).save(any(PaymentRecord.class));
        // this makes sure the .save was called (also checks if it was called exactly once) (this check is bascially so we dont jsut retunr the object back but so we actually run the save, since otherswie the asert equals would still pass yk
        // i can call it liek veirfy(paymentrepo, never()).save(any())
    }

    // check if same key and same payload (evne fo rliek 12.50 12.5) returns sam eobject without saving again
    @Test
    void createPayment_isIdempotentForSameKeyAndPayload() {
        UUID key = UUID.randomUUID();
        UUID reservationId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        PaymentRecord existing = samplePayment(UUID.randomUUID(), reservationId, userId, new BigDecimal("12.50"), PaymentStatus.PENDING, key);

        when(paymentRepository.findByIdempotencyKey(key)).thenReturn(Optional.of(existing));

        PaymentRecord result = service.createPayment(key, reservationId, userId, new BigDecimal("12.5"), "EUR");

        assertEquals(existing.id(), result.id());
        verify(paymentRepository, never()).save(any()); // we check that the save didnt run since it was the same reuest
    }

    // check that same key with a different amount throws conflict and doesnt save
    @Test
    void createPayment_throwsConflictForSameKeyWithDifferentAmount() {
        UUID key = UUID.randomUUID();
        UUID reservationId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        PaymentRecord existing = samplePayment(UUID.randomUUID(), reservationId, userId, new BigDecimal("12.50"), PaymentStatus.PENDING, key);

        when(paymentRepository.findByIdempotencyKey(key)).thenReturn(Optional.of(existing));

        assertThrows(PaymentConflictException.class, () ->
                service.createPayment(key, reservationId, userId, new BigDecimal("20.00"), "EUR"));
        verify(paymentRepository, never()).save(any());
    }

    // chec kif valid webhook moves pending to succeeded sets providerTxId and saves
    @Test
    void handleWebhook_transitionsPendingToSucceeded() {
        PaymentRecord pending = samplePayment(UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), new BigDecimal("15.00"), PaymentStatus.PENDING, UUID.randomUUID());

        when(paymentRepository.findById(pending.id())).thenReturn(Optional.of(pending));
        when(paymentRepository.save(any(PaymentRecord.class))).thenAnswer(inv -> inv.getArgument(0));

        PaymentRecord updated = service.handleWebhook(pending.id(), "tx_123", PaymentStatus.SUCCEEDED);

        assertEquals(PaymentStatus.SUCCEEDED, updated.status());
        assertEquals("tx_123", updated.providerTxId());
        verify(paymentRepository).save(any(PaymentRecord.class));
    }

    // duplicate succeeded webhook does nothing, trying to flip it to failed throws conflict
    @Test
    void handleWebhook_isIdempotentAndRejectsStatusFlip() {
        PaymentRecord succeeded = samplePayment(UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), new BigDecimal("15.00"), PaymentStatus.SUCCEEDED, UUID.randomUUID());

        when(paymentRepository.findById(succeeded.id())).thenReturn(Optional.of(succeeded));

        // Same status retry returns existing without saving
        PaymentRecord retry = service.handleWebhook(succeeded.id(), "tx_123", PaymentStatus.SUCCEEDED);
        assertEquals(PaymentStatus.SUCCEEDED, retry.status());
        verify(paymentRepository, never()).save(any());

        // Flipping SUCCEEDED -> FAILED throws conflict
        assertThrows(PaymentConflictException.class, () ->
                service.handleWebhook(succeeded.id(), "tx_999", PaymentStatus.FAILED));
    }

    // unknown id throws not found
    @Test
    void getPayment_throwsNotFoundForUnknownId() {
        UUID unknown = UUID.randomUUID();
        when(paymentRepository.findById(unknown)).thenReturn(Optional.empty());

        assertThrows(PaymentNotFoundException.class, () -> service.getPayment(unknown));
    }

    // checks cursor paging over 3 items with limit 2
    @Test
    void listPayments_supportsCursorPagination() {
        PaymentRecord p1 = samplePayment(UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(),
                new BigDecimal("10.00"), PaymentStatus.PENDING, UUID.randomUUID());
        PaymentRecord p2 = samplePayment(UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(),
                new BigDecimal("11.00"), PaymentStatus.PENDING, UUID.randomUUID());
        PaymentRecord p3 = samplePayment(UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(),
                new BigDecimal("12.00"), PaymentStatus.PENDING, UUID.randomUUID());

        when(paymentRepository.findAll(null)).thenReturn(List.of(p1, p2, p3));

        PaymentPageResult page1 = service.listPayments(2, null, null);
        assertEquals(2, page1.items().size());
        assertEquals(p2.id().toString(), page1.nextCursor());

        PaymentPageResult page2 = service.listPayments(2, page1.nextCursor(), null);
        assertEquals(1, page2.items().size());
        assertNull(page2.nextCursor());
    }

    private PaymentRecord samplePayment(UUID id, UUID reservationId, UUID userId, BigDecimal amount, PaymentStatus status, UUID key) {
        return new PaymentRecord(id, reservationId, userId, amount, "EUR", status, null, key, OffsetDateTime.now());
    }
}