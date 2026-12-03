# UDIT Chat Demo

Chat grupal en tiempo real (PSP, 2.º DAM): servidor Java con un hilo por cliente,
protocolo JSON, TCP y WebSocket, y mensajes guardados en MongoDB.

```
App movil / navegador --(mensajes JSON)--> Servidor Java (un hilo por cliente)
                                                  |
                              reparte a los conectados + guarda en MongoDB
```

## Arrancar (desde `chat/`)

```powershell
mvn test
mvn -q compile dependency:copy-dependencies -DincludeScope=runtime
java -cp "target/classes;target/dependency/*" es.udit.chat.ServidorChat
java -cp "target/classes;target/dependency/*" es.udit.chat.ClienteConsola ana
java -cp "target/classes;target/dependency/*" es.udit.chat.ServidorWebSocket
python -m http.server 5500   # http://localhost:5500/prueba-websocket.html
```

En Linux/Mac usa `:` en vez de `;` en el classpath.

Puertos: TCP 8082, WebSocket 8080. MongoDB: copia `chat/.env.example` a `chat/.env`.

Explicación del código y del reto: [EXPLICACION.md](EXPLICACION.md).
