package com.jvond.simubank.apis.clients.adapters.persistence.r2dbc;

import java.time.LocalDate;
import java.util.UUID;
import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Table;

@Table(name = "clients", schema = "simubank")
record ClientRow(
	@Id UUID id,
	UUID userId,
	String cpf,
	String fullName,
	LocalDate birthDate,
	UUID addressId
) {

	@Override
	public String toString() {
		return "ClientRow[redacted]";
	}
}
