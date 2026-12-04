package com.wompi.automation.questions;

import com.wompi.automation.models.ClavesMemoria;
import io.restassured.response.Response;
import net.serenitybdd.screenplay.Actor;
import net.serenitybdd.screenplay.Question;

/**
 * Explica con las palabras de Wompi por qué se rechazó el pago, para que el
 * escenario alterno demuestre un rechazo de negocio y no un error técnico.
 *
 * <p>Technical notes (SRP): first match across the known Wompi error shapes,
 * with a truncated raw-body fallback. Never includes keys or headers.
 */
public class MensajeErrorNegocio implements Question<String> {

    private static final String[] RUTAS_CANDIDATAS = {
        "error.messages",
        "error.reason",
        "error",
        "message",
        "messages",
        "data.error",
        "data.status_message",
        "data.status"
    };

    public static MensajeErrorNegocio delBody() {
        return new MensajeErrorNegocio();
    }

    @Override
    public String answeredBy(Actor actor) {
        Response respuesta = actor.recall(ClavesMemoria.ULTIMA_RESPUESTA);
        if (respuesta == null) {
            throw new IllegalStateException("No hay respuesta en memoria del Actor");
        }
        for (String ruta : RUTAS_CANDIDATAS) {
            try {
                Object valor = respuesta.jsonPath().get(ruta);
                if (valor != null && !String.valueOf(valor).isBlank()
                        && !"null".equalsIgnoreCase(String.valueOf(valor))) {
                    return String.valueOf(valor);
                }
            } catch (Exception ignored) {
                // Try the next candidate path.
            }
        }
        try {
            String cuerpo = respuesta.getBody() == null ? "" : respuesta.getBody().asString();
            if (cuerpo != null && !cuerpo.isBlank()) {
                return cuerpo.length() > 500 ? cuerpo.substring(0, 500) + "..." : cuerpo;
            }
        } catch (Exception ignored) {
            // No readable body.
        }
        return "";
    }
}
