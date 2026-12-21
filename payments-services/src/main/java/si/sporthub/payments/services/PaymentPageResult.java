package si.sporthub.payments.services;

import si.sporthub.payments.persistence.PaymentRecord;

import java.util.List;

public record PaymentPageResult(List<PaymentRecord> items, String nextCursor) {}
