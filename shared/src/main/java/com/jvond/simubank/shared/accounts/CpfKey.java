package com.jvond.simubank.shared.accounts;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonProperty;

public final class CpfKey extends RecipientKey<String> {
	@JsonCreator
	public CpfKey(@JsonProperty("value") String input) {
		super(parse(required(input)));
	}

	private static String parse(String value) {
		if (!value.matches("(?:[0-9]{11}|[0-9]{3}[.][0-9]{3}[.][0-9]{3}-[0-9]{2})")) {
			throw new IllegalArgumentException("INVALID_RECIPIENT");
		}

		return value.replaceAll("[.-]", "");
	}
}
