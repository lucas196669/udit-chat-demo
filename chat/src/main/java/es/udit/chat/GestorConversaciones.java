package es.udit.chat;

import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Sabe quien esta en cada conversacion y reparte los mensajes.
 *
 * Hay UNA sola instancia compartida por todos los hilos del servidor (uno por
 * cliente), asi que todo lo que guarda tiene que ser seguro para hilos:
 *
 *  - conversaciones: ConcurrentHashMap. Varios hilos pueden leer y escribir a la vez
 *    sin romper el mapa.
 *  - cada conjunto de participantes: ConcurrentHashMap.newKeySet(), un Set concurrente.
 *    Se puede recorrer (para repartir) mientras otro hilo anade o quita gente,
 *    sin ConcurrentModificationException.
 *
 * unir() y salir() usan compute/computeIfPresent: la operacion sobre una clave es
 * atomica, asi que no puede pasar que un hilo borre la conversacion vacia justo
 * cuando otro esta entrando en ella (condicion de carrera).
 */
public class GestorConversaciones {

    private final Map<String, Set<CanalCliente>> conversaciones = new ConcurrentHashMap<>();

    /** Reto chats privados: nombre de usuario -> su canal, para poder escribirle directamente. */
    private final Map<String, CanalCliente> usuarios = new ConcurrentHashMap<>();

    /** Mete al cliente en la conversacion (la crea si no existe). */
    public void unir(String conversacion, CanalCliente canal) {
        conversaciones.compute(conversacion, (clave, participantes) -> {
            if (participantes == null) {
                participantes = ConcurrentHashMap.newKeySet();
            }
            participantes.add(canal);
            return participantes;
        });
    }

    /** Saca al cliente; si la conversacion se queda vacia, la borra. */
    public void salir(String conversacion, CanalCliente canal) {
        conversaciones.computeIfPresent(conversacion, (clave, participantes) -> {
            participantes.remove(canal);
            return participantes.isEmpty() ? null : participantes; // devolver null borra la clave
        });
    }

    public boolean estaEn(String conversacion, CanalCliente canal) {
        Set<CanalCliente> participantes = conversaciones.get(conversacion);
        return participantes != null && participantes.contains(canal);
    }

    /** Copia de los participantes actuales (la copia no cambia aunque luego entre o salga gente). */
    public Set<CanalCliente> participantes(String conversacion) {
        Set<CanalCliente> participantes = conversaciones.get(conversacion);
        return participantes == null ? Set.of() : Set.copyOf(participantes);
    }

    // ------------------------------------------------------------------
    // Reto: chats privados
    // ------------------------------------------------------------------

    /**
     * Reserva el nombre para este canal. Devuelve false si ya lo usa OTRO cliente.
     *
     * putIfAbsent es atomico: si dos clientes piden "ana" a la vez, solo uno lo
     * consigue. Hacerlo con "if (!containsKey) put" tendria una condicion de carrera:
     * los dos verian que no existe y los dos lo meterian.
     */
    public boolean registrarUsuario(String nombre, CanalCliente canal) {
        CanalCliente anterior = usuarios.putIfAbsent(nombre, canal);
        return anterior == null || anterior == canal;
    }

    /** Libera el nombre, pero solo si sigue siendo de este canal. */
    public void quitarUsuario(String nombre, CanalCliente canal) {
        usuarios.remove(nombre, canal);
    }

    /** El canal del usuario conectado con ese nombre, o null si no esta. */
    public CanalCliente buscarUsuario(String nombre) {
        return usuarios.get(nombre);
    }

    /** Envia el JSON a todos los que estan ahora mismo en la conversacion. */
    public void difundir(String conversacion, String json) {
        Set<CanalCliente> participantes = conversaciones.get(conversacion);
        if (participantes == null) {
            return;
        }
        for (CanalCliente canal : participantes) {
            canal.enviar(json);
        }
    }
}
