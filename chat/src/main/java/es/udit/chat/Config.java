package es.udit.chat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;

/**
 * Lee la configuracion de las variables de entorno o, si no estan, del archivo .env
 * de la carpeta desde la que se ejecuta Java (chat/).
 *
 * La clave de MongoDB NUNCA va en el codigo: vive en .env (ignorado por Git) en tu
 * ordenador y en las variables de entorno de Render en la nube.
 */
public final class Config {

    private static final Map<String, String> ENV_ARCHIVO = leerEnv(Path.of(".env"));

    private Config() { }

    /** Primero la variable de entorno real; si no existe, la del .env; si no, null. */
    public static String obtener(String clave) {
        String valor = System.getenv(clave);
        if (valor == null || valor.isBlank()) {
            valor = ENV_ARCHIVO.get(clave);
        }
        return (valor == null || valor.isBlank()) ? null : valor;
    }

    /** MongoDB si hay MONGODB_URI y conecta; si no, memoria (y lo avisa). */
    public static RepositorioMensajes crearRepositorio() {
        String uri = obtener("MONGODB_URI");
        if (uri == null) {
            System.out.println("Sin MONGODB_URI: el servidor arranca solo en memoria");
            return new RepositorioMemoria();
        }
        String db = obtener("MONGODB_DB");
        try {
            RepositorioMensajes mongo = new MongoRepositorioMensajes(uri, db != null ? db : "udit_chat");
            System.out.println("Conectado a MongoDB: los mensajes se guardan");
            return mongo;
        } catch (RuntimeException e) {
            // Ojo: no imprimimos la URI, que lleva la clave
            System.out.println("No se pudo conectar a MongoDB (" + e.getClass().getSimpleName()
                    + "): el servidor arranca solo en memoria");
            return new RepositorioMemoria();
        }
    }

    /** Lee lineas CLAVE=VALOR. Ignora lineas vacias y comentarios (#). */
    static Map<String, String> leerEnv(Path archivo) {
        Map<String, String> valores = new HashMap<>();
        if (!Files.isRegularFile(archivo)) {
            return valores;
        }
        try {
            for (String linea : Files.readAllLines(archivo, StandardCharsets.UTF_8)) {
                linea = linea.strip();
                int igual = linea.indexOf('=');
                if (linea.isEmpty() || linea.startsWith("#") || igual < 1) {
                    continue;
                }
                String clave = linea.substring(0, igual).strip();
                String valor = linea.substring(igual + 1).strip();
                if (valor.length() >= 2 && valor.startsWith("\"") && valor.endsWith("\"")) {
                    valor = valor.substring(1, valor.length() - 1); // quita comillas
                }
                valores.put(clave, valor);
            }
        } catch (IOException e) {
            System.out.println("No se pudo leer " + archivo + ": " + e.getMessage());
        }
        return valores;
    }
}
