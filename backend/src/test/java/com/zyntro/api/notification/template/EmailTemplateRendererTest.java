package com.zyntro.api.notification.template;

import com.zyntro.api.notification.domain.EmailMessage;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class EmailTemplateRendererTest {

    private final EmailTemplateRenderer renderer = new EmailTemplateRenderer();

    @Test
    void rendersEmailVerificationWithEscapedContent() {
        EmailMessage msg = renderer.renderEmailVerification(
                "user@zyntro.com",
                "<script>Ahmed</script>",
                "http://localhost:3000/verify-email?token=abc123",
                30
        );

        assertThat(msg.to()).isEqualTo("user@zyntro.com");
        assertThat(msg.subject()).contains("ZYNTRO");
        assertThat(msg.htmlBody()).contains("&lt;script&gt;Ahmed&lt;/script&gt;");
        assertThat(msg.htmlBody()).doesNotContain("<script>Ahmed</script>");
        assertThat(msg.htmlBody()).contains("http://localhost:3000/verify-email?token=abc123");
        assertThat(msg.plainTextBody()).contains("30 minutes");
    }

    @Test
    void rendersPasswordReset() {
        EmailMessage reset = renderer.renderPasswordReset(
                "user@zyntro.com", "Sara", "http://localhost:3000/reset-password?token=xyz", 30
        );
        assertThat(reset.subject()).contains("Reset");
        assertThat(reset.htmlBody()).contains("http://localhost:3000/reset-password?token=xyz");
    }
}
