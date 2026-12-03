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

## App móvil (paso 8) — carpeta `app/`

La app habla con `ServidorWebSocket`; **nunca con MongoDB directamente** (la clave no va en el APK).

```powershell
cd app
flutter create --project-name uditchat --org es.udit --platforms android .
# Permiso de Internet y ws:// sin TLS (para probar con la IP de tu PC)
$m = "android\app\src\main\AndroidManifest.xml"
(Get-Content $m -Raw) -replace '<application', "<uses-permission android:name=`"android.permission.INTERNET`"/>`r`n    <application android:usesCleartextTraffic=`"true`"" | Set-Content $m
flutter build apk --release   # -> build\app\outputs\flutter-apk\app-release.apk
```

En la app, campo **Servidor**: `ws://IP-de-tu-PC:8080` (misma WiFi), `ws://10.0.2.2:8080` (emulador)
o `wss://tu-servicio.onrender.com` (Render).

## Nube (paso 9) — Render

`chat/Dockerfile` compila y arranca `ServidorWebSocket` (lee `PORT`).
En Render: *New → Web Service* → tu repo → **Root Directory** `chat` → **Runtime** Docker →
variables `MONGODB_URI` y `MONGODB_DB`. La URL para la app es `wss://<nombre>.onrender.com`.
