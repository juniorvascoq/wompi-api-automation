package com.wompi.automation.questions;

import com.wompi.automation.models.ClavesMemoria;
import io.restassured.response.Response;
import net.serenitybdd.screenplay.Actor;
import net.serenitybdd.screenplay.Question;

/**
 * Dice en qué estado quedó el pago: en trámite (siempre al inicio), aprobada,
 * declinada o error. El resultado nunca es inmediato, por eso se consulta.
 *
 * <p>Technical notes (SRP): reads a single JsonPath ({@code data.status});
 * null-tolerant so non-JSON bodies resolve to null instead of failing.
 */
public class EstadoTransaccion implements Question<String> {

    public static EstadoTransaccion deLaTransaccion() {
        return new EstadoTransaccion();
    }

    @Override
    public String answeredBy(Actor actor) {
        Response respuesta = actor.recall(ClavesMemoria.ULTIMA_RESPUESTA);
        if (respuesta == null) {
            throw new IllegalStateException("No hay respuesta en memoria del Actor");
        }
        try {
            return respuesta.jsonPath().getString("data.status");
        } catch (Exception e) {
            return null;
        }
    }
}
