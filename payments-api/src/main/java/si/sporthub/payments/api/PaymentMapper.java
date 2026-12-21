package si.sporthub.payments.api;

import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import si.sporthub.payments.api.generated.model.Payment;
import si.sporthub.payments.api.generated.model.PaymentStatus;
import si.sporthub.payments.persistence.PaymentRecord;

import java.math.BigDecimal;

@Mapper(componentModel = "cdi")
public interface PaymentMapper {

    @Mapping(target = "amount", expression = "java(formatAmount(record.amount()))")
    @Mapping(target = "status", expression = "java(mapStatus(record.status()))")
    Payment toDto(PaymentRecord record);

    default String formatAmount(BigDecimal amount) {
        return amount != null ? amount.toPlainString() : null;
    }

    default PaymentStatus mapStatus(si.sporthub.payments.persistence.PaymentStatus status) {
        return status != null ? PaymentStatus.valueOf(status.name()) : null;
    }
}