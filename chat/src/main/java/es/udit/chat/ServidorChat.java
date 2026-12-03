package es.udit.chat;

import java.io.IOException;
import java.net.ServerSocket;
import java.net.Socket;

/**
 * Servidor de chat por TCP (puerto 8082). Un hilo por cliente.
 *
 *   java -cp "target/classes;target/dependency/*" es.udit.chat.ServidorChat
 */
public class ServidorChat {

    public static final int PUERTO = 8082;

    public static void main(String[] args) throws IOException {
        int puerto = args.length > 0 ? Integer.parseInt(args[0]) : PUERTO;

        // Una sola instancia de cada, compartida por TODOS los hilos
        GestorConversaciones gestor = new GestorConversaciones();
        RepositorioMensajes repositorio = Config.crearRepositorio();

        try (ServerSocket servidor = new ServerSocket(puerto)) {
            System.out.println("ServidorChat escuchando en el puerto " + puerto);
            int contador = 0;
            while (true) {
                Socket cliente = servidor.accept(); // bloqueante: espera a que alguien se conecte
                contador++;
                Thread hilo = new Thread(new ManejadorConexion(cliente, gestor, repositorio), "cliente-" + contador);
                hilo.start(); // el hilo principal vuelve enseguida a accept()
            }
        }
    }
}
