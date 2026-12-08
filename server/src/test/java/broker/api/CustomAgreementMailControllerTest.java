package broker.api;

import broker.AbstractIntegrationTest;
import com.icegreen.greenmail.junit5.GreenMailExtension;
import com.icegreen.greenmail.util.GreenMailUtil;
import com.icegreen.greenmail.util.ServerSetup;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.springframework.http.HttpStatus;

import javax.mail.Message;
import javax.mail.internet.MimeMessage;

import static io.restassured.RestAssured.given;
import static org.awaitility.Awaitility.await;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/*
 * Covers BrokerController.customAgreementMail - generiek posts the generated leerovereenkomst PDF here
 * instead of mailing it itself, since this deployment has the real SMTP relay (see FormMailBox).
 */
public class CustomAgreementMailControllerTest extends AbstractIntegrationTest {

    @RegisterExtension
    static GreenMailExtension greenMail = new GreenMailExtension(new ServerSetup(1025, null, ServerSetup.PROTOCOL_SMTP));

    @Test
    void mailsTheCustomAgreementWithThePdfAttached() throws Exception {
        byte[] pdf = "%PDF-1.4 fake pdf content".getBytes();

        given()
                .when()
                .auth().preemptive().basic("intekenontvanger", "secret")
                .multiPart("pdf", "leerovereenkomst.pdf", pdf, "application/pdf")
                .multiPart("to", "maartje.van.damme@example.com")
                .multiPart("referentienummer", "241457-369644-143491")
                .multiPart("studentNaam", "Maartje van Damme")
                .multiPart("moduleNaam", "Advanced Business Creation")
                .post("/api/broker/custom-agreement-mail")
                .then()
                .statusCode(HttpStatus.OK.value());

        MimeMessage mimeMessage = mailMessage();
        assertEquals("maartje.van.damme@example.com", mimeMessage.getRecipients(Message.RecipientType.TO)[0].toString());
        assertTrue(mimeMessage.getSubject().contains("241457-369644-143491"));

        String body = GreenMailUtil.getBody(mimeMessage);
        assertTrue(body.contains("Maartje van Damme"));
        assertTrue(body.contains("Advanced Business Creation"));

        //Parsing the attachment part via MimeMessage.getContent() hits a javax.mail/jakarta.mail
        //(Angus Mail) DataContentHandler mismatch on this classpath - inspect the raw MIME source instead
        String rawMessage = GreenMailUtil.getWholeMessage(mimeMessage);
        assertTrue(rawMessage.contains("leerovereenkomst-241457-369644-143491.pdf"));
        assertTrue(rawMessage.contains("application/pdf"));
    }

    @Test
    void doesNotMailWhenToIsBlank() {
        given()
                .when()
                .auth().preemptive().basic("intekenontvanger", "secret")
                .multiPart("pdf", "leerovereenkomst.pdf", "%PDF-1.4".getBytes(), "application/pdf")
                .multiPart("to", "")
                .multiPart("referentienummer", "241457-369644-143491")
                .post("/api/broker/custom-agreement-mail")
                .then()
                .statusCode(HttpStatus.OK.value());

        assertEquals(0, greenMail.getReceivedMessages().length);
    }

    @Test
    void rejectsRequestsWithoutValidCredentials() {
        given()
                .when()
                .multiPart("pdf", "leerovereenkomst.pdf", "%PDF-1.4".getBytes(), "application/pdf")
                .multiPart("to", "maartje.van.damme@example.com")
                .multiPart("referentienummer", "241457-369644-143491")
                .post("/api/broker/custom-agreement-mail")
                .then()
                .statusCode(HttpStatus.UNAUTHORIZED.value());

        given()
                .when()
                .auth().preemptive().basic("intekenontvanger", "wrong-password")
                .multiPart("pdf", "leerovereenkomst.pdf", "%PDF-1.4".getBytes(), "application/pdf")
                .multiPart("to", "maartje.van.damme@example.com")
                .multiPart("referentienummer", "241457-369644-143491")
                .post("/api/broker/custom-agreement-mail")
                .then()
                .statusCode(HttpStatus.UNAUTHORIZED.value());

        assertEquals(0, greenMail.getReceivedMessages().length);
    }

    private MimeMessage mailMessage() {
        await().until(() -> greenMail.getReceivedMessages().length != 0);
        return greenMail.getReceivedMessages()[0];
    }

}
