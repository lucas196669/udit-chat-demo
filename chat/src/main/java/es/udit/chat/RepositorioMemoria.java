package es.udit.chat;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Guarda los mensajes solo en memoria: se pierden al reiniciar.
 * Se usa en las pruebas y cuando no hay MONGODB_URI.
 *
 * Seguro para hilos: ConcurrentHashMap para el mapa y CopyOnWriteArrayList para
 * cada lista (cada add crea una copia nueva, asi quien esta leyendo nunca ve
 * la lista a medio modificar).
 */
public class RepositorioMemoria implements RepositorioMensajes {

    private final Map<String, List<Mensaje>> porConversacion = new ConcurrentHashMap<>();

    @Override
    public void guardar(Mensaje mensaje) {
        porConversacion
                .computeIfAbsent(mensaje.conversacion(), clave -> new CopyOnWriteArrayList<>())
                .add(mensaje);
    }

    @Override
    public List<Mensaje> ultimos(String conversacion, int limite) {
        List<Mensaje> todos = porConversacion.getOrDefault(conversacion, List.of());
        List<Mensaje> copia = List.copyOf(todos); // foto fija de la lista
        int desde = Math.max(0, copia.size() - limite);
        return copia.subList(desde, copia.size());
    }
}
