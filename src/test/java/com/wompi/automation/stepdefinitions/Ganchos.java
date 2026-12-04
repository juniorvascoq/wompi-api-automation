package com.wompi.automation.stepdefinitions;

import com.wompi.automation.utils.ConfiguracionEntorno;
import io.cucumber.java.Before;
import io.cucumber.java.Scenario;
import org.opentest4j.TestAbortedException;

/**
 * Sin credenciales (.env ausente) los escenarios se omiten en lugar de
 * fallar, para no ensuciar el reporte cuando solo se quiere compilar.
 *
 * <p>Technical notes (SRP): environment precondition only. Runs first
 * ({@code order = 0}) and aborts via {@code TestAbortedException}, which
 * JUnit reports as skipped rather than failed.
 */
public class Ganchos {

    @Before(order = 0)
    public void verificarCredenciales(Scenario escenario) {
        if (!ConfiguracionEntorno.instancia().tieneCredencialesParaIntegracion()) {
            throw new TestAbortedException(
                    "Sin credenciales Wompi (.env ausente o incompleto). "
                            + "Copie .env.example a .env y configure WOMPI_BASE_URL, "
                            + "WOMPI_PUBLIC_KEY, WOMPI_PRIVATE_KEY y WOMPI_INTEGRITY_KEY "
                            + "para ejecutar integración. Escenario omitido: "
                            + (escenario == null ? "?" : escenario.getName()));
        }
    }
}
