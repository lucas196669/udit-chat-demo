package es.udit.chat;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import java.util.List;

/**
 * El "idioma" que hablan cliente y servidor. Cada mensaje es UNA linea de JSON.
 *
 * Cliente -> servidor:
 *   {"tipo":"UNIRSE","usuario":"ana","conversacion":"general"}
 *   {"tipo":"ENVIAR","conversacion":"general","texto":"hola"}
 *   {"tipo":"PRIVADO","para":"luis","texto":"solo para ti"}          (reto: chat privado)
 *
 * Servidor -> cliente:
 *   {"tipo":"MENSAJE","conversacion":"general","usuario":"ana","texto":"hola","fecha":1733250000000}
 *   {"tipo":"HISTORIAL","conversacion":"general","mensajes":[ ...mensajes anteriores... ]}
 *   {"tipo":"PRIVADO","de":"ana","para":"luis","texto":"solo para ti","fecha":...}
 *   {"tipo":"ERROR","codigo":"NO_PARTICIPANTE","detalle":"..."}
 *
 * Todo es estatico y sin estado compartido que cambie: se puede usar desde
 * muchos hilos a la vez sin problemas.
 */
public final class Protocolo {

    public static final int MAX_USUARIO = 20;
    public static final int MAX_CONVERSACION = 30;
    public static final int MAX_TEXTO = 500;

    /** Lo que un cliente puede pedir. PRIVADO es el reto: hablar solo con otra persona. */
    public enum Tipo { UNIRSE, ENVIAR, PRIVADO }

    /** Una peticion del cliente ya validada. Los campos que no usa su tipo quedan a null. */
    public record Peticion(Tipo tipo, String usuario, String conversacion, String texto, String para) { }

    /** Error de protocolo: el servidor lo convierte en {"tipo":"ERROR",...}. */
    public static final class ErrorProtocolo extends Exception {
        private static final long serialVersionUID = 1L;
        private final String codigo;

        public ErrorProtocolo(String codigo, String detalle) {
            super(detalle);
            this.codigo = codigo;
        }

        public String codigo() {
            return codigo;
        }
    }

    private Protocolo() { }

    // ------------------------------------------------------------------
    // Leer lo que manda el cliente
    // ------------------------------------------------------------------

    /** Convierte una linea JSON en una Peticion o lanza ErrorProtocolo si no es valida. */
    public static Peticion leer(String linea) throws ErrorProtocolo {
        JsonObject json = aObjeto(linea);

        String tipoTexto = campo(json, "tipo");
        if (tipoTexto == null) {
            throw new ErrorProtocolo("CAMPO_OBLIGATORIO", "Falta el campo tipo");
        }
        Tipo tipo;
        try {
            tipo = Tipo.valueOf(tipoTexto);
        } catch (IllegalArgumentException e) {
            throw new ErrorProtocolo("TIPO_DESCONOCIDO", "Tipo no reconocido: " + tipoTexto);
        }

        return switch (tipo) {
            case UNIRSE -> new Peticion(tipo,
                    nombreUsuario(json, "usuario"),
                    obligatorio(json, "conversacion", MAX_CONVERSACION),
                    null, null);
            case ENVIAR -> new Peticion(tipo,
                    null,
                    obligatorio(json, "conversacion", MAX_CONVERSACION),
                    obligatorio(json, "texto", MAX_TEXTO),
                    null);
            case PRIVADO -> new Peticion(tipo,
                    null,
                    null,
                    obligatorio(json, "texto", MAX_TEXTO),
                    nombreUsuario(json, "para"));
        };
    }

    private static JsonObject aObjeto(String linea) throws ErrorProtocolo {
        try {
            JsonElement elemento = JsonParser.parseString(linea == null ? "" : linea);
            if (!elemento.isJsonObject()) {
                throw new ErrorProtocolo("JSON_INVALIDO", "Se esperaba un objeto JSON");
            }
            return elemento.getAsJsonObject();
        } catch (JsonParseException e) {
            throw new ErrorProtocolo("JSON_INVALIDO", "El mensaje no es JSON valido");
        }
    }

    /** Devuelve el campo si existe y es un texto; si no, null. */
    private static String campo(JsonObject json, String nombre) {
        JsonElement e = json.get(nombre);
        if (e == null || !e.isJsonPrimitive() || !e.getAsJsonPrimitive().isString()) {
            return null;
        }
        return e.getAsString();
    }

    private static String obligatorio(JsonObject json, String nombre, int max) throws ErrorProtocolo {
        String valor = campo(json, nombre);
        if (valor == null || valor.isBlank()) {
            throw new ErrorProtocolo("CAMPO_OBLIGATORIO", "Falta el campo " + nombre);
        }
        valor = valor.strip();
        if (valor.length() > max) {
            throw new ErrorProtocolo("DEMASIADO_LARGO", nombre + " admite como maximo " + max + " caracteres");
        }
        return valor;
    }

    /** Un nombre de usuario: obligatorio, corto y solo letras, numeros, _ o -. */
    private static String nombreUsuario(JsonObject json, String nombre) throws ErrorProtocolo {
        String valor = obligatorio(json, nombre, MAX_USUARIO);
        if (!valor.matches("[\\p{L}\\p{N}_-]+")) {
            throw new ErrorProtocolo("CAMPO_INVALIDO", nombre + " solo admite letras, numeros, _ y -");
        }
        return valor;
    }

    // ------------------------------------------------------------------
    // Escribir lo que manda el servidor
    // ------------------------------------------------------------------

    public static String mensaje(Mensaje m) {
        JsonObject o = aJson(m);
        return o.toString();
    }

    static JsonObject aJson(Mensaje m) {
        JsonObject o = new JsonObject();
        o.addProperty("tipo", "MENSAJE");
        o.addProperty("conversacion", m.conversacion());
        o.addProperty("usuario", m.usuario());
        o.addProperty("texto", m.texto());
        o.addProperty("fecha", m.fecha());
        return o;
    }

    /** {"tipo":"HISTORIAL","conversacion":"general","mensajes":[{...MENSAJE...}, ...]} */
    public static String historial(String conversacion, List<Mensaje> mensajes) {
        JsonArray lista = new JsonArray();
        for (Mensaje m : mensajes) {
            lista.add(aJson(m));
        }
        JsonObject o = new JsonObject();
        o.addProperty("tipo", "HISTORIAL");
        o.addProperty("conversacion", conversacion);
        o.add("mensajes", lista);
        return o.toString();
    }

    /** {"tipo":"PRIVADO","de":"ana","para":"luis","texto":"...","fecha":...} */
    public static String privado(String de, String para, String texto, long fecha) {
        JsonObject o = new JsonObject();
        o.addProperty("tipo", "PRIVADO");
        o.addProperty("de", de);
        o.addProperty("para", para);
        o.addProperty("texto", texto);
        o.addProperty("fecha", fecha);
        return o.toString();
    }

    public static String error(String codigo, String detalle) {
        JsonObject o = new JsonObject();
        o.addProperty("tipo", "ERROR");
        o.addProperty("codigo", codigo);
        o.addProperty("detalle", detalle);
        return o.toString();
    }
}
