package es.udit.chat;

/**
 * Por donde le llega texto a UN cliente conectado, sin importar si es TCP o WebSocket.
 *
 * Es una interfaz: dice QUE se puede hacer (enviar) pero no COMO.
 * ManejadorConexion lo hace con un socket TCP y ServidorWebSocket con un WebSocket.
 * Gracias a eso el GestorConversaciones y las pruebas no dependen de la red.
 *
 * Importante: enviar() lo pueden llamar varios hilos a la vez (cuando dos personas
 * escriben al mismo tiempo, cada hilo reparte su mensaje a todos). Cada
 * implementacion tiene que ser segura para hilos.
 */
public interface CanalCliente {

    void enviar(String json);
}
