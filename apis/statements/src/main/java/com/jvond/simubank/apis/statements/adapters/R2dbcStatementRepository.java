package com.jvond.simubank.apis.statements.adapters;

import com.jvond.simubank.apis.statements.domain.StatementEntry;
import com.jvond.simubank.apis.statements.domain.ports.StatementRepository;
import org.springframework.r2dbc.core.DatabaseClient;
import org.springframework.stereotype.Component;
import reactor.core.publisher.*;
import java.time.*;
import java.util.UUID;

@Component
final class R2dbcStatementRepository implements StatementRepository {
    private final DatabaseClient db;
    R2dbcStatementRepository(DatabaseClient db){this.db=db;}
    @Override public Mono<Void> project(StatementEntry e){
        var query=db.sql("""
                INSERT INTO simubank.statement_entries(user_id,reference_id,category,method,actual_method,direction,amount,refunded_amount,status,description,version,created_at,updated_at)
                VALUES(:user,:id,:category,:method,:actual,:direction,:amount,:refunded,:status,:description,:version,:created,:updated)
                ON CONFLICT(user_id,reference_id,category) DO UPDATE SET actual_method=EXCLUDED.actual_method,status=EXCLUDED.status,
                    refunded_amount=EXCLUDED.refunded_amount,version=EXCLUDED.version,updated_at=EXCLUDED.updated_at
                WHERE statement_entries.version<EXCLUDED.version
                """).bind("user",e.userId()).bind("id",e.referenceId()).bind("category",e.category()).bind("method",e.method())
                .bind("direction",e.direction()).bind("amount",e.amount()).bind("refunded",e.refundedAmount()).bind("status",e.status())
                .bind("description",e.description()).bind("version",e.version()).bind("created",e.createdAt().atOffset(ZoneOffset.UTC)).bind("updated",e.updatedAt().atOffset(ZoneOffset.UTC));
        query=e.actualMethod()==null?query.bindNull("actual",String.class):query.bind("actual",e.actualMethod());
        return query.fetch().rowsUpdated().then(db.sql("""
                INSERT INTO simubank.statement_status_history(user_id,reference_id,category,version,status,refunded_amount,occurred_at)
                VALUES(:user,:reference,:category,:version,:status,:refunded,:occurred) ON CONFLICT DO NOTHING
                """).bind("user",e.userId()).bind("reference",e.referenceId()).bind("category",e.category()).bind("version",e.version())
                .bind("status",e.status()).bind("refunded",e.refundedAmount()).bind("occurred",e.updatedAt().atOffset(ZoneOffset.UTC)).fetch().rowsUpdated()).then();
    }
    @Override public Flux<StatementEntry> find(UUID userId,int limit,long offset){return db.sql("SELECT * FROM simubank.statement_entries WHERE user_id=:user ORDER BY created_at DESC,reference_id,category LIMIT :limit OFFSET :offset")
            .bind("user",userId).bind("limit",limit).bind("offset",offset).map((r,m)->new StatementEntry(r.get("user_id",UUID.class),r.get("reference_id",UUID.class),
                    r.get("category",String.class),r.get("method",String.class),r.get("actual_method",String.class),r.get("direction",String.class),r.get("amount",Long.class),
                    r.get("refunded_amount",Long.class),r.get("status",String.class),r.get("description",String.class),r.get("version",Long.class),
                    r.get("created_at",OffsetDateTime.class).toInstant(),r.get("updated_at",OffsetDateTime.class).toInstant())).all();}
    @Override public Mono<Long> count(UUID userId){return db.sql("SELECT count(*) AS total FROM simubank.statement_entries WHERE user_id=:user").bind("user",userId).map((r,m)->r.get("total",Long.class)).one();}
    @Override public Flux<Transition> history(UUID userId,UUID reference){return db.sql("SELECT * FROM simubank.statement_status_history WHERE user_id=:user AND reference_id=:reference ORDER BY category,version")
            .bind("user",userId).bind("reference",reference).map((r,m)->new Transition(r.get("category",String.class),r.get("version",Long.class),r.get("status",String.class),
                    r.get("refunded_amount",Long.class),r.get("occurred_at",OffsetDateTime.class).toInstant())).all();}
    @Override public Mono<Void> remove(UUID userId){return db.sql("DELETE FROM simubank.statement_entries WHERE user_id=:user").bind("user",userId).fetch().rowsUpdated().then();}
}
