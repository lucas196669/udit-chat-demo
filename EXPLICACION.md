# Explicación del chat y del reto

## 1. Qué hace cada clase (`chat/src/main/java/es/udit/chat`)

| Clase | Para qué sirve |
|---|---|
| `Mensaje` | Un mensaje aceptado (conversación, usuario, texto, fecha). Es un `record` inmutable. |
| `Protocolo` | Traduce JSON ↔ Java. `leer()` valida lo que manda el cliente; `mensaje()`, `historial()`, `privado()` y `error()` escriben las respuestas. |
| `CanalCliente` | Interfaz con un solo método, `enviar(json)`. Es "el cable" hacia un cliente, sea TCP o WebSocket. |
| `GestorConversaciones` | Quién está en cada conversación y qué nombre tiene cada cliente. Reparte los mensajes. **Una sola instancia compartida por todos los hilos.** |
| `SesionCliente` | La lógica de un cliente: procesa UNIRSE, ENVIAR y PRIVADO y responde con ERROR si algo está mal. La usan igual TCP y WebSocket. |
| `ManejadorConexion` | Atiende a un cliente TCP en su propio hilo: `readLine()` → `sesion.procesar()`. |
| `ServidorChat` | Servidor TCP (puerto 8082): `accept()` y un `new Thread` por cliente. |
| `ClienteConsola` | Cliente de terminal con dos hilos: uno lee el teclado y otro pinta lo que llega. |
| `ServidorWebSocket` | El mismo chat por WebSocket (puerto 8080). Los hilos los pone la librería. |
| `RepositorioMensajes` | Interfaz con `guardar()` y `ultimos()`. |
| `MongoRepositorioMensajes` | Guarda en la colección `mensajes` de MongoDB. |
| `RepositorioMemoria` | Guarda en memoria. Se usa en las pruebas o si no hay `MONGODB_URI`. |
| `Config` | Lee `MONGODB_URI` de la variable de entorno o de `chat/.env`. Nunca imprime la clave. |

Un mensaje recorre este camino: cliente → `ManejadorConexion`/`ServidorWebSocket` → `SesionCliente.procesar()` → `Protocolo.leer()` → `repositorio.guardar()` → `gestor.difundir()` → `canal.enviar()` de cada participante.

## 2. Qué hilo atiende a cada cliente

- **TCP:** el hilo `main` de `ServidorChat` solo hace `accept()`. Por cada cliente crea un hilo (`cliente-1`, `cliente-2`…) que ejecuta `ManejadorConexion.run()` y se queda bloqueado en `readLine()` esperando a **su** cliente. Así, si uno no escribe, los demás no se bloquean.
- **Quién envía:** cuando ana escribe, es **el hilo de ana** el que recorre los participantes y llama a `enviar()` en el canal de luis. Por eso varios hilos pueden escribir en el mismo socket a la vez.
- **WebSocket:** no creamos hilos nosotros. Java-WebSocket tiene los suyos y nos llama en `onOpen`, `onMessage` y `onClose`.
- **ClienteConsola:** el hilo principal lee el teclado y el hilo `lector` lee el socket.

## 3. Por qué cada estructura es segura para hilos

| Dónde | Estructura | Por qué |
|---|---|---|
| `GestorConversaciones.conversaciones` | `ConcurrentHashMap` | Varios hilos lo leen y lo modifican a la vez sin romperlo. |
| Participantes de cada conversación | `ConcurrentHashMap.newKeySet()` | Se puede recorrer (`difundir`) mientras otro hilo añade o quita gente, sin `ConcurrentModificationException`. |
| `unir()` / `salir()` | `compute` / `computeIfPresent` | La operación sobre una clave es **atómica**. Así no puede pasar que un hilo borre la conversación vacía justo cuando otro entra (condición de carrera). Lo comprueba la prueba de 10 hilos. |
| `ManejadorConexion.enviar()` y `CanalWebSocket.enviar()` | `synchronized` | Solo un hilo escribe a la vez en el mismo socket, así que no se mezclan las letras de dos mensajes. |
| Campos de `SesionCliente` | `volatile` | En WebSocket, `procesar()` y `desconectar()` pueden ir en hilos distintos; `volatile` hace que uno vea lo que escribió el otro. |
| `Mensaje` | `record` inmutable | Lo que no cambia no necesita sincronización. |
| `RepositorioMemoria` | `ConcurrentHashMap` + `CopyOnWriteArrayList` | Quien lee nunca ve la lista a medio modificar. |
| `MongoClient` | Seguro para hilos (pool) | Se crea **uno** para todo el servidor. |
| Nombres de usuario (reto) | `putIfAbsent` | Es atómico: si dos piden "ana" a la vez, solo uno lo consigue. |

