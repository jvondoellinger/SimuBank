package com.jvond.simubank.shared.accounts;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.UUID;

public final class RandomKey extends RecipientKey<UUID> {
	@JsonCreator
	public RandomKey(@JsonProperty("value") String input) {
		super(parse(required(input)));
	}

	private static UUID parse(String value) {
		if (!value.matches("(?i)[0-9a-f]{8}-(?:[0-9a-f]{4}-){3}[0-9a-f]{12}")) {
			throw new IllegalArgumentException("INVALID_RECIPIENT");
		}

		return UUID.fromString(value);
	}
}
