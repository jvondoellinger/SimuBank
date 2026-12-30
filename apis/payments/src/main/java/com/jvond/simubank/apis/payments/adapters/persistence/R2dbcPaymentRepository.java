package com.jvond.simubank.apis.payments.adapters.persistence;

import com.jvond.simubank.apis.payments.domain.aggregates.Payment;
import com.jvond.simubank.apis.payments.domain.ports.PaymentRepository;
import com.jvond.simubank.apis.payments.domain.valueobjects.PixCharge;
import io.r2dbc.spi.Row;
import org.springframework.r2dbc.core.DatabaseClient;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;
import java.time.*;
import java.util.UUID;

@Component
final class R2dbcPaymentRepository implements PaymentRepository {
    private final DatabaseClient db;
    R2dbcPaymentRepository(DatabaseClient db){this.db=db;}
    @Override public Mono<Boolean> insert(Payment p){
        var insert = db.sql("""
                INSERT INTO simubank.payments(id,user_id,method,direction,amount,description,status,created_at,updated_at,peer_pix,sender_id)
                VALUES(:id,:user,:method,:direction,:amount,:description,:status,:now,:now,:peer,:sender) ON CONFLICT(id) DO NOTHING
                """).bind("id",p.id()).bind("user",p.userId()).bind("method",p.method().name()).bind("direction",p.direction().name())
                .bind("amount",p.amount()).bind("description",p.description()).bind("status",p.status().name()).bind("now",offset(p.createdAt()))
                .bind("peer", p.pix() != null);
        insert = p.pix() == null || p.pix().senderId() == null
                ? insert.bindNull("sender", UUID.class) : insert.bind("sender", p.pix().senderId());
        return insert.fetch().rowsUpdated().map(count -> count == 1L);
    }
    @Override public Mono<Payment> get(UUID id){return db.sql("SELECT * FROM simubank.payments WHERE id=:id").bind("id",id).map((r,m)->payment(r)).one();}
    @Override public Mono<Payment> lock(UUID id){return db.sql("SELECT * FROM simubank.payments WHERE id=:id FOR UPDATE").bind("id",id).map((r,m)->payment(r)).one();}
    @Override public Mono<Payment> lockByIntent(String intent){return db.sql("SELECT * FROM simubank.payments WHERE intent_id=:intent FOR UPDATE").bind("intent",intent).map((r,m)->payment(r)).one();}
    @Override public Mono<Boolean> selectCardOutcome(UUID userId,boolean randomized){
        return db.sql("INSERT INTO simubank.card_roulette(user_id) VALUES(:user) ON CONFLICT DO NOTHING").bind("user",userId).fetch().rowsUpdated()
                .then(db.sql("SELECT next_success FROM simubank.card_roulette WHERE user_id=:user FOR UPDATE").bind("user",userId)
                        .map((r,m)->java.util.Optional.ofNullable(r.get("next_success",Boolean.class))).one())
                .flatMap(next->{boolean selected=next.orElse(randomized);var update=db.sql("UPDATE simubank.card_roulette SET next_success=:next WHERE user_id=:user").bind("user",userId);
                    update=next.isPresent()?update.bindNull("next",Boolean.class):update.bind("next",!selected);
                    return update.fetch().rowsUpdated().thenReturn(selected);});
    }
    @Override public Mono<Payment> storeCardOutcome(UUID id,boolean expected){return db.sql("UPDATE simubank.payments SET expected_success=:expected WHERE id=:id RETURNING *")
            .bind("id",id).bind("expected",expected).map((r,m)->payment(r)).one();}
    @Override public Mono<Claim> claim(Duration lease){
        UUID token=UUID.randomUUID();
        return db.sql("""
                WITH candidate AS (SELECT id FROM simubank.payments WHERE status IN ('PENDING','REFUND_PENDING')
                    AND retry_at<=now() AND (lease_until IS NULL OR lease_until<=now()) ORDER BY retry_at,id LIMIT 1 FOR UPDATE SKIP LOCKED)
                UPDATE simubank.payments p SET lease_token=:token,lease_until=:lease,attempts=attempts+1 FROM candidate c WHERE p.id=c.id RETURNING p.*
                """).bind("token",token).bind("lease",offset(Instant.now().plus(lease))).map((r,m)->new Claim(payment(r),token,r.get("attempts",Integer.class))).one();
    }
    @Override public Mono<Payment> update(Payment p,Payment.Status status,String actualMethod,String intent,String session,String action,long refunded){
        var update=db.sql("""
                UPDATE simubank.payments SET status=:status,
                    pix_code=CASE WHEN :status='REQUIRES_ACTION' THEN pix_code END,
                    pix_image=CASE WHEN :status='REQUIRES_ACTION' THEN pix_image END,
                    actual_method=:actual,intent_id=:intent,session_id=:session,action_url=:action,
                    refunded_amount=:refunded,updated_at=now(),version=version+1,lease_token=NULL,lease_until=NULL,retry_at=now(),
                    attempts=CASE WHEN status<>:status THEN 0 ELSE attempts END
                WHERE id=:id AND version=:version RETURNING *
                """).bind("status",status.name()).bind("refunded",refunded).bind("id",p.id()).bind("version",p.version());
        return nullable(nullable(nullable(nullable(update,"actual",actualMethod),"intent",intent),"session",session),"action",action)
                .map((r,m)->payment(r)).one().switchIfEmpty(Mono.error(new IllegalStateException("PAYMENT_VERSION_CONFLICT")));
    }
    @Override public Mono<Void> retry(Claim claim,Duration delay){return db.sql("""
            UPDATE simubank.payments SET lease_token=NULL,lease_until=NULL,retry_at=:retry WHERE id=:id AND lease_token=:token
            """).bind("retry",offset(Instant.now().plus(delay))).bind("id",claim.payment().id()).bind("token",claim.token()).fetch().rowsUpdated().then();}
    @Override public Mono<Boolean> registerEvent(String event,UUID payment){return db.sql("INSERT INTO simubank.stripe_events(event_id,payment_id) VALUES(:event,:payment) ON CONFLICT DO NOTHING")
            .bind("event",event).bind("payment",payment).fetch().rowsUpdated().map(count->count==1L);}
    @Override public reactor.core.publisher.Flux<Payment> findUnfinishedByUser(UUID userId){
        return db.sql("SELECT * FROM simubank.payments WHERE user_id=:user AND status IN ('PENDING','REQUIRES_ACTION','PROCESSING','REVIEW_REQUIRED') AND (intent_id IS NOT NULL OR session_id IS NOT NULL)")
                .bind("user",userId).map((r,m)->payment(r)).all();
    }
    @Override public Mono<Void> deleteByUser(UUID userId){return db.sql("UPDATE simubank.payments SET sender_id=NULL WHERE sender_id=:user")
            .bind("user",userId).fetch().rowsUpdated()
            .then(db.sql("DELETE FROM simubank.payments WHERE user_id=:user").bind("user",userId).fetch().rowsUpdated())
            .then(db.sql("DELETE FROM simubank.card_roulette WHERE user_id=:user").bind("user",userId).fetch().rowsUpdated()).then();}
    private DatabaseClient.GenericExecuteSpec nullable(DatabaseClient.GenericExecuteSpec spec,String name,String value){return value==null?spec.bindNull(name,String.class):spec.bind(name,value);}
    private static OffsetDateTime offset(Instant time){return time.atOffset(ZoneOffset.UTC);}
    private Payment payment(Row r){return new Payment(r.get("id",UUID.class),r.get("user_id",UUID.class),Payment.Method.valueOf(r.get("method",String.class)),
            Payment.Direction.valueOf(r.get("direction",String.class)),r.get("amount",Long.class),r.get("description",String.class),Payment.Status.valueOf(r.get("status",String.class)),
            r.get("expected_success",Boolean.class),r.get("actual_method",String.class),r.get("intent_id",String.class),r.get("session_id",String.class),r.get("action_url",String.class),
            r.get("refunded_amount",Long.class),r.get("version",Long.class),r.get("created_at",OffsetDateTime.class).toInstant(),r.get("updated_at",OffsetDateTime.class).toInstant(), pix(r));}

