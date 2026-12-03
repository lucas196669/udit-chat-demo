package es.udit.chat;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

class ProtocoloTest {

    private static String codigoDeError(String linea) {
        Protocolo.ErrorProtocolo e = assertThrows(Protocolo.ErrorProtocolo.class, () -> Protocolo.leer(linea));
        return e.codigo();
    }

    @Test
    void leeUnirseValido() throws Exception {
        Protocolo.Peticion p = Protocolo.leer("{\"tipo\":\"UNIRSE\",\"usuario\":\"ana\",\"conversacion\":\"general\"}");

        assertEquals(Protocolo.Tipo.UNIRSE, p.tipo());
        assertEquals("ana", p.usuario());
        assertEquals("general", p.conversacion());
    }

    @Test
    void leeEnviarValidoYQuitaEspaciosDeLosBordes() throws Exception {
        Protocolo.Peticion p = Protocolo.leer("{\"tipo\":\"ENVIAR\",\"conversacion\":\"general\",\"texto\":\"  hola  \"}");

        assertEquals(Protocolo.Tipo.ENVIAR, p.tipo());
        assertEquals("general", p.conversacion());
        assertEquals("hola", p.texto());
    }

    @Test
    void leePrivadoValidoYExigeDestinatario() throws Exception {
        Protocolo.Peticion p = Protocolo.leer("{\"tipo\":\"PRIVADO\",\"para\":\"luis\",\"texto\":\"secreto\"}");
        assertEquals(Protocolo.Tipo.PRIVADO, p.tipo());
        assertEquals("luis", p.para());
        assertEquals("secreto", p.texto());

        assertEquals("CAMPO_OBLIGATORIO", codigoDeError("{\"tipo\":\"PRIVADO\",\"texto\":\"secreto\"}"));
    }

    @Test
    void rechazaTextoQueNoEsJson() {
        assertEquals("JSON_INVALIDO", codigoDeError("hola que tal"));
        assertEquals("JSON_INVALIDO", codigoDeError("[1,2,3]"));
    }

    @Test
    void rechazaTipoDesconocido() {
        assertEquals("TIPO_DESCONOCIDO", codigoDeError("{\"tipo\":\"BAILAR\"}"));
    }

    @Test
    void unirseSinUsuarioEsError() {
        assertEquals("CAMPO_OBLIGATORIO", codigoDeError("{\"tipo\":\"UNIRSE\",\"conversacion\":\"general\"}"));
    }

    @Test
    void enviarConTextoVacioEsError() {
        assertEquals("CAMPO_OBLIGATORIO", codigoDeError("{\"tipo\":\"ENVIAR\",\"conversacion\":\"general\",\"texto\":\"   \"}"));
    }

    @Test
    void rechazaTextoDemasiadoLargo() {
        String largo = "a".repeat(Protocolo.MAX_TEXTO + 1);
        assertEquals("DEMASIADO_LARGO",
                codigoDeError("{\"tipo\":\"ENVIAR\",\"conversacion\":\"general\",\"texto\":\"" + largo + "\"}"));
    }

    @Test
    void escribeMensajeYErrorComoJson() {
        JsonObject m = JsonParser.parseString(Protocolo.mensaje(new Mensaje("general", "ana", "hola \"tú\"", 42L)))
                .getAsJsonObject();
        assertEquals("MENSAJE", m.get("tipo").getAsString());
        assertEquals("ana", m.get("usuario").getAsString());
        assertEquals("hola \"tú\"", m.get("texto").getAsString());
        assertEquals(42L, m.get("fecha").getAsLong());

        JsonObject e = JsonParser.parseString(Protocolo.error("NO_PARTICIPANTE", "Primero UNIRSE")).getAsJsonObject();
        assertEquals("ERROR", e.get("tipo").getAsString());
        assertEquals("NO_PARTICIPANTE", e.get("codigo").getAsString());
    }
}
