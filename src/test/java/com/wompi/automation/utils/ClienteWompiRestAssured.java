package com.wompi.automation.utils;

import static io.restassured.RestAssured.given;

import io.restassured.http.ContentType;
import io.restassured.response.Response;
import java.util.Map;
import java.util.Objects;

/**
 * RestAssured implementation of {@link ClienteApi}.
 *
 * <p>Centralizes base URL, JSON handling and the masking filter. Depends on
 * the {@link ProveedorConfiguracion} abstraction (DIP), never on concrete
 * variables.
 */
public class ClienteWompiRestAssured implements ClienteApi {

    private final ProveedorConfiguracion configuracion;
    private final String baseUrlNormalizada;

    public ClienteWompiRestAssured(ProveedorConfiguracion configuracion) {
        this.configuracion = Objects.requireNonNull(configuracion, "La configuración no puede ser nula");
        this.baseUrlNormalizada = sinBarraFinal(configuracion.baseUrl());
    }

    @Override
    public Response get(String ruta, Map<String, String> cabeceras) {
        return given()
                .filter(new FiltroEnmascaramientoSensitivo())
                .baseUri(baseUrlNormalizada)
                .headers(cabeceras == null ? Map.of() : cabeceras)
                .accept(ContentType.JSON)
                .when()
                .get(rutaNormalizada(ruta))
                .then()
                .extract()
                .response();
    }

    @Override
    public Response post(String ruta, Map<String, String> cabeceras, Object cuerpo) {
        return given()
                .filter(new FiltroEnmascaramientoSensitivo())
                .baseUri(baseUrlNormalizada)
                .headers(cabeceras == null ? Map.of() : cabeceras)
                .contentType(ContentType.JSON)
                .accept(ContentType.JSON)
                .body(cuerpo == null ? Map.of() : cuerpo)
                .when()
                .post(rutaNormalizada(ruta))
                .then()
                .extract()
                .response();
    }

    /** Strips trailing slashes so base URL and route always join cleanly. */
    private static String sinBarraFinal(String baseUrl) {
        if (baseUrl == null) {
            throw new IllegalArgumentException("La base URL no puede ser nula");
        }
        String normal = baseUrl.trim();
        while (normal.endsWith("/")) {
            normal = normal.substring(0, normal.length() - 1);
        }
        return normal;
    }

    /** Guarantees a leading slash on every route. */
    private static String rutaNormalizada(String ruta) {
        if (ruta == null || ruta.isBlank()) {
            return "/";
        }
        return ruta.startsWith("/") ? ruta : "/" + ruta;
    }
}
