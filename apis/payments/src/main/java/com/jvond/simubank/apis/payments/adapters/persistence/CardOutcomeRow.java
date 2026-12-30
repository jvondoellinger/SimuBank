package com.jvond.simubank.apis.payments.adapters.persistence;

import java.util.UUID;
import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Table;

@Table(name = "card_roulette", schema = "simubank")
record CardOutcomeRow(@Id UUID userId, Boolean nextSuccess) {

    @Override
    public String toString() {
        return "CardOutcomeRow[redacted]";
    }
}