## 4. Reto elegido: chats privados (nivel medio)

**Qué hace:** un usuario escribe solo a otra persona. Le llega al destinatario y una copia a quien lo envía; nadie más lo ve.

```json
→ {"tipo":"PRIVADO","para":"luis","texto":"solo para ti"}
← {"tipo":"PRIVADO","de":"ana","para":"luis","texto":"solo para ti","fecha":1733250000000}
```

En la consola se escribe `/p luis solo para ti`. En `prueba-websocket.html` se rellena el campo "para".

**Qué he cambiado y por qué**

1. `Protocolo`: nuevo tipo `PRIVADO` con los campos `para` y `texto`, validado igual que el resto, y `Protocolo.privado()` para la respuesta.
2. `GestorConversaciones`: nuevo mapa `usuarios` (nombre → canal) con `registrarUsuario`, `quitarUsuario` y `buscarUsuario`. Hace falta para encontrar al destinatario por su nombre.
3. `SesionCliente`:
   - Al hacer UNIRSE reserva el nombre. Si ya lo usa otro cliente responde `NOMBRE_EN_USO`; si no, un privado no sabría a quién ir.
   - Si el destinatario no está conectado responde `USUARIO_NO_CONECTADO`.
   - Al desconectarse libera el nombre con `remove(nombre, canal)`, así un cliente nunca borra el nombre de otro.
4. **Los privados no se guardan en MongoDB:** el historial de una conversación se envía a todo el que entra, y meter ahí los privados los haría públicos.
5. `ClienteConsola` (comando `/p`) y `prueba-websocket.html` (campo "para" y estilo morado).

**Pruebas nuevas (5):**

- `ProtocoloTest.leePrivadoValidoYExigeDestinatario`
- `GestorConversacionesTest.unNombreSoloPuedeTenerloUnCliente`
- `SesionClienteTest.unPrivadoSoloLoVenElDestinatarioYQuienLoEnvia`
- `SesionClienteTest.privadoAAlguienQueNoEstaDaError`
- `SesionClienteTest.dosClientesNoPuedenUsarElMismoNombre`

## 5. Pruebas (`mvn test`)

| Clase | Pruebas |
|---|---|
| `MensajeTest` | 1 |
| `ProtocoloTest` | 9 (8 + 1 del reto) |
| `GestorConversacionesTest` | 6 (5 incluida la de 10 hilos + 1 del reto) |
| `SesionClienteTest` | 7 (3 + historial + 3 del reto) |
| **Total** | **23** |

## 6. Cómo probarlo a mano (Windows, desde `chat/`)

```powershell
mvn test
mvn -q compile dependency:copy-dependencies -DincludeScope=runtime

# TCP: una terminal para el servidor y tres para los clientes
java -cp "target/classes;target/dependency/*" es.udit.chat.ServidorChat
java -cp "target/classes;target/dependency/*" es.udit.chat.ClienteConsola ana
java -cp "target/classes;target/dependency/*" es.udit.chat.ClienteConsola luis
java -cp "target/classes;target/dependency/*" es.udit.chat.ClienteConsola eva
#   en ana:  /p luis hola   -> lo ven ana y luis, eva no

# WebSocket + navegador (dos pestañas)
java -cp "target/classes;target/dependency/*" es.udit.chat.ServidorWebSocket
python -m http.server 5500     # http://localhost:5500/prueba-websocket.html
```

MongoDB: copia `.env.example` a `.env` en `chat/` y pon tu `MONGODB_URI`. Al arrancar debe decir "Conectado a MongoDB"; si dice "solo en memoria", revisa el `.env`.
