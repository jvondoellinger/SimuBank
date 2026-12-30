package com.jvond.simubank.shared.accounts;

import com.fasterxml.jackson.annotation.JsonSubTypes;
import com.fasterxml.jackson.annotation.JsonTypeInfo;

@JsonTypeInfo(use = JsonTypeInfo.Id.NAME, property = "type")
@JsonSubTypes(
	{
			@JsonSubTypes.Type(value = CpfKey.class, name = "CPF"),
			@JsonSubTypes.Type(value = EmailKey.class, name = "EMAIL"),
			@JsonSubTypes.Type(value = PhoneKey.class, name = "PHONE"),
			@JsonSubTypes.Type(value = RandomKey.class, name = "RANDOM")
	}
)
public abstract sealed class RecipientKey<T> permits CpfKey, EmailKey, PhoneKey, RandomKey {
	private final T value;

	protected RecipientKey(T value) {
		this.value = value;
	}

	protected static String required(String input) {
		if (input == null || input.isBlank() || input.length() > 254) {
			throw new IllegalArgumentException("INVALID_RECIPIENT");
		}

		return input.strip();
	}

	public final T value() {
		return value;
	}

	@Override
	public final boolean equals(Object other) {
		return other instanceof RecipientKey<?> key && getClass() == key.getClass() && value.equals(key.value);
	}

	@Override
	public final int hashCode() {
		return value.hashCode();
	}

	@Override
	public final String toString() {
		return "RecipientKey[redacted]";
	}
}
