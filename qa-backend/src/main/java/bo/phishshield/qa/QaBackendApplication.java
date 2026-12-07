package bo.phishshield.qa;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * PhishShield TQA: centro de pruebas que prueba PhishShield desde afuera,
 * solo por HTTP (Rest Assured contra su API y Playwright contra su frontend).
 * Tiene su propia base (phishshield_tqa) y su propio login.
 */
@SpringBootApplication
public class QaBackendApplication {

    public static void main(String[] args) {
        SpringApplication.run(QaBackendApplication.class, args);
    }
}
