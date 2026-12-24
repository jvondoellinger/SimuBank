package com.jvond.simubank.apis.accounts.adapters;

import com.jvond.simubank.apis.accounts.domain.aggregates.ScheduledPayment;
import com.jvond.simubank.apis.accounts.domain.ports.ScheduledPaymentRepository;
import io.r2dbc.spi.Row;
import org.springframework.r2dbc.core.DatabaseClient;
import org.springframework.stereotype.Component;
import reactor.core.publisher.*;
import java.time.*;
import java.util.UUID;

@Component
final class R2dbcScheduledPaymentRepository implements ScheduledPaymentRepository {
    private final DatabaseClient db;
    R2dbcScheduledPaymentRepository(DatabaseClient db){this.db=db;}
    @Override public Mono<Boolean> insert(ScheduledPayment p){
        var q=db.sql("""
                INSERT INTO simubank.scheduled_payments(id,user_id,method,destination_account,amount,description,due_at,status)
                VALUES(:id,:user,:method,:destination,:amount,:description,:due,:status) ON CONFLICT(id) DO NOTHING
                """).bind("id",p.id()).bind("user",p.userId()).bind("method",p.method().name()).bind("amount",p.amount()).bind("description",p.description())
                .bind("due",p.dueAt().atOffset(ZoneOffset.UTC)).bind("status",p.status().name());
        q=p.destinationAccount()==null?q.bindNull("destination",UUID.class):q.bind("destination",p.destinationAccount());
        return q.fetch().rowsUpdated().map(count->count==1L);
    }
    @Override public Mono<ScheduledPayment> get(UUID userId,UUID id){return db.sql("SELECT * FROM simubank.scheduled_payments WHERE user_id=:user AND id=:id").bind("user",userId).bind("id",id).map((r,m)->payment(r)).one();}
    @Override public Flux<ScheduledPayment> list(UUID userId,int limit,long offset){return db.sql("SELECT * FROM simubank.scheduled_payments WHERE user_id=:user ORDER BY created_at DESC,id LIMIT :limit OFFSET :offset")
            .bind("user",userId).bind("limit",limit).bind("offset",offset).map((r,m)->payment(r)).all();}
    @Override public Flux<UUID> findDue(int limit){return db.sql("SELECT id FROM simubank.scheduled_payments WHERE status='SCHEDULED' AND due_at<=now() ORDER BY due_at,id LIMIT :limit")
            .bind("limit",limit).map((r,m)->r.get("id",UUID.class)).all();}
    @Override public Mono<ScheduledPayment> claimDue(UUID id){return db.sql("""
            WITH candidate AS (SELECT id FROM simubank.scheduled_payments WHERE id=:id AND status='SCHEDULED' AND due_at<=now() FOR UPDATE SKIP LOCKED)
            UPDATE simubank.scheduled_payments p SET status='DISPATCHED',updated_at=now() FROM candidate c WHERE p.id=c.id RETURNING p.*
            """).bind("id",id).map((r,m)->payment(r)).one();}
    @Override public Mono<Boolean> cancel(UUID userId,UUID id){return db.sql("UPDATE simubank.scheduled_payments SET status='CANCELED',updated_at=now() WHERE user_id=:user AND id=:id AND status='SCHEDULED'")
            .bind("user",userId).bind("id",id).fetch().rowsUpdated().map(count->count==1L);}
    @Override public Mono<Void> complete(UUID userId,UUID id,ScheduledPayment.Status status,String failureCode,long version){
        var q=db.sql("""
                UPDATE simubank.scheduled_payments SET status=:status,failure_code=:failure,payment_version=:version,updated_at=now()
                WHERE user_id=:user AND id=:id AND status NOT IN ('CANCELED','SCHEDULED','COMPLETED','FAILED') AND payment_version<:version
                """).bind("user",userId).bind("id",id).bind("status",status.name()).bind("version",version);
        q=failureCode==null?q.bindNull("failure",String.class):q.bind("failure",failureCode);
        return q.fetch().rowsUpdated().then();
    }
    @Override public Mono<Void> deleteByUser(UUID userId){return db.sql("DELETE FROM simubank.scheduled_payments WHERE user_id=:user OR destination_account IN (SELECT id FROM simubank.bank_accounts WHERE user_id=:user)").bind("user",userId).fetch().rowsUpdated().then();}
    private ScheduledPayment payment(Row r){return new ScheduledPayment(r.get("id",UUID.class),r.get("user_id",UUID.class),ScheduledPayment.Method.valueOf(r.get("method",String.class)),
            r.get("destination_account",UUID.class),r.get("amount",Long.class),r.get("description",String.class),r.get("due_at",OffsetDateTime.class).toInstant(),
            ScheduledPayment.Status.valueOf(r.get("status",String.class)),r.get("failure_code",String.class),r.get("payment_version",Long.class));}
}
