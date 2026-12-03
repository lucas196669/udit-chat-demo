package es.udit.chat;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class MensajeTest {

    @Test
    void guardaSusDatosYNoAceptaNulos() {
        Mensaje m = new Mensaje("general", "ana", "hola", 1000L);

        assertEquals("general", m.conversacion());
        assertEquals("ana", m.usuario());
        assertEquals("hola", m.texto());
        assertEquals(1000L, m.fecha());
        assertThrows(NullPointerException.class, () -> new Mensaje("general", null, "hola", 0));
    }
}
