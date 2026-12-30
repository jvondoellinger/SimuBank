package com.jvond.simubank.shared.adapters.email.sendpulse;

import com.jvond.simubank.shared.email.EmailMessage;

final class EmailContent {
    private EmailContent() {
    }

    static String text(EmailMessage message) {
        String text = message.body();
        if (message.actionUrl() != null) {
            text += "\n\n" + message.actionText() + ": " + message.actionUrl();
        }
        if (message.applicationUrl() != null) {
            text += "\n\n" + message.applicationUrl();
        }
        return text;
    }

    static String html(EmailMessage message) {
        String html = "<!doctype html><html lang=\"en-US\"><body><h1>" + escape(message.subject()) + "</h1><p>"
            + escape(message.body()).replace("\n", "<br>") + "</p>";
        if (message.actionUrl() != null) {
            html += "<p><a href=\"" + escape(message.actionUrl().toString()) + "\">" + escape(message.actionText())
                + "</a></p>";
        }
        if (message.applicationUrl() != null) {
            html += "<p><a href=\"" + escape(message.applicationUrl().toString()) + "\">Application</a></p>";
        }
        return html + "</body></html>";
    }

    private static String escape(String value) {
        return value.replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")
            .replace("'", "&#39;");
    }
}
