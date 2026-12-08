package com.jvond.simubank.apis.users.domain.valueobjects;

import com.jvond.simubank.apis.users.domain.exceptions.InvalidUserDataException;

import java.util.Locale;
import java.util.regex.Pattern;

/**
 * <p><strong>en-US:</strong> Canonical application email identity; delivery verification is handled
 *     separately.</p>
 *
 * <p><strong>pt-BR:</strong> Identidade de e-mail canônica da aplicação; a verificação de entrega é tratada
 *     separadamente.</p>
 */
public record Email(String value) {

    private static final Pattern LOCAL_PART = Pattern.compile("[a-z0-9!#$%&'*+/=?^_`{|}~.-]+");
    private static final Pattern DOMAIN_LABEL = Pattern.compile("[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?");

    public Email {
        if (value == null) {
            throw new InvalidUserDataException("Email is required.");
        }
        value = value.strip().toLowerCase(Locale.ROOT);
        int separator = value.indexOf('@');
        if (value.length() > 254 || separator < 1 || separator > 64
                || separator != value.lastIndexOf('@') || separator == value.length() - 1) {
            throw new InvalidUserDataException("Email must be a valid address of at most 254 characters.");
        }
        String localPart = value.substring(0, separator);
        String domain = value.substring(separator + 1);
        if (!LOCAL_PART.matcher(localPart).matches() || localPart.startsWith(".")
                || localPart.endsWith(".") || localPart.contains("..") || !domain.contains(".")) {
            throw new InvalidUserDataException("Email must contain a valid local part and domain.");
        }
        for (String label : domain.split("\\.", -1)) {
            if (!DOMAIN_LABEL.matcher(label).matches()) {
                throw new InvalidUserDataException("Email domain labels must be valid.");
            }
        }
    }
}
