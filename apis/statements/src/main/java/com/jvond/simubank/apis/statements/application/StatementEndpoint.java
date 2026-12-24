package com.jvond.simubank.apis.statements.application;

import com.jvond.simubank.apis.statements.domain.StatementEntry;
import com.jvond.simubank.shared.identity.CurrentActor;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import reactor.core.publisher.Mono;
import java.time.Instant;
import java.util.*;

@RestController
@RequestMapping("/api/statements")
final class StatementEndpoint {
    private final StatementService statements;
    private final CurrentActor actors;
    StatementEndpoint(StatementService statements,CurrentActor actors){this.statements=statements;this.actors=actors;}
    @GetMapping Mono<ResponseEntity<PageResponse>> get(@RequestParam(defaultValue="0") int page,@RequestParam(defaultValue="20") int size){
        return actors.current().flatMap(actor->statements.list(actor.userId(),page,size)).map(result->ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(new PageResponse(result.items().stream().map(this::response).toList(),result.page(),result.size(),result.total())));
    }
    @GetMapping("/{reference}/history") Mono<ResponseEntity<List<com.jvond.simubank.apis.statements.domain.ports.StatementRepository.Transition>>> history(@PathVariable UUID reference){
        return actors.current().flatMap(actor->statements.history(actor.userId(),reference)).map(items->items.isEmpty()?ResponseEntity.notFound().build():ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(items));
    }
    @ExceptionHandler(IllegalArgumentException.class) ResponseEntity<Map<String,String>> invalid(){return ResponseEntity.badRequest().body(Map.of("code","INVALID_STATEMENT_PAGE"));}
    private EntryResponse response(StatementEntry e){return new EntryResponse(e.referenceId(),e.category(),e.method(),e.actualMethod(),e.direction(),e.amount(),e.refundedAmount(),e.status(),e.description(),e.createdAt(),e.updatedAt(),"BRL");}
    record EntryResponse(UUID referenceId,String category,String method,String actualMethod,String direction,long amount,long refundedAmount,String status,String description,Instant createdAt,Instant updatedAt,String currency){}
    record PageResponse(List<EntryResponse> items,int page,int size,long total){}
}