    private PixCharge pix(Row row) {
        if (!Boolean.TRUE.equals(row.get("peer_pix", Boolean.class))) return null;
        OffsetDateTime expiry = row.get("pix_expires_at", OffsetDateTime.class);
        return new PixCharge(row.get("sender_id", UUID.class), row.get("pix_code", String.class),
                row.get("pix_image", String.class), expiry == null ? null : expiry.toInstant());
    }

    @Override public Mono<Void> storeInstructions(UUID id, PixCharge pix) {
        return db.sql("""
                UPDATE simubank.payments SET pix_code=:code, pix_image=:image, pix_expires_at=:expiry
                WHERE id=:id AND peer_pix AND status='PENDING'
                """).bind("id", id).bind("code", pix.copyPaste()).bind("image", pix.qrCodeUrl())
                .bind("expiry", offset(pix.expiresAt())).fetch().rowsUpdated().then();
    }

    @Override public reactor.core.publisher.Flux<UUID> expiredPix(int limit) {
        return db.sql("""
                SELECT id FROM simubank.payments WHERE peer_pix AND status IN ('REQUIRES_ACTION','PROCESSING')
                AND pix_expires_at <= now() ORDER BY pix_expires_at LIMIT :size
                """).bind("size", limit).map((row, metadata) -> row.get("id", UUID.class)).all();
    }
}
