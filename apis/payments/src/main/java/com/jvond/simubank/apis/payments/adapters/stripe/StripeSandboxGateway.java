package com.jvond.simubank.apis.payments.adapters.stripe;

import com.jvond.simubank.apis.payments.domain.aggregates.Payment;
import com.jvond.simubank.apis.payments.domain.ports.PaymentStrategy.ProviderResult;
import com.jvond.simubank.apis.payments.domain.ports.PaymentProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.web.reactive.function.BodyInserters;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Mono;
import tools.jackson.databind.JsonNode;
import java.time.Duration;

@Component
public final class StripeSandboxGateway implements PaymentProvider {
    private final WebClient api;
    private final Duration timeout;
    private final boolean configured;
    private final String successUrl,cancelUrl;
    private final String approvedCard,approvedDebitCard,declinedCard;

    StripeSandboxGateway(@Value("${banking.payments.stripe.api-key:}") String key,
                         @Value("${banking.payments.stripe.api-version:2026-12-16.endive}") String version,
                         @Value("${banking.payments.stripe.timeout:15s}") Duration timeout,
                         @Value("${banking.payments.stripe.checkout-success-url:http://localhost:3000/payments/success}") String successUrl,
                         @Value("${banking.payments.stripe.checkout-cancel-url:http://localhost:3000/payments/cancel}") String cancelUrl,
                         @Value("${banking.payments.roulette.approved-test-method:pm_card_visa}") String approvedCard,
                         @Value("${banking.payments.roulette.approved-debit-test-method:pm_card_visa_debit}") String approvedDebitCard,
                         @Value("${banking.payments.roulette.declined-test-method:pm_card_visa_chargeDeclined}") String declinedCard) {
        this.configured=!key.isBlank();
        if(configured&&!key.startsWith("sk_test_")&&!key.startsWith("rk_test_"))throw new IllegalArgumentException("STRIPE_TEST_KEY_REQUIRED");
        if(!approvedCard.startsWith("pm_card_")||!approvedDebitCard.startsWith("pm_card_")||!declinedCard.startsWith("pm_card_"))throw new IllegalArgumentException("STRIPE_TEST_PAYMENT_METHOD_REQUIRED");
        this.api=WebClient.builder().baseUrl("https://api.stripe.com/v1").defaultHeader("Stripe-Version",version)
                .defaultHeaders(headers->{if(configured)headers.setBearerAuth(key);}).build();
        this.timeout=timeout;this.successUrl=successUrl;this.cancelUrl=cancelUrl;this.approvedCard=approvedCard;this.approvedDebitCard=approvedDebitCard;this.declinedCard=declinedCard;
    }
    public boolean configured(){return configured;}

    Mono<ProviderResult> card(Payment payment){
        var form=new LinkedMultiValueMap<String,String>();
        form.add("amount",Long.toString(payment.amount()));form.add("currency","brl");form.add("allowed_payment_method_types[]","card");
        form.add("confirm","true");
        String approval=payment.method()==Payment.Method.DEBIT_CARD?approvedDebitCard:approvedCard;
        form.add("payment_method",Boolean.TRUE.equals(payment.expectedSuccess())?approval:declinedCard);
        form.add("metadata[simubank_payment_id]",payment.id().toString());
        return post("/payment_intents",payment.id().toString(),form).map(result->{
            if(result.has("error")){
                JsonNode error=result.path("error"),intent=error.path("payment_intent");
                if(!intent.isMissingNode()&&!intent.isNull())requireSandbox(intent);
                return new ProviderResult(Payment.Status.FAILED,text(intent,"id"),null,null,text(error,"code"));
            }
            requireSandbox(result);
            return new ProviderResult(intentStatus(text(result,"status")),text(result,"id"),null,null,null);
        });
    }

    public Mono<ProviderResult> pix(Payment payment) {
        var form = new LinkedMultiValueMap<String, String>();
        form.add("amount", Long.toString(payment.amount()));
        form.add("currency", "brl");
        form.add("confirm", "true");
        form.add("allowed_payment_method_types[]", "pix");
        form.add("payment_method_data[type]", "pix");
        // The payer may be unknown when sharing a code. Only use synthetic sandbox details.
        form.add("payment_method_data[billing_details][name]", "SimuBank Sandbox");
        form.add("payment_method_data[billing_details][email]", "pix@example.com");
        form.add("payment_method_data[billing_details][address][country]", "BR");
        form.add("metadata[simubank_payment_id]", payment.id().toString());
        return post("/payment_intents", payment.id().toString(), form)
                .map(result -> pixResult(payment, result));
    }

