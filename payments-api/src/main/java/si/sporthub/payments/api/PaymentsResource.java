package si.sporthub.payments.api;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.core.Response;
import si.sporthub.payments.api.generated.PaymentsApi;
import si.sporthub.payments.api.generated.model.*;
import si.sporthub.payments.persistence.PaymentRecord;
import si.sporthub.payments.services.PaymentConflictException;
import si.sporthub.payments.services.PaymentNotFoundException;
import si.sporthub.payments.services.PaymentPageResult;
import si.sporthub.payments.services.PaymentService;

import java.math.BigDecimal;
import java.net.URI;
import java.util.List;
import java.util.UUID;

@Path("/")
@ApplicationScoped
public class PaymentsResource implements PaymentsApi {

    private final PaymentMapper paymentMapper;
    private final PaymentService paymentService;
    private static final UUID TEST_USER_ID = UUID.fromString("00000000-0000-0000-0000-000000000001");

    @Inject
    public PaymentsResource(PaymentService paymentService, PaymentMapper paymentMapper) {

        this.paymentService = paymentService;
        this.paymentMapper = paymentMapper;
    }


    @Override
    public Response createPayment(UUID idempotencyKey, CreatePaymentRequest request){

        try {

            PaymentRecord paymentRecord = paymentService.createPayment(
                    idempotencyKey,
                    request.getReservationId(),
                    TEST_USER_ID,
                    new BigDecimal(request.getAmount()),
                    request.getCurrency());
            Payment paymentDto = paymentMapper.toDto(paymentRecord);
            return Response.created(URI.create("/v1/payments/" + paymentDto.getId()))
                    .entity(paymentDto)
                    .build();

        }catch(PaymentConflictException e){
            return problem(Response.Status.CONFLICT, "Payment conflict", e.getMessage(), "/v1/payments");
        }

    }


    private Response problem(Response.Status status, String title, String message, String instance){
        Problem problem = new Problem();
        problem.setType(URI.create("https://sporthub.si/problems/" + status.name().toLowerCase().replace('_', '-')));
        problem.setTitle(title);
        problem.setStatus(status.getStatusCode());
        problem.setDetail(message);
        problem.setInstance(instance);

        return Response.status(status).type("application/problem+json").entity(problem).build();
    }

    @Override
    public Response getPayment(UUID id) {

        try{
            Payment payment = paymentMapper.toDto(paymentService.getPayment(id));
            return Response.ok().entity(payment).build();
        } catch (PaymentNotFoundException e){
            return problem(Response.Status.NOT_FOUND, "Payment not found", e.getMessage(), "/v1/payments/" + id);
        }
    }

    @Override
    public Response listPayments(Integer limit, String after, PaymentStatus status) {


        var passedStatus =
                status != null ?
                si.sporthub.payments.persistence.PaymentStatus.valueOf(status.name()) :
                null; // ts maybe chaging
        PaymentPageResult paymentPageResult = paymentService.listPayments(
                limit,
                after,
                passedStatus);

        List<Payment> items = paymentPageResult.items().stream().map(paymentMapper::toDto).toList();
        PaymentPage paymentPage = new PaymentPage();
        paymentPage.setItems(items);
        paymentPage.setNextCursor(paymentPageResult.nextCursor());
        return Response.ok(paymentPage).build();

    }



}