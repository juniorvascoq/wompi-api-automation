package com.wompi.automation.questions;

import com.wompi.automation.models.ClavesMemoria;
import io.restassured.response.Response;
import net.serenitybdd.screenplay.Actor;
import net.serenitybdd.screenplay.Question;

/**
 * Permite comprobar cualquier dato que Wompi devolvió: identificador,
 * referencia, método de pago, etc.
 *
 * <p>Technical notes (SRP): generic JsonPath read over the last response;
 * null-tolerant so absent paths resolve to null instead of failing.
 */
public class CampoRespuesta implements Question<String> {

    private final String rutaJson;

    private CampoRespuesta(String rutaJson) {
        if (rutaJson == null || rutaJson.isBlank()) {
            throw new IllegalArgumentException("La ruta JSON es obligatoria");
        }
        this.rutaJson = rutaJson.trim();
    }

    public static CampoRespuesta elCampo(String rutaJson) {
        return new CampoRespuesta(rutaJson);
    }

    @Override
    public String answeredBy(Actor actor) {
        Response respuesta = actor.recall(ClavesMemoria.ULTIMA_RESPUESTA);
        if (respuesta == null) {
            throw new IllegalStateException("No hay respuesta en memoria del Actor");
        }
        try {
            Object valor = respuesta.jsonPath().get(rutaJson);
            return valor == null ? null : String.valueOf(valor);
        } catch (Exception e) {
            return null;
        }
    }
}