    static ProviderResult pixResult(Payment payment, JsonNode result) {
        if (result.has("error"))
            return new ProviderResult(Payment.Status.FAILED, null, null, null, text(result.path("error"), "code"));
        requireSandbox(result);
        String intent = text(result, "id");
        if (intent == null || !intent.startsWith("pi_") || result.path("amount").asLong(-1) != payment.amount()
                || !"brl".equals(text(result, "currency"))
                || !payment.id().toString().equals(text(result.path("metadata"), "simubank_payment_id")))
            throw new IllegalStateException("INVALID_PIX_INTENT");
        JsonNode qr = result.path("next_action").path("pix_display_qr_code");
        String code = text(qr, "data");
        String image = text(qr, "image_url_png");
        long expiry = qr.path("expires_at").asLong(0);
        if (!"requires_action".equals(text(result, "status")) || code == null || code.isBlank()
                || image == null || !image.startsWith("https://") || expiry <= 0)
            return new ProviderResult(Payment.Status.REVIEW_REQUIRED, intent, null, null, "PIX_INSTRUCTIONS_UNAVAILABLE");
        var pix = new com.jvond.simubank.apis.payments.domain.valueobjects.PixCharge(
                payment.pix().senderId(), code, image, java.time.Instant.ofEpochSecond(expiry));
        return new ProviderResult(Payment.Status.REQUIRES_ACTION, intent, null,
                text(qr, "hosted_instructions_url"), null, pix);
    }

    Mono<ProviderResult> checkout(Payment payment,String type){
        var form=new LinkedMultiValueMap<String,String>();
        form.add("mode","payment");form.add("success_url",successUrl);form.add("cancel_url",cancelUrl);
        for (String excluded : java.util.List.of("card","pix","boleto")) {
            if ("dynamic".equals(type)?"card".equals(excluded):!type.equals(excluded)) form.add("excluded_payment_method_types[]",excluded);
        }
        form.add("integration_identifier","simubank-checkout-vznqkhxu");
        form.add("metadata[simubank_payment_id]",payment.id().toString());
        form.add("payment_intent_data[metadata][simubank_payment_id]",payment.id().toString());
        form.add("line_items[0][price_data][currency]","brl");form.add("line_items[0][price_data][unit_amount]",Long.toString(payment.amount()));
        form.add("line_items[0][price_data][product_data][name]","SimuBank sandbox transaction");form.add("line_items[0][quantity]","1");
        return post("/checkout/sessions",payment.id().toString(),form).map(result->{
            if(result.has("error"))return new ProviderResult(Payment.Status.FAILED,null,null,null,text(result.path("error"),"code"));
            requireSandbox(result);
            return new ProviderResult(Payment.Status.REQUIRES_ACTION,text(result,"payment_intent"),text(result,"id"),text(result,"url"),null);
        });
    }

    public Mono<String> resolveActualMethod(String intentId){
        if(!configured||intentId==null||!intentId.startsWith("pi_"))return Mono.error(new IllegalStateException("STRIPE_INTENT_REQUIRED"));
        return api.get().uri(builder->builder.path("/payment_intents/{id}").queryParam("expand[]","latest_charge").build(intentId))
                .retrieve().bodyToMono(JsonNode.class).timeout(timeout).map(json->{
                    requireSandbox(json);JsonNode details=json.path("latest_charge").path("payment_method_details");
                    String type=text(details,"type");if(type==null)throw new IllegalStateException("STRIPE_PAYMENT_METHOD_UNAVAILABLE");
                    String wallet=text(details.path("card").path("wallet"),"type");
                    if(wallet!=null)return wallet.toUpperCase(java.util.Locale.ROOT);
                    String funding=text(details.path("card"),"funding");
                    if("card".equals(type)&&"debit".equals(funding))return "DEBIT_CARD";
                    if("card".equals(type)&&"credit".equals(funding))return "CREDIT_CARD";
                    return type.toUpperCase(java.util.Locale.ROOT);
                });
    }

