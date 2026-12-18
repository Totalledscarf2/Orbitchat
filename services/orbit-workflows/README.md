# Servicio nocturno de Orbit Workflows

Servicio autohospedado de un solo propietario, sin dependencias Python externas. Ejecuta solamente grafos declarativos de IA, Tavily (búsqueda pública), condiciones, transformaciones acotadas, subflujos y pausas de aprobación. No acepta comandos, direcciones arbitrarias ni acciones de escritura a otros servicios.

## Puesta en marcha por el propietario

1. Prepara una máquina Linux que quede encendida y un directorio persistente privado para la base. Usa una cuenta de servicio dedicada, sin acceso a datos ajenos. Todo quien tenga el token del servicio podrá leer el historial; crea una instancia por propietario.
2. Configura fuera del repo un token aleatorio URL-safe de 32 caracteres o más en `ORBIT_SERVER_TOKEN`, y conserva el token como una contraseña. `ORBIT_DB` debe apuntar al directorio persistente. Guarda las variables de entorno en un gestor de secretos o en un archivo accesible solo a la cuenta del servicio. Las llaves y el secreto de webhooks no se copian de Android.
3. Para habilitar proveedores, configura `ORBIT_OPENROUTER_KEY`, `ORBIT_TAVILY_KEY` y `ORBIT_CALL_RESERVES` (un objeto JSON que asigna un máximo conservador en millonésimas de USD por intento a cada modelo permitido y a `_tavily`). Usa también límites en las propias cuentas de proveedor. La reserva de Orbit es una barrera operativa, no una garantía sobre facturación externa. Vacío exige usar solo acciones locales.
4. Ejecuta `python3 api.py` desde este directorio, bajo un supervisor y con **una instancia por volumen**. Escucha solo en 127.0.0.1:8787 por defecto. Para conectarte desde Android pon delante un proxy HTTPS autenticado por TLS, con límite de cuerpo de 64 KiB, límites de tasa y sin registros de cabeceras o cuerpos. No expongas contra Internet el servidor HTTP de desarrollo. Exige que el proxy conserve los caminos /v1/; la app se conecta a un origen, no a una ruta.
5. En Orbitchat, **Intelligence → Workflows → Turno nocturno y versiones → Conexión**, guarda ese origen HTTPS y el token del servicio. Guarda una revisión en **Versiones** y programa la ejecución en **Turno nocturno**. No es necesario dejar la app abierta. Usa **¿Qué hicimos esta noche?** para consultar la actividad real desde las 20:00 locales.

Sin un servicio configurado no hay ejecución nocturna. El APK no contiene llaves del servicio ni despliega servidores.

## Grafos y versiones

JSON canónico con `schemaVersion`, `title` y `nodes`, sin secretos ni datos ejecutados. Cada revision recibe su SHA-256 y queda inmutable. La app carga, compara, importa y exporta revisiones. Para volver atrás carga la anterior y crea un turno nuevo; las ejecuciones ya encoladas conservan su revisión. Un nodo `SUBFLOW` usa el SHA completo de otro grafo en `instruction`; se ejecuta con la entrada de sus dependencias y devuelve el conjunto de sus salidas terminales. Hasta tres niveles y 36 pasos expandidos. Un nodo `APPROVAL` conserva su entrada como salida y pausa la corrida hasta que el dueño aprueba o vence su ventana. El lienzo local solo restaura bloques de Fase 1.

## Webhooks

Configura `ORBIT_HOOK_SECRETS` como JSON con un secreto aleatorio independiente por identificador de fuente, y habilita explícitamente esa fuente/tipo para una revisión y una reserva. Un adaptador de la plataforma que emite el evento debe enviar `POST /v1/hooks/<fuente>` con JSON `{"type":"file.created","id":"identificador-estable","summary":"Datos mínimos del evento"}`. Admite también `status.changed` y `webhook`. Usa `X-Orbit-Timestamp` como segundos Unix y `X-Orbit-Signature: sha256=<hex>` como HMAC-SHA256 con el secreto, sobre el timestamp ASCII, un punto y los bytes exactos del cuerpo. Ventana de cinco minutos; cada ID se admite una sola vez por fuente y tipo. El emisor debe conservar ese ID si reintenta. No hay polling de proveedores ni adaptadores específicos instalados automáticamente.

## Recuperación, privacidad y verificación

SQLite guarda cola, ejecuciones, aprobaciones y registros. Ante 429 o 503 reintenta con espera creciente y vuelve a reservar; no repite una llamada cuyo resultado y costo puedan ser inciertos tras una pérdida de conexión o reinicio. En cada paso el informe indica estado, entradas, salidas, modelo confirmado y costo cuando el proveedor lo reporta. No hay llamadas en vivo en pruebas: `python3 -m unittest -v`. Restringe quién puede leer el archivo de datos y define cuánto tiempo conservas las ejecuciones y sus salidas; este servidor no sincroniza con Firestore y no borra automáticamente esos datos.
