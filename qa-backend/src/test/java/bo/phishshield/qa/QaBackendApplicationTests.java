package bo.phishshield.qa;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

/**
 * Levanta el contexto completo. Necesita la base phishshield_tqa y la
 * variable QA_DB_PASSWORD; por eso la CI corre solo *Test (sin esta).
 */
@SpringBootTest
class QaBackendApplicationTests {

    @Test
    void contextLoads() {
    }
}
