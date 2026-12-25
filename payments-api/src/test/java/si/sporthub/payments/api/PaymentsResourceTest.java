package si.sporthub.payments.api;

import io.quarkus.test.junit.QuarkusTest;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.*;

@QuarkusTest
class PaymentsResourceTest {

    @Test
    void fullPaymentFlow_createRetryConflictWebhookAndGet() {
        String idempotencyKey = UUID.randomUUID().toString();
        String reservationId = UUID.randomUUID().toString();
        String payload = """
                {"reservationId":"%s","amount":"15.00","currency":"EUR"}
                """.formatted(reservationId);

        // create
        // exp 201 PENDING
        String paymentId = given()
                .contentType("application/json")
                .header("Idempotency-Key", idempotencyKey)
                .body(payload)
                .when().post("/v1/payments")
                .then()
                .statusCode(201)
                .body("status", equalTo("PENDING"))
                .body("amount", equalTo("15.00"))
                .extract().path("id");

        // same key and same payload
        // exp same ID (idempotent)
        given()
                .contentType("application/json")
                .header("Idempotency-Key", idempotencyKey)
                .body(payload)
                .when().post("/v1/payments")
                .then()
                .statusCode(201)
                .body("id", equalTo(paymentId));

        // same key and different amount
        // exp 409 Problem
        String conflictPayload = """
                {"reservationId":"%s","amount":"99.00","currency":"EUR"}
                """.formatted(reservationId);
        given()
                .contentType("application/json")
                .header("Idempotency-Key", idempotencyKey)
                .body(conflictPayload)
                .when().post("/v1/payments")
                .then()
                .statusCode(409)
                .contentType(containsString("application/problem+json"));

        // webhook SUCCEEDED
        // exp 204
        String webhook = """
                {"paymentId":"%s","providerTxId":"tx_it_123","status":"SUCCEEDED"}
                """.formatted(paymentId);
        given()
                .contentType("application/json")
                .header("X-Webhook-Signature", "test-sig")
                .body(webhook)
                .when().post("/v1/payments/webhook")
                .then()
                .statusCode(204);

        // GET confirms DB update
        given()
                .when().get("/v1/payments/" + paymentId)
                .then()
                .statusCode(200)
                .body("status", equalTo("SUCCEEDED"))
                .body("providerTxId", equalTo("tx_it_123"));
    }

    @Test
    void getPayment_returns404ProblemForUnknownId() {
        given()
                .when().get("/v1/payments/" + UUID.randomUUID())
                .then()
                .statusCode(404)
                .contentType(containsString("application/problem+json"));
    }
}