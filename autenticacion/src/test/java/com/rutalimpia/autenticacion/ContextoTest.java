package com.rutalimpia.autenticacion;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

// Verifica que el servicio arranca con un JWT_SECRET válido.
// Usa H2 en memoria en lugar de MySQL.
@SpringBootTest(properties = {
        "JWT_SECRET=secreto-de-prueba-de-al-menos-32-bytes!!",
        "spring.datasource.url=jdbc:h2:mem:autenticacion;MODE=MySQL",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.database-platform=org.hibernate.dialect.H2Dialect"
})
class ContextoTest {

    @Test
    void levantaElContexto() {
    }
}
