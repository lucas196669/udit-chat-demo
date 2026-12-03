package es.udit.chat;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

class SesionClienteTest {

    private final GestorConversaciones gestor = new GestorConversaciones();

    private static JsonObject json(String linea) {
        return JsonParser.parseString(linea).getAsJsonObject();
    }

    private static String unirse(String usuario, String conversacion) {
        return "{\"tipo\":\"UNIRSE\",\"usuario\":\"" + usuario + "\",\"conversacion\":\"" + conversacion + "\"}";
    }

    private static String enviar(String conversacion, String texto) {
        return "{\"tipo\":\"ENVIAR\",\"conversacion\":\"" + conversacion + "\",\"texto\":\"" + texto + "\"}";
    }

    @Test
    void enviarSinUnirseDevuelveNoParticipante() {
        CanalFalso canal = new CanalFalso();
        SesionCliente sesion = new SesionCliente(canal, gestor);

        sesion.procesar(enviar("general", "hola"));

        JsonObject respuesta = json(canal.ultimo());
        assertEquals("ERROR", respuesta.get("tipo").getAsString());
        assertEquals("NO_PARTICIPANTE", respuesta.get("codigo").getAsString());
    }

    @Test
    void unMensajeLlegaATodosLosDeLaConversacion() {
        CanalFalso canalAna = new CanalFalso();
        CanalFalso canalLuis = new CanalFalso();
        SesionCliente ana = new SesionCliente(canalAna, gestor);
        SesionCliente luis = new SesionCliente(canalLuis, gestor);
        ana.procesar(unirse("ana", "general"));
        luis.procesar(unirse("luis", "general"));

        ana.procesar(enviar("general", "hola"));

        for (CanalFalso canal : new CanalFalso[] {canalAna, canalLuis}) {
            JsonObject m = json(canal.ultimo());
            assertEquals("MENSAJE", m.get("tipo").getAsString());
            assertEquals("ana", m.get("usuario").getAsString());
            assertEquals("hola", m.get("texto").getAsString());
        }
    }

    @Test
    void unaLineaMalaDaErrorPeroLaSesionSigueFuncionando() {
        CanalFalso canal = new CanalFalso();
        SesionCliente sesion = new SesionCliente(canal, gestor);

        sesion.procesar("esto no es json");
        assertEquals("JSON_INVALIDO", json(canal.ultimo()).get("codigo").getAsString());

        sesion.procesar(unirse("ana", "general"));
        sesion.procesar(enviar("general", "sigo aqui"));
        assertEquals("sigo aqui", json(canal.ultimo()).get("texto").getAsString());
    }
}
