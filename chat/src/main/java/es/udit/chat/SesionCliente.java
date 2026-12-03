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

    /** Cuantos mensajes antiguos se mandan al entrar en una conversacion. */
    public static final int TAMANO_HISTORIAL = 50;

    private final CanalCliente canal;
    private final GestorConversaciones gestor;
    private final RepositorioMensajes repositorio;

    private volatile String usuario;
    private volatile String conversacion;

    public SesionCliente(CanalCliente canal, GestorConversaciones gestor, RepositorioMensajes repositorio) {
        this.canal = canal;
        this.gestor = gestor;
        this.repositorio = repositorio;
    }

    /** Procesa una linea recibida. Nunca lanza excepcion: los fallos se responden con ERROR. */
    public void procesar(String linea) {
        try {
            Peticion peticion = Protocolo.leer(linea);
            switch (peticion.tipo()) {
                case UNIRSE -> unirse(peticion);
                case ENVIAR -> enviar(peticion);
                case PRIVADO -> enviarPrivado(peticion);
            }
        } catch (ErrorProtocolo e) {
            canal.enviar(Protocolo.error(e.codigo(), e.getMessage()));
        }
    }

    private void unirse(Peticion p) throws ErrorProtocolo {
        if (usuario != null && !usuario.equals(p.usuario())) {
            throw new ErrorProtocolo("USUARIO_YA_DEFINIDO", "Esta conexion ya es de " + usuario);
        }
        // El nombre tiene que ser unico: si no, un privado no sabria a quien ir
        if (usuario == null && !gestor.registrarUsuario(p.usuario(), canal)) {
            throw new ErrorProtocolo("NOMBRE_EN_USO", "Ya hay alguien conectado como " + p.usuario());
        }
        // Solo se esta en una conversacion a la vez: si cambia, sale de la anterior
        if (conversacion != null && !conversacion.equals(p.conversacion())) {
            gestor.salir(conversacion, canal);
        }
        usuario = p.usuario();
        conversacion = p.conversacion();
        // Primero el historial y despues entrar: asi no se cuela un mensaje nuevo antes que los viejos
        canal.enviar(Protocolo.historial(conversacion, repositorio.ultimos(conversacion, TAMANO_HISTORIAL)));
        gestor.unir(conversacion, canal);
    }

    private void enviar(Peticion p) throws ErrorProtocolo {
        if (!gestor.estaEn(p.conversacion(), canal)) {
            throw new ErrorProtocolo("NO_PARTICIPANTE", "Envia UNIRSE antes de escribir en " + p.conversacion());
        }
        Mensaje m = new Mensaje(p.conversacion(), usuario, p.texto(), System.currentTimeMillis());
        repositorio.guardar(m); // se guarda en MongoDB (o en memoria)...
        gestor.difundir(m.conversacion(), Protocolo.mensaje(m)); // ...y se reparte a los conectados
    }

    /**
     * Reto: mensaje privado. Solo lo reciben el destinatario y quien lo envia
     * (para que lo vea en su pantalla). No pasa por ninguna conversacion ni se
     * guarda en el historial, que es publico para todos los que entran.
     */
    private void enviarPrivado(Peticion p) throws ErrorProtocolo {
        if (usuario == null) {
            throw new ErrorProtocolo("NO_PARTICIPANTE", "Envia UNIRSE antes de escribir");
        }
        CanalCliente destino = gestor.buscarUsuario(p.para());
        if (destino == null) {
            throw new ErrorProtocolo("USUARIO_NO_CONECTADO", p.para() + " no esta conectado");
        }
        String json = Protocolo.privado(usuario, p.para(), p.texto(), System.currentTimeMillis());
        destino.enviar(json);
        if (destino != canal) { // si te escribes a ti mismo, que no te llegue dos veces
            canal.enviar(json);
        }
    }

    /** Se llama cuando el cliente se va: lo saca de su conversacion y libera su nombre. */
    public void desconectar() {
        if (conversacion != null) {
            gestor.salir(conversacion, canal);
        }
        if (usuario != null) {
            gestor.quitarUsuario(usuario, canal);
        }
    }

    public String usuario() {
        return usuario;
    }
}
