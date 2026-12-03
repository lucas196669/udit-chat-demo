package es.udit.chat;

import com.mongodb.client.MongoClient;
import com.mongodb.client.MongoClients;
import com.mongodb.client.MongoCollection;
import com.mongodb.client.model.Filters;
import com.mongodb.client.model.Indexes;
import com.mongodb.client.model.Sorts;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import org.bson.Document;

/**
 * Guarda los mensajes en MongoDB, en la coleccion "mensajes". Cada documento:
 *
 *   { conversacion: "general", usuario: "ana", texto: "hola", fecha: ISODate(...) }
 *
 * MongoClient es seguro para hilos y mantiene un pool de conexiones: se crea UNO
 * para todo el servidor y lo usan todos los hilos a la vez.
 */
public class MongoRepositorioMensajes implements RepositorioMensajes, AutoCloseable {

    private final MongoClient cliente;
    private final MongoCollection<Document> coleccion;

    public MongoRepositorioMensajes(String uri, String baseDeDatos) {
        this.cliente = MongoClients.create(uri);
        try {
            var db = cliente.getDatabase(baseDeDatos);
            db.runCommand(new Document("ping", 1)); // falla aqui si la URI o la clave estan mal
            this.coleccion = db.getCollection("mensajes");
            // Indice para que "ultimos mensajes de una conversacion" sea rapido
            coleccion.createIndex(Indexes.ascending("conversacion", "fecha"));
        } catch (RuntimeException e) {
            cliente.close(); // no dejamos conexiones abiertas si no ha funcionado
            throw e;
        }
    }

    @Override
    public void guardar(Mensaje m) {
        coleccion.insertOne(new Document("conversacion", m.conversacion())
                .append("usuario", m.usuario())
                .append("texto", m.texto())
                .append("fecha", new Date(m.fecha())));
    }

    @Override
    public List<Mensaje> ultimos(String conversacion, int limite) {
        List<Mensaje> resultado = new ArrayList<>();
        // Pedimos los mas nuevos primero (para que limit coja los ultimos)...
        for (Document d : coleccion.find(Filters.eq("conversacion", conversacion))
                .sort(Sorts.descending("fecha"))
                .limit(limite)) {
            resultado.add(new Mensaje(
                    d.getString("conversacion"),
                    d.getString("usuario"),
                    d.getString("texto"),
                    d.getDate("fecha").getTime()));
        }
        // ...y les damos la vuelta para devolverlos del mas antiguo al mas nuevo
        Collections.reverse(resultado);
        return resultado;
    }

    @Override
    public void close() {
        cliente.close();
    }
}
