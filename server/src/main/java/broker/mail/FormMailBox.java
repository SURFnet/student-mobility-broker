package broker.mail;

import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;
import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.util.StringUtils;

public class FormMailBox {

    private static final Log LOG = LogFactory.getLog(FormMailBox.class);

    private final JavaMailSender mailSender;
    private final String emailFrom;

    public FormMailBox(JavaMailSender mailSender, String emailFrom) {
        this.mailSender = mailSender;
        this.emailFrom = emailFrom;
    }

    public void sendCustomAgreementMail(String to, String referentienummer, String studentNaam, String moduleNaam, byte[] pdf) {
        if (!StringUtils.hasText(to)) {
            LOG.warn("No student email known for custom agreement " + referentienummer + ", not mailing the leerovereenkomst");
            return;
        }
        try {
            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, true, "UTF-8");
            helper.setFrom(emailFrom);
            helper.setTo(to);
            helper.setSubject("Je leerovereenkomst - " + referentienummer);
            helper.setText(String.format(
                    "Beste %s,%n%nIn de bijlage vind je de leerovereenkomst voor %s.%n%nMet vriendelijke groet,%nSURF EduXchange",
                    StringUtils.hasText(studentNaam) ? studentNaam : "student",
                    StringUtils.hasText(moduleNaam) ? moduleNaam : "je uitwisseling"));
            helper.addAttachment(String.format("leerovereenkomst-%s.pdf", referentienummer),
                    new ByteArrayResource(pdf), "application/pdf");
            mailSender.send(message);
        } catch (MessagingException e) {
            LOG.error("Could not mail the leerovereenkomst for custom agreement " + referentienummer, e);
        }
    }

}