    public Mono<Void> closeUnfinished(String intentId,String sessionId,java.util.UUID eventId){
        return Mono.defer(()->{
            if(!configured)return Mono.error(new IllegalStateException("STRIPE_SANDBOX_NOT_CONFIGURED"));
            if(sessionId!=null&&sessionId.startsWith("cs_test_")){
                return api.get().uri("/checkout/sessions/{id}",sessionId).retrieve().bodyToMono(JsonNode.class).timeout(timeout)
                        .flatMap(session->{requireSandbox(session);if(!"open".equals(text(session,"status")))return Mono.empty();
                            return post("/checkout/sessions/"+sessionId+"/expire","erase-"+eventId,new LinkedMultiValueMap<>())
                                    .flatMap(result->{if(result.has("error"))return Mono.error(new IllegalStateException("STRIPE_CHECKOUT_EXPIRY_FAILED"));requireSandbox(result);return Mono.empty();});});
            }
            if(intentId!=null&&intentId.startsWith("pi_")){
                return api.get().uri("/payment_intents/{id}",intentId).retrieve().bodyToMono(JsonNode.class).timeout(timeout)
                        .flatMap(intent->{requireSandbox(intent);String status=text(intent,"status");
                            if("succeeded".equals(status)||"canceled".equals(status))return Mono.empty();
                            return post("/payment_intents/"+intentId+"/cancel","erase-"+eventId,new LinkedMultiValueMap<>())
                                    .flatMap(result->{if(result.has("error"))return Mono.error(new IllegalStateException("STRIPE_INTENT_CANCELLATION_PENDING"));requireSandbox(result);return Mono.empty();});});
            }
            return Mono.empty();
        });
    }

    public Mono<ProviderResult> refund(Payment payment){
        var form=new LinkedMultiValueMap<String,String>();form.add("payment_intent",payment.intentId());
        form.add("amount",Long.toString(payment.amount()-payment.refundedAmount()));
        return post("/refunds","refund-"+payment.id(),form).map(result->{
            if(result.has("error"))return new ProviderResult(Payment.Status.REVIEW_REQUIRED,payment.intentId(),payment.sessionId(),null,text(result.path("error"),"code"));
            String status=text(result,"status");
            Payment.Status target="succeeded".equals(status)?Payment.Status.REFUNDED:"pending".equals(status)?Payment.Status.REFUND_PENDING:Payment.Status.REVIEW_REQUIRED;
            return new ProviderResult(target,payment.intentId(),payment.sessionId(),null,null);
        });
    }

    private Mono<JsonNode> post(String path,String idempotency,LinkedMultiValueMap<String,String> form){
        if(!configured)return Mono.error(new IllegalStateException("STRIPE_SANDBOX_NOT_CONFIGURED"));
        return api.post().uri(path).header("Idempotency-Key",idempotency).contentType(MediaType.APPLICATION_FORM_URLENCODED)
                .body(BodyInserters.fromFormData(form)).exchangeToMono(response->response.bodyToMono(JsonNode.class).flatMap(json->{
                    if(response.statusCode().is2xxSuccessful())return Mono.just(json);
                    int status=response.statusCode().value();String type=text(json.path("error"),"type");
                    if(status==402||status==400&&"invalid_request_error".equals(type))return Mono.just(json);
                    return Mono.error(new IllegalStateException("STRIPE_PROVIDER_UNAVAILABLE"));
                })).timeout(timeout).switchIfEmpty(Mono.error(new IllegalStateException("STRIPE_PROVIDER_EMPTY_RESPONSE")));
    }
    private static void requireSandbox(JsonNode value){if(!value.has("livemode")||value.path("livemode").asBoolean(true))throw new IllegalStateException("STRIPE_LIVE_RESPONSE_REJECTED");}
    private static String text(JsonNode node,String field){JsonNode val=node.path(field);return val.isString()?val.asText():null;}
    private static Payment.Status intentStatus(String status){
        if(status==null)return Payment.Status.REVIEW_REQUIRED;
        return switch(status){case "succeeded"->Payment.Status.SUCCEEDED;case "processing","requires_capture"->Payment.Status.PROCESSING;
            case "requires_action","requires_confirmation"->Payment.Status.REQUIRES_ACTION;case "requires_payment_method"->Payment.Status.FAILED;
            case "canceled"->Payment.Status.CANCELED;default->Payment.Status.REVIEW_REQUIRED;};
    }
}
