package com.wompi.automation.questions;

import com.wompi.automation.models.ClavesMemoria;
import io.restassured.response.Response;
import net.serenitybdd.screenplay.Actor;
import net.serenitybdd.screenplay.Question;

/**
 * Dice si Wompi aceptó o rechazó la solicitud: 201 pago creado, 200 pago
 * consultado, 400/422 rechazo por validación, 404 no existe.
 *
 * <p>Technical notes (SRP): reads the remembered status code, falling back
 * to the last response when the code was not stored.
 */
public class CodigoEstado implements Question<Integer> {

    public static CodigoEstado http() {
        return new CodigoEstado();
    }

    @Override
    public Integer answeredBy(Actor actor) {
        Object recordado = actor.recall(ClavesMemoria.CODIGO_ESTADO);
        if (recordado instanceof Number numero) {
            return numero.intValue();
        }
        Response respuesta = actor.recall(ClavesMemoria.ULTIMA_RESPUESTA);
        if (respuesta == null) {
            throw new IllegalStateException("No hay respuesta en memoria del Actor");
        }
        return respuesta.getStatusCode();
    }
}
