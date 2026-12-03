package es.udit.chat;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.net.Socket;
import java.nio.charset.StandardCharsets;

/**
 * Atiende a UN cliente TCP. ServidorChat crea un hilo nuevo con un ManejadorConexion
 * por cada cliente que se conecta.
 *
 * run() se queda bloqueado en readLine() esperando lo que escriba SU cliente.
 * Como cada cliente tiene su propio hilo, mientras uno espera los demas siguen
 * funcionando.
 */
public final class ManejadorConexion implements Runnable, CanalCliente {

    private final Socket socket;
    private final PrintWriter salida;
    private final SesionCliente sesion;

    public ManejadorConexion(Socket socket, GestorConversaciones gestor, RepositorioMensajes repositorio)
            throws IOException {
        this.socket = socket;
        // true = autoFlush: cada println sale por la red en el momento
        this.salida = new PrintWriter(
                new OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8), true);
        this.sesion = new SesionCliente(this, gestor, repositorio);
    }

    @Override
    public void run() {
        String quien = Thread.currentThread().getName() + " " + socket.getRemoteSocketAddress();
        System.out.println("Conectado: " + quien);
        try (BufferedReader entrada = new BufferedReader(
                new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8))) {
            String linea;
            while ((linea = entrada.readLine()) != null) { // bloqueante: espera una linea
                if (!linea.isBlank()) {
                    sesion.procesar(linea);
                }
            }
        } catch (IOException e) {
            // el cliente cerro de golpe: no es un error del servidor
        } finally {
            sesion.desconectar();
            cerrar();
            System.out.println("Desconectado: " + quien);
        }
    }

    /**
     * synchronized: otros hilos (los de otros clientes) llaman aqui para repartir
     * mensajes. Sin sincronizar, dos println a la vez podrian mezclar sus letras
     * en el mismo socket. Asi solo escribe un hilo cada vez.
     */
    @Override
    public synchronized void enviar(String json) {
        salida.println(json);
    }

    private void cerrar() {
        try {
            socket.close();
        } catch (IOException ignorada) {
            // ya estaba cerrado
        }
    }
}
