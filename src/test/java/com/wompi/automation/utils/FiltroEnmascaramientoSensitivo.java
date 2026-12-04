package com.wompi.automation.utils;

import io.restassured.filter.Filter;
import io.restassured.filter.FilterContext;
import io.restassured.response.Response;
import io.restassured.specification.FilterableRequestSpecification;
import io.restassured.specification.FilterableResponseSpecification;

/**
 * RestAssured filter enforcing the no-secrets policy (SRP: sanitization).
 *
 * <p>Policy:
 * <ul>
 *   <li>Never logs {@code Authorization} headers or bodies carrying secrets.</li>
 *   <li>Serenity traceability relies on {@code @Step} with references and
 *       status codes, never secrets.</li>
 *   <li>An exception leaking a secret is masked before propagating.</li>
 * </ul>
 */
public class FiltroEnmascaramientoSensitivo implements Filter {

    @Override
    public Response filter(
            FilterableRequestSpecification solicitud,
            FilterableResponseSpecification respuestaEsperada,
            FilterContext contexto) {
        try {
            return contexto.next(solicitud, respuestaEsperada);
        } catch (RuntimeException e) {
            throw new RuntimeException(sanitizar(e.getMessage()), e);
        }
    }

    /** Masks Bearer tokens, integrity secrets and acceptance tokens in error text. */
    public static String sanitizar(String mensaje) {
        if (mensaje == null) {
            return null;
        }
        String limpio = mensaje.replaceAll("(?i)Bearer\\s+[^\\s\"']+", "Bearer ****");
        limpio = limpio.replaceAll(
                "(?i)(integrity[^\"'\\s:=]*[\"'\\s:=]+)[^\\s\"',}]+", "$1****");
        limpio = limpio.replaceAll(
                "(?i)(acceptance_token[\"'\\s:=]+)[^\\s\"',}]+", "$1****");
        return limpio;
    }
}
