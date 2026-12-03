package es.udit.chat;

import java.net.InetSocketAddress;
import org.java_websocket.WebSocket;
import org.java_websocket.handshake.ClientHandshake;
import org.java_websocket.server.WebSocketServer;

/**
 * El mismo chat, pero por WebSocket (puerto 8080, o la variable PORT en la nube).
 * Lo entienden los navegadores y la app Flutter.
 *
 *   java -cp "target/classes;target/dependency/*" es.udit.chat.ServidorWebSocket
 *
 * Diferencia con TCP: aqui no creamos nosotros un hilo por cliente. La libreria
 * Java-WebSocket tiene sus propios hilos y nos avisa con onOpen/onMessage/onClose.
 * Toda la logica del chat sigue en SesionCliente y GestorConversaciones, igual que en TCP.
 */
public final class ServidorWebSocket extends WebSocketServer {

    public static final int PUERTO = 8080;

    private final GestorConversaciones gestor;
    private final RepositorioMensajes repositorio;

    public ServidorWebSocket(int puerto, GestorConversaciones gestor, RepositorioMensajes repositorio) {
        super(new InetSocketAddress(puerto));
        this.gestor = gestor;
        this.repositorio = repositorio;
        setReuseAddr(true); // poder reiniciar el servidor sin esperar a que el SO libere el puerto
    }

    /** Adaptador: convierte una conexion WebSocket en un CanalCliente. */
    private static final class CanalWebSocket implements CanalCliente {
        private final WebSocket conexion;

        CanalWebSocket(WebSocket conexion) {
            this.conexion = conexion;
        }

        @Override
        public synchronized void enviar(String json) {
            if (conexion.isOpen()) {
                conexion.send(json);
            }
        }
    }

    @Override
    public void onOpen(WebSocket conexion, ClientHandshake handshake) {
        SesionCliente sesion = new SesionCliente(new CanalWebSocket(conexion), gestor, repositorio);
        conexion.setAttachment(sesion); // guardamos la sesion "pegada" a su conexion
        System.out.println("Conectado (WS): " + conexion.getRemoteSocketAddress());
    }

    @Override
    public void onMessage(WebSocket conexion, String mensaje) {
        SesionCliente sesion = conexion.getAttachment();
        sesion.procesar(mensaje);
    }

    @Override
    public void onClose(WebSocket conexion, int codigo, String motivo, boolean remoto) {
        SesionCliente sesion = conexion.getAttachment();
        if (sesion != null) {
            sesion.desconectar();
        }
        System.out.println("Desconectado (WS): " + conexion.getRemoteSocketAddress());
    }

    @Override
    public void onError(WebSocket conexion, Exception e) {
        System.err.println("Error WebSocket: " + e.getMessage());
    }

    @Override
    public void onStart() {
        System.out.println("ServidorWebSocket escuchando en el puerto " + getPort());
    }

    public static void main(String[] args) {
        String puertoEnv = System.getenv("PORT"); // Render y otras nubes nos dicen el puerto asi
        int puerto = puertoEnv != null ? Integer.parseInt(puertoEnv) : PUERTO;
        new ServidorWebSocket(puerto, new GestorConversaciones(), Config.crearRepositorio()).start();
    }
}
