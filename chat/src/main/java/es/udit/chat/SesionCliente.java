package es.udit.chat;

import es.udit.chat.Protocolo.ErrorProtocolo;
import es.udit.chat.Protocolo.Peticion;

/**
 * La logica de UN cliente: recibe sus lineas JSON y decide que hacer.
 *
 * No sabe nada de sockets ni de WebSockets: habla con el cliente a traves de
 * CanalCliente. Por eso la usan igual el servidor TCP (ManejadorConexion) y el
 * servidor WebSocket, y se puede probar sin red.
 *
 * Cada cliente tiene su propia SesionCliente. Sus campos son volatile porque
 * en WebSocket procesar() y desconectar() pueden ejecutarse en hilos distintos:
 * volatile garantiza que un hilo ve el ultimo valor escrito por el otro.
 */
public class SesionCliente {

    private final CanalCliente canal;
    private final GestorConversaciones gestor;

    private volatile String usuario;
    private volatile String conversacion;

    public SesionCliente(CanalCliente canal, GestorConversaciones gestor) {
        this.canal = canal;
        this.gestor = gestor;
    }

    /** Procesa una linea recibida. Nunca lanza excepcion: los fallos se responden con ERROR. */
    public void procesar(String linea) {
        try {
            Peticion peticion = Protocolo.leer(linea);
            switch (peticion.tipo()) {
                case UNIRSE -> unirse(peticion);
                case ENVIAR -> enviar(peticion);
            }
        } catch (ErrorProtocolo e) {
            canal.enviar(Protocolo.error(e.codigo(), e.getMessage()));
        }
    }

    private void unirse(Peticion p) throws ErrorProtocolo {
        if (usuario != null && !usuario.equals(p.usuario())) {
            throw new ErrorProtocolo("USUARIO_YA_DEFINIDO", "Esta conexion ya es de " + usuario);
        }
        // Solo se esta en una conversacion a la vez: si cambia, sale de la anterior
        if (conversacion != null && !conversacion.equals(p.conversacion())) {
            gestor.salir(conversacion, canal);
        }
        usuario = p.usuario();
        conversacion = p.conversacion();
        gestor.unir(conversacion, canal);
    }

    private void enviar(Peticion p) throws ErrorProtocolo {
        if (!gestor.estaEn(p.conversacion(), canal)) {
            throw new ErrorProtocolo("NO_PARTICIPANTE", "Envia UNIRSE antes de escribir en " + p.conversacion());
        }
        Mensaje m = new Mensaje(p.conversacion(), usuario, p.texto(), System.currentTimeMillis());
        gestor.difundir(m.conversacion(), Protocolo.mensaje(m));
    }

    /** Se llama cuando el cliente se va: lo saca de su conversacion. */
    public void desconectar() {
        if (conversacion != null) {
            gestor.salir(conversacion, canal);
        }
    }

    public String usuario() {
        return usuario;
    }
}
