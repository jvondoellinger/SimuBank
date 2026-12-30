package com.jvond.simubank.shared.accounts;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.Locale;

public final class EmailKey extends RecipientKey<String> {
	@JsonCreator
	public EmailKey(@JsonProperty("value") String input) {
		super(parse(required(input)));
	}

	private static String parse(String value) {
		if (!value.matches("[^@\\s]+@[^@\\s]+[.][^@\\s]+")) {
			throw new IllegalArgumentException("INVALID_RECIPIENT");
		}

		return value.toLowerCase(Locale.ROOT);
	}
}
