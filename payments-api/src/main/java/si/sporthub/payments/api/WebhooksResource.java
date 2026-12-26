package si.sporthub.payments.api;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.core.Response;
import si.sporthub.payments.api.generated.WebhooksApi;
import si.sporthub.payments.api.generated.model.PaymentWebhookRequest;
import si.sporthub.payments.api.generated.model.Problem;
import si.sporthub.payments.persistence.PaymentRecord;
import si.sporthub.payments.persistence.PaymentStatus;
import si.sporthub.payments.services.PaymentConflictException;
import si.sporthub.payments.services.PaymentNotFoundException;
import si.sporthub.payments.services.PaymentService;

import java.net.URI;

@Path("/")
@ApplicationScoped
public class WebhooksResource implements WebhooksApi {

    private final PaymentService paymentService;
    private final PaymentEventPublisher paymentEventPublisher;

    @Inject
    public WebhooksResource(PaymentService paymentService, PaymentEventPublisher paymentEventPublisher) {
        this.paymentService = paymentService;
        this.paymentEventPublisher = paymentEventPublisher;
    }

    @Override
    public Response handlePaymentWebhook(String xWebhookSignature, PaymentWebhookRequest request) {
        try {
            PaymentStatus newStatus = PaymentStatus.valueOf(request.getStatus().name());
            PaymentRecord updated = paymentService.handleWebhook(
                    request.getPaymentId(), request.getProviderTxId(), newStatus);
            paymentEventPublisher.publish(updated, request.getReason());
            return Response.noContent().build();
        } catch (PaymentNotFoundException e) {
            return problem(Response.Status.NOT_FOUND, "Payment not found", e.getMessage());
        } catch (PaymentConflictException e) {
            return problem(Response.Status.CONFLICT, "Payment conflict", e.getMessage());
        }
    }

    private Response problem(Response.Status status, String title, String detail) {
        Problem p = new Problem();
        p.setType(URI.create("https://sporthub.si/problems/" + status.name().toLowerCase().replace('_', '-')));
        p.setTitle(title);
        p.setStatus(status.getStatusCode());
        p.setDetail(detail);
        p.setInstance("/v1/payments/webhook");
        return Response.status(status)
                .type("application/problem+json")
                .entity(p)
                .build();
    }
}