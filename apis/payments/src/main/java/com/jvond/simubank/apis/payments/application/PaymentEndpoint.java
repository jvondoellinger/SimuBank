package com.jvond.simubank.apis.payments.application;

import com.jvond.simubank.apis.payments.domain.aggregates.Payment;
import com.jvond.simubank.shared.identity.CurrentActor;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import reactor.core.publisher.Mono;
import tools.jackson.databind.JsonNode;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;

@RestController
final class PaymentEndpoint {
    private final PaymentService payments;
    private final CurrentActor actors;
    PaymentEndpoint(PaymentService payments,CurrentActor actors){this.payments=payments;this.actors=actors;}
    @GetMapping("/api/payments/methods") Map<Payment.Method,Boolean> methods(){return payments.methods();}
    @PostMapping("/api/payments") Mono<ResponseEntity<PaymentResponse>> create(@RequestBody PaymentRequest request){
        return actors.current().flatMap(actor->payments.create(actor.userId(),request.idempotencyKey(),request.method(),request.direction(),request.amount(),request.description()))
                .map(payment->ResponseEntity.accepted().cacheControl(CacheControl.noStore()).body(response(payment)));
    }
    @GetMapping("/api/payments/{id}") Mono<ResponseEntity<PaymentResponse>> get(@PathVariable UUID id){
        return actors.current().flatMap(actor->payments.get(actor.userId(),id)).map(payment->ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(response(payment)))
                .defaultIfEmpty(ResponseEntity.notFound().build());
    }
    @PostMapping("/api/payments/{id}/refund") Mono<ResponseEntity<PaymentResponse>> refund(@PathVariable UUID id){
        return actors.current().flatMap(actor->payments.requestRefund(actor.userId(),id)).map(payment->ResponseEntity.accepted().cacheControl(CacheControl.noStore()).body(response(payment)));
    }
    @PostMapping("/internal/payments/stripe/webhook") Mono<ResponseEntity<Void>> webhook(@RequestBody JsonNode raw){
        return Mono.defer(()->payments.webhook(StripeEvent.parse(raw))).thenReturn(ResponseEntity.noContent().build());
    }
    @ExceptionHandler(IllegalArgumentException.class) ResponseEntity<ErrorResponse> invalid(IllegalArgumentException error){
        String code=error.getMessage();return ResponseEntity.badRequest().body(new ErrorResponse(code!=null&&code.matches("[A-Z_]+")?code:"INVALID_PAYMENT_REQUEST"));
    }
    private PaymentResponse response(Payment p){return new PaymentResponse(p.id(),p.method(),p.actualMethod(),p.direction(),p.amount(),p.description(),p.status(),
            p.actionUrl(),p.refundedAmount(),p.createdAt(),p.updatedAt(),"BRL");}
    record PaymentRequest(UUID idempotencyKey,Payment.Method method,Payment.Direction direction,long amount,String description){
        @Override public String toString(){return "PaymentRequest[redacted]";}
    }
    record PaymentResponse(UUID id,Payment.Method method,String actualMethod,Payment.Direction direction,long amount,String description,
                           Payment.Status status,String actionUrl,long refundedAmount,Instant createdAt,Instant updatedAt,String currency){
        @Override public String toString(){return "PaymentResponse[id="+id+",status="+status+"]";}
    }
    record ErrorResponse(String code){}
}
