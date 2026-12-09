// UDIT Chat - app movil (paso 8 de la ficha).
//
// La app NO habla con MongoDB: se conecta por WebSocket al ServidorWebSocket
// (Java) y es el servidor quien guarda en MongoDB. Asi la clave de la base de
// datos nunca va dentro del APK.
//
// Mensajes que envia:  UNIRSE, ENVIAR, PRIVADO
// Mensajes que recibe: HISTORIAL, MENSAJE, PRIVADO, ERROR

import 'dart:async';
import 'dart:convert';
import 'dart:io';

import 'package:flutter/material.dart';

/// Cambia esto por la IP de tu PC (ipconfig) o por tu URL de Render (wss://...).
/// Tambien se puede cambiar desde la pantalla de conexion.
const String servidorPorDefecto = 'wss://udit-chat-lucas.onrender.com';

void main() => runApp(const UditChatApp());

class UditChatApp extends StatelessWidget {
  const UditChatApp({super.key});

  @override
  Widget build(BuildContext context) {
    return MaterialApp(
      title: 'UDIT Chat',
      debugShowCheckedModeBanner: false,
      theme: ThemeData(colorSchemeSeed: Colors.indigo, useMaterial3: true),
      home: const PantallaConexion(),
    );
  }
}

// ---------------------------------------------------------------------------
// Pantalla 1: datos de conexion
// ---------------------------------------------------------------------------

class PantallaConexion extends StatefulWidget {
  const PantallaConexion({super.key});

  @override
  State<PantallaConexion> createState() => _PantallaConexionState();
}

class _PantallaConexionState extends State<PantallaConexion> {
  final _servidor = TextEditingController(text: servidorPorDefecto);
  final _usuario = TextEditingController();
  final _conversacion = TextEditingController(text: 'general');
  bool _conectando = false;
  String? _error;

  Future<void> _conectar() async {
    final usuario = _usuario.text.trim();
    final conversacion = _conversacion.text.trim();
    if (usuario.isEmpty || conversacion.isEmpty) {
      setState(() => _error = 'Escribe tu nombre y la conversacion');
      return;
    }
    setState(() {
      _conectando = true;
      _error = null;
    });
    try {
      // En Render el servidor gratis se "duerme": la primera conexion puede tardar ~1 minuto
      final ws = await WebSocket.connect(_servidor.text.trim())
          .timeout(const Duration(seconds: 70));
      ws.pingInterval = const Duration(seconds: 20); // mantiene viva la conexion
      if (!mounted) {
        await ws.close();
        return;
      }
      await Navigator.of(context).push(MaterialPageRoute(
        builder: (_) => PantallaChat(ws: ws, usuario: usuario, conversacion: conversacion),
      ));
    } catch (e) {
      if (mounted) setState(() => _error = 'No se pudo conectar: $e');
    } finally {
      if (mounted) setState(() => _conectando = false);
    }
  }

  @override
  void dispose() {
    _servidor.dispose();
    _usuario.dispose();
    _conversacion.dispose();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) {
    return Scaffold(
      appBar: AppBar(title: const Text('UDIT Chat')),
      body: ListView(
        padding: const EdgeInsets.all(20),
        children: [
          TextField(
            controller: _servidor,
            keyboardType: TextInputType.url,
            decoration: const InputDecoration(
              labelText: 'Servidor',
              helperText: 'PC en tu WiFi: ws://IP:8080 · Emulador: ws://10.0.2.2:8080 · Render: wss://...',
              helperMaxLines: 2,
              border: OutlineInputBorder(),
            ),
          ),
          const SizedBox(height: 16),
          TextField(
            controller: _usuario,
            decoration: const InputDecoration(labelText: 'Tu nombre', border: OutlineInputBorder()),
          ),
          const SizedBox(height: 16),
          TextField(
            controller: _conversacion,
            decoration: const InputDecoration(labelText: 'Conversacion', border: OutlineInputBorder()),
            onSubmitted: (_) => _conectar(),
          ),
          const SizedBox(height: 24),
          FilledButton.icon(
            onPressed: _conectando ? null : _conectar,
            icon: _conectando
                ? const SizedBox(width: 18, height: 18, child: CircularProgressIndicator(strokeWidth: 2))
                : const Icon(Icons.login),
            label: Text(_conectando ? 'Conectando...' : 'Entrar'),
          ),
          if (_error != null) ...[
            const SizedBox(height: 16),
            Text(_error!, style: TextStyle(color: Theme.of(context).colorScheme.error)),
          ],
        ],
      ),
    );
  }
}

// ---------------------------------------------------------------------------
// Pantalla 2: el chat
// ---------------------------------------------------------------------------

enum TipoElemento { mensaje, privado, error, sistema }

/// Una linea de la lista del chat.
class ElementoChat {
  final TipoElemento tipo;
  final String autor;
  final String texto;
  final String? para;
  final int? fecha;

  const ElementoChat(this.tipo, this.autor, this.texto, {this.para, this.fecha});

  factory ElementoChat.desdeMensaje(Map<String, dynamic> m) => ElementoChat(
        TipoElemento.mensaje,
        m['usuario'] as String,
        m['texto'] as String,
        fecha: (m['fecha'] as num).toInt(),
      );

  factory ElementoChat.desdePrivado(Map<String, dynamic> m) => ElementoChat(
        TipoElemento.privado,
        m['de'] as String,
        m['texto'] as String,
        para: m['para'] as String,
        fecha: (m['fecha'] as num).toInt(),
      );
}

class PantallaChat extends StatefulWidget {
  final WebSocket ws;
  final String usuario;
  final String conversacion;

  const PantallaChat({super.key, required this.ws, required this.usuario, required this.conversacion});

  @override
  State<PantallaChat> createState() => _PantallaChatState();
}

class _PantallaChatState extends State<PantallaChat> {
  final List<ElementoChat> _elementos = [];
  final _texto = TextEditingController();
  final _para = TextEditingController();
  final _scroll = ScrollController();
  late final StreamSubscription<dynamic> _suscripcion;
  bool _conectado = true;

  @override
  void initState() {
    super.initState();
    // Todo lo que llega del servidor pasa por _recibir
    _suscripcion = widget.ws.listen(_recibir, onDone: _cerrado, onError: (_) => _cerrado());
    _enviar({'tipo': 'UNIRSE', 'usuario': widget.usuario, 'conversacion': widget.conversacion});
  }

  void _enviar(Map<String, dynamic> datos) {
    if (_conectado) widget.ws.add(jsonEncode(datos));
  }

  void _recibir(dynamic datos) {
    final m = jsonDecode(datos as String) as Map<String, dynamic>;
    final nuevos = <ElementoChat>[];
    switch (m['tipo']) {
      case 'HISTORIAL':
        for (final x in m['mensajes'] as List<dynamic>) {
          nuevos.add(ElementoChat.desdeMensaje(x as Map<String, dynamic>));
        }
        if (nuevos.isEmpty) {
          nuevos.add(const ElementoChat(TipoElemento.sistema, '', 'No hay mensajes anteriores'));
        }
      case 'MENSAJE':
        nuevos.add(ElementoChat.desdeMensaje(m));
      case 'PRIVADO':
        nuevos.add(ElementoChat.desdePrivado(m));
      case 'ERROR':
        nuevos.add(ElementoChat(TipoElemento.error, '', '${m['codigo']}: ${m['detalle']}'));
      default:
        nuevos.add(ElementoChat(TipoElemento.sistema, '', datos));
    }
    if (!mounted) return;
    setState(() => _elementos.addAll(nuevos));
    _bajarDelTodo();
  }

  void _cerrado() {
    if (!mounted) return;
    setState(() {
      _conectado = false;
      _elementos.add(const ElementoChat(TipoElemento.sistema, '', 'Conexion cerrada. Vuelve atras para reconectar.'));
    });
    _bajarDelTodo();
  }

  void _enviarTexto() {
    final texto = _texto.text.trim();
    if (texto.isEmpty) return;
    final para = _para.text.trim();
    if (para.isEmpty) {
      _enviar({'tipo': 'ENVIAR', 'conversacion': widget.conversacion, 'texto': texto});
    } else {
      _enviar({'tipo': 'PRIVADO', 'para': para, 'texto': texto}); // reto: chat privado
    }
    _texto.clear();
  }

  void _bajarDelTodo() {
    WidgetsBinding.instance.addPostFrameCallback((_) {
      if (_scroll.hasClients) {
        _scroll.animateTo(_scroll.position.maxScrollExtent,
            duration: const Duration(milliseconds: 200), curve: Curves.easeOut);
      }
    });
  }

  @override
  void dispose() {
    _suscripcion.cancel();
    widget.ws.close();
    _texto.dispose();
    _para.dispose();
    _scroll.dispose();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) {
    return Scaffold(
      appBar: AppBar(
        title: Text('#${widget.conversacion}'),
        actions: [
          Padding(
            padding: const EdgeInsets.only(right: 16),
            child: Center(child: Text(widget.usuario)),
          ),
        ],
      ),
      body: Column(
        children: [
          Expanded(
            child: ListView.builder(
              controller: _scroll,
              padding: const EdgeInsets.all(12),
              itemCount: _elementos.length,
              itemBuilder: (context, i) => _Burbuja(elemento: _elementos[i], yo: widget.usuario),
            ),
          ),
          SafeArea(
            top: false,
            child: Padding(
              padding: const EdgeInsets.fromLTRB(8, 4, 8, 8),
              child: Row(
                children: [
                  SizedBox(
                    width: 90,
                    child: TextField(
                      controller: _para,
                      decoration: const InputDecoration(hintText: 'para', isDense: true),
                    ),
                  ),
                  const SizedBox(width: 8),
                  Expanded(
                    child: TextField(
                      controller: _texto,
                      enabled: _conectado,
                      textInputAction: TextInputAction.send,
                      onSubmitted: (_) => _enviarTexto(),
                      decoration: const InputDecoration(hintText: 'Escribe un mensaje', isDense: true),
                    ),
                  ),
                  IconButton(
                    onPressed: _conectado ? _enviarTexto : null,
                    icon: const Icon(Icons.send),
                  ),
                ],
              ),
            ),
          ),
        ],
      ),
    );
  }
}

class _Burbuja extends StatelessWidget {
  final ElementoChat elemento;
  final String yo;

  const _Burbuja({required this.elemento, required this.yo});

  static String _hora(int? ms) {
    if (ms == null) return '';
    final d = DateTime.fromMillisecondsSinceEpoch(ms);
    return '${d.hour.toString().padLeft(2, '0')}:${d.minute.toString().padLeft(2, '0')}';
  }

  @override
  Widget build(BuildContext context) {
    final colores = Theme.of(context).colorScheme;
    final e = elemento;

    if (e.tipo == TipoElemento.sistema || e.tipo == TipoElemento.error) {
      return Padding(
        padding: const EdgeInsets.symmetric(vertical: 6),
        child: Text(
          e.texto,
          textAlign: TextAlign.center,
          style: TextStyle(
            fontStyle: FontStyle.italic,
            color: e.tipo == TipoElemento.error ? colores.error : colores.outline,
          ),
        ),
      );
    }

    final esMio = e.autor == yo;
    final esPrivado = e.tipo == TipoElemento.privado;
    final fondo = esPrivado
        ? Colors.purple.shade100
        : (esMio ? colores.primaryContainer : Colors.grey.shade200);
    final cabecera = esPrivado ? '${e.autor} → ${e.para} (privado)' : e.autor;

    return Align(
      alignment: esMio ? Alignment.centerRight : Alignment.centerLeft,
      child: Container(
        margin: const EdgeInsets.symmetric(vertical: 4),
        padding: const EdgeInsets.symmetric(horizontal: 12, vertical: 8),
        constraints: BoxConstraints(maxWidth: MediaQuery.of(context).size.width * 0.75),
        decoration: BoxDecoration(color: fondo, borderRadius: BorderRadius.circular(14)),
        child: Column(
          crossAxisAlignment: CrossAxisAlignment.start,
          children: [
            Text(cabecera, style: const TextStyle(fontWeight: FontWeight.bold, fontSize: 12)),
            const SizedBox(height: 2),
            Text(e.texto),
            const SizedBox(height: 2),
            Text(_hora(e.fecha), style: TextStyle(fontSize: 10, color: colores.outline)),
          ],
        ),
      ),
    );
  }
}
