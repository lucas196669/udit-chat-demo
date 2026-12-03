package es.udit.chat;

import java.util.Objects;

/**
 * Un mensaje del chat ya aceptado por el servidor.
 *
 * Es un record: inmutable (sus campos no cambian nunca). Por eso se puede
 * pasar de un hilo a otro sin sincronizar nada.
 *
 * @param conversacion sala donde se escribio (por ejemplo "general")
 * @param usuario      quien lo escribio
 * @param texto        contenido
 * @param fecha        momento en milisegundos desde 1970 (System.currentTimeMillis())
 */
public record Mensaje(String conversacion, String usuario, String texto, long fecha) {

    public Mensaje {
        Objects.requireNonNull(conversacion, "conversacion");
        Objects.requireNonNull(usuario, "usuario");
        Objects.requireNonNull(texto, "texto");
    }
}
