package com.wompi.automation.utils;

import io.restassured.response.Response;
import java.util.Map;

/**
 * HTTP client abstraction (DIP).
 *
 * <p>Screenplay tasks depend on this interface, never on RestAssured
 * directly, so the implementation can be swapped without touching tasks.
 */
public interface ClienteApi {

    Response get(String ruta, Map<String, String> cabeceras);

    Response post(String ruta, Map<String, String> cabeceras, Object cuerpo);
}
