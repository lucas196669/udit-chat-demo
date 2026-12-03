package es.udit.chat;

import java.util.List;

/**
 * Donde se guardan los mensajes. Es una interfaz para poder cambiar el "donde"
 * sin tocar el resto: MongoDB en el servidor real, memoria en las pruebas.
 *
 * Las implementaciones se comparten entre todos los hilos: tienen que ser seguras para hilos.
 */
public interface RepositorioMensajes {

    void guardar(Mensaje mensaje);

    /** Los ultimos 'limite' mensajes de la conversacion, del mas antiguo al mas nuevo. */
    List<Mensaje> ultimos(String conversacion, int limite);
}
