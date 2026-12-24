package com.jvond.simubank.apis.accounts.application;

import com.jvond.simubank.apis.accounts.domain.aggregates.ScheduledPayment;
import com.jvond.simubank.shared.identity.CurrentActor;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import reactor.core.publisher.Mono;
import java.time.Instant;
import java.util.*;

@RestController
@RequestMapping("/api/accounts/me/scheduled-payments")
final class ScheduledPaymentEndpoint {
    private final ScheduledPaymentService schedules;
    private final CurrentActor actors;
    ScheduledPaymentEndpoint(ScheduledPaymentService schedules,CurrentActor actors){this.schedules=schedules;this.actors=actors;}
    @PostMapping Mono<ResponseEntity<Response>> create(@RequestBody Request request){return actors.current().flatMap(actor->schedules.create(actor.userId(),request.idempotencyKey(),request.method(),request.destinationAccount(),request.amount(),request.description(),request.dueAt()))
            .map(p->ResponseEntity.status(HttpStatus.CREATED).body(response(p)));}
    @GetMapping Mono<ResponseEntity<List<Response>>> list(@RequestParam(defaultValue="0") int page,@RequestParam(defaultValue="20") int size){return actors.current().flatMap(actor->schedules.list(actor.userId(),page,size))
            .map(items->ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(items.stream().map(this::response).toList()));}
    @GetMapping("/{id}") Mono<ResponseEntity<Response>> get(@PathVariable UUID id){return actors.current().flatMap(actor->schedules.get(actor.userId(),id)).map(p->ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(response(p))).defaultIfEmpty(ResponseEntity.notFound().build());}
    @DeleteMapping("/{id}") Mono<ResponseEntity<Void>> cancel(@PathVariable UUID id){return actors.current().flatMap(actor->schedules.cancel(actor.userId(),id)).thenReturn(ResponseEntity.noContent().build());}
    @ExceptionHandler(IllegalArgumentException.class) ResponseEntity<Map<String,String>> invalid(IllegalArgumentException e){String code=e.getMessage();return ResponseEntity.badRequest().body(Map.of("code",code!=null&&code.matches("[A-Z_]+")?code:"INVALID_SCHEDULE_REQUEST"));}
    private Response response(ScheduledPayment p){return new Response(p.id(),p.method(),p.destinationAccount(),p.amount(),p.description(),p.dueAt(),p.status(),p.failureCode(),"BRL");}
    record Request(UUID idempotencyKey,ScheduledPayment.Method method,UUID destinationAccount,long amount,String description,Instant dueAt){@Override public String toString(){return "ScheduledPaymentRequest[redacted]";}}
    record Response(UUID id,ScheduledPayment.Method method,UUID destinationAccount,long amount,String description,Instant dueAt,ScheduledPayment.Status status,String failureCode,String currency){}
}
