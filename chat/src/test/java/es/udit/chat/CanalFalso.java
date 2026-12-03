package es.udit.chat;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/** Un cliente "de mentira" para las pruebas: guarda lo que le envian en vez de mandarlo por red. */
class CanalFalso implements CanalCliente {

    final List<String> recibidos = new CopyOnWriteArrayList<>();

    @Override
    public void enviar(String json) {
        recibidos.add(json);
    }

    String ultimo() {
        return recibidos.isEmpty() ? null : recibidos.get(recibidos.size() - 1);
    }
}
