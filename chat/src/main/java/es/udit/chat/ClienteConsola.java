package es.udit.chat;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;

/**
 * Cliente de terminal para probar el servidor TCP.
 *
 *   java -cp "target/classes;target/dependency/*" es.udit.chat.ClienteConsola ana [conversacion] [host] [puerto]
 *
 * Usa dos hilos: el principal lee el teclado y envia; otro hilo lee lo que llega
 * del servidor y lo pinta. Si fuera uno solo, mientras esperas a teclear no verias
 * los mensajes de los demas.
 */
public class ClienteConsola {

    private static final DateTimeFormatter HORA =
            DateTimeFormatter.ofPattern("HH:mm").withZone(ZoneId.systemDefault());

    public static void main(String[] args) throws IOException {
        if (args.length < 1) {
            System.out.println("Uso: ClienteConsola <usuario> [conversacion] [host] [puerto]");
            return;
        }
        String usuario = args[0];
        String conversacion = args.length > 1 ? args[1] : "general";
        String host = args.length > 2 ? args[2] : "localhost";
        int puerto = args.length > 3 ? Integer.parseInt(args[3]) : ServidorChat.PUERTO;

        try (Socket socket = new Socket(host, puerto);
             PrintWriter salida = new PrintWriter(
                     new OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8), true);
             BufferedReader entrada = new BufferedReader(
                     new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));
             BufferedReader teclado = new BufferedReader(
                     new InputStreamReader(System.in, StandardCharsets.UTF_8))) {

            Thread lector = new Thread(() -> {
                try {
                    String linea;
                    while ((linea = entrada.readLine()) != null) {
                        System.out.println(formatear(linea));
                    }
                } catch (IOException e) {
                    // socket cerrado al salir
                }
                System.out.println("(conexion cerrada)");
            }, "lector");
            lector.setDaemon(true); // no impide que el programa termine
            lector.start();

            JsonObject unirse = new JsonObject();
            unirse.addProperty("tipo", "UNIRSE");
            unirse.addProperty("usuario", usuario);
            unirse.addProperty("conversacion", conversacion);
            salida.println(unirse);
            System.out.println("Conectado como " + usuario + " en '" + conversacion + "'.");
            System.out.println("Escribe y pulsa Enter. Privado: /p <usuario> <texto>. Salir: /salir");

            String linea;
            while ((linea = teclado.readLine()) != null) {
                if (linea.equals("/salir")) {
                    break;
                }
                if (linea.isBlank()) {
                    continue;
                }
                salida.println(peticion(linea, conversacion));
            }
            // Cerrar el socket primero: asi el hilo lector sale de readLine() con una excepcion.
            // Si no, cerrar 'entrada' esperaria para siempre a que el lector suelte el BufferedReader.
            socket.close();
        }
    }

    /** Convierte lo que teclea el usuario en la peticion JSON. "/p luis hola" es un privado. */
    static JsonObject peticion(String linea, String conversacion) {
        JsonObject o = new JsonObject();
        String[] partes = linea.split(" ", 3);
        if (partes.length == 3 && partes[0].equals("/p")) {
            o.addProperty("tipo", "PRIVADO");
            o.addProperty("para", partes[1]);
            o.addProperty("texto", partes[2]);
        } else {
            o.addProperty("tipo", "ENVIAR");
            o.addProperty("conversacion", conversacion);
            o.addProperty("texto", linea);
        }
        return o;
    }

    /** Convierte el JSON del servidor en algo legible. */
    static String formatear(String linea) {
        try {
            JsonObject o = JsonParser.parseString(linea).getAsJsonObject();
            String tipo = o.get("tipo").getAsString();
            switch (tipo) {
                case "MENSAJE":
                    return lineaMensaje(o);
                case "HISTORIAL": {
                    if (o.getAsJsonArray("mensajes").isEmpty()) {
                        return "(no hay mensajes anteriores)";
                    }
                    StringBuilder sb = new StringBuilder("--- historial ---");
                    for (JsonElement e : o.getAsJsonArray("mensajes")) {
                        sb.append(System.lineSeparator()).append(lineaMensaje(e.getAsJsonObject()));
                    }
                    return sb.append(System.lineSeparator()).append("-----------------").toString();
                }
                case "PRIVADO": {
                    String hora = HORA.format(Instant.ofEpochMilli(o.get("fecha").getAsLong()));
                    return "[" + hora + "] (privado) " + o.get("de").getAsString() + " -> "
                            + o.get("para").getAsString() + ": " + o.get("texto").getAsString();
                }
                case "ERROR":
                    return "!! " + o.get("codigo").getAsString() + ": " + o.get("detalle").getAsString();
                default:
                    return linea;
            }
        } catch (RuntimeException e) {
            return linea; // si no se entiende, se muestra tal cual
        }
    }

    private static String lineaMensaje(JsonObject o) {
        String hora = HORA.format(Instant.ofEpochMilli(o.get("fecha").getAsLong()));
        return "[" + hora + "] " + o.get("usuario").getAsString() + ": " + o.get("texto").getAsString();
    }
}
