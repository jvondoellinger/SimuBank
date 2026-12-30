package com.jvond.simubank.shared.adapters.email.sendpulse;

import com.jvond.simubank.shared.email.EmailMessage;
import java.net.URI;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class EmailContentTest {
    @Test
    void escapesTextAndAttributeValuesOnlyWhenRenderingHtml() {
        String text = "Plano <mensal> & 'anual' \"2027\"";
        URI url = URI.create("https://example.invalid/verify?id=1&code=12345678");
        EmailMessage message = new EmailMessage("owner@example.invalid", text, text, null, text, url);
        String html = EmailContent.html(message);
        String encoded = "Plano &lt;mensal&gt; &amp; &#39;anual&#39; &quot;2027&quot;";
        assertTrue(html.contains("<h1>" + encoded + "</h1>"));
        assertTrue(html.contains("<p>" + encoded + "</p>"));
        assertTrue(html.contains("href=\"https://example.invalid/verify?id=1&amp;code=12345678\">" + encoded + "</a>"));
        assertTrue(EmailContent.text(message).contains(text));
    }
}
