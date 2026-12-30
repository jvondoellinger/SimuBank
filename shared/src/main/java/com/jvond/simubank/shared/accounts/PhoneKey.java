package com.jvond.simubank.shared.accounts;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonProperty;

public final class PhoneKey extends RecipientKey<String> {
	@JsonCreator
	public PhoneKey(@JsonProperty("value") String input) {
		super(parse(required(input)));
	}

	private static String parse(String value) {
		if (!value.matches("(?:009[0-9]{8}|[(]00[)] 9[0-9]{4}-[0-9]{4})")) {
			throw new IllegalArgumentException("INVALID_RECIPIENT");
		}

		return value.replaceAll("[() -]", "");
	}
}
