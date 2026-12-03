package es.udit.chat;

import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;

class GestorConversacionesTest {

    private final GestorConversaciones gestor = new GestorConversaciones();

    @Test
    void unirAnadeParticipantes() {
        CanalFalso ana = new CanalFalso();
        CanalFalso luis = new CanalFalso();

        gestor.unir("general", ana);
        gestor.unir("general", luis);
        gestor.unir("general", ana); // repetir no duplica

        assertEquals(2, gestor.participantes("general").size());
    }

    @Test
    void salirQuitaYBorraLaConversacionVacia() {
        CanalFalso ana = new CanalFalso();
        gestor.unir("general", ana);

        gestor.salir("general", ana);

        assertTrue(gestor.participantes("general").isEmpty());
        assertFalse(gestor.estaEn("general", ana));
    }

    @Test
    void estaEnSoloEnSuConversacion() {
        CanalFalso ana = new CanalFalso();
        gestor.unir("general", ana);

        assertTrue(gestor.estaEn("general", ana));
        assertFalse(gestor.estaEn("dam", ana));
    }

    @Test
    void difundirLlegaSoloALosDeEsaConversacion() {
        CanalFalso ana = new CanalFalso();
        CanalFalso luis = new CanalFalso();
        CanalFalso otro = new CanalFalso();
        gestor.unir("general", ana);
        gestor.unir("general", luis);
        gestor.unir("dam", otro);

        gestor.difundir("general", "{\"x\":1}");

        assertEquals(List.of("{\"x\":1}"), ana.recibidos);
        assertEquals(List.of("{\"x\":1}"), luis.recibidos);
        assertTrue(otro.recibidos.isEmpty());
    }

    @Test
    void unNombreSoloPuedeTenerloUnCliente() {
        CanalFalso ana = new CanalFalso();
        CanalFalso impostor = new CanalFalso();

        assertTrue(gestor.registrarUsuario("ana", ana));
        assertTrue(gestor.registrarUsuario("ana", ana)); // el mismo canal puede repetir
        assertFalse(gestor.registrarUsuario("ana", impostor));

        gestor.quitarUsuario("ana", impostor); // no le quita el nombre a la verdadera ana
        assertEquals(ana, gestor.buscarUsuario("ana"));

        gestor.quitarUsuario("ana", ana);
        assertNull(gestor.buscarUsuario("ana"));
        assertTrue(gestor.registrarUsuario("ana", impostor)); // ahora ya esta libre
    }

    @Test
    void diezHilosUniendoALaVezNoPierdenANadie() throws Exception {
        int hilos = 10;
        int porHilo = 100;
        ExecutorService pool = Executors.newFixedThreadPool(hilos);
        CountDownLatch salida = new CountDownLatch(1); // todos arrancan a la vez
        List<Future<?>> tareas = new ArrayList<>();

        for (int h = 0; h < hilos; h++) {
            tareas.add(pool.submit(() -> {
                salida.await();
                for (int i = 0; i < porHilo; i++) {
                    CanalFalso canal = new CanalFalso();
                    gestor.unir("general", canal);
                    gestor.difundir("general", "hola"); // a la vez se reparte
                }
                return null;
            }));
        }
        salida.countDown();
        for (Future<?> t : tareas) {
            t.get(10, TimeUnit.SECONDS); // si algun hilo lanzo una excepcion, aqui falla la prueba
        }
        pool.shutdown();

        assertEquals(hilos * porHilo, gestor.participantes("general").size());
    }
}
