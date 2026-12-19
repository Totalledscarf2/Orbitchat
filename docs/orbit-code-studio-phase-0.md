# Code Studio — fase 0: estabilización y migración de datos

Estado: implementación candidata en revisión; no es una migración completada en producción.

## Qué cambia

- Base Room dedicada `orbit_code_studio.db`: metadatos del proyecto, revisiones ordenadas y registro de migración. El HTML se guarda en archivos privados por SHA-256, por propietario. Las escrituras de contenido son atómicas; los metadatos se publican en transacción.
- El JSON de DataStore anterior se copia a `files/code_studio_v1/legacy_backup.json`, se verifica y se importa una sola vez. No se elimina el DataStore anterior. Una entrada ilegible detiene la importación en lugar de omitirla silenciosamente.
- Los registros antiguos no tenían propietario verificable. Se recuperan como datos locales de invitado. Una acción explícita permite copiar esos proyectos a la cuenta activa sin eliminar los originales. No hay subida automática de datos antiguos al primer usuario que inicie sesión.
- La colección `users/{uid}/code_apps_v2/{id}` contiene una cabecera y fragmentos inmutables de contenido bajo `chunks`. El manifiesto enlaza el HTML actual y cada revisión, con hash de contenido. La cabecera se actualiza por transacción comparando la versión remota base; las revisiones que no cambian reutilizan fragmentos.
- Se mantiene la lectura de `code_apps` antigua; no se sobrescribe ni se recorta. El nuevo formato tiene un límite explícito de 128 fragmentos de 180 KB por objeto; si no cabe, el proyecto permanece íntegro localmente y muestra un error de sincronización.
- Cambios y borrados pendientes sobreviven al proceso. Los borrados v2 usan una marca de eliminación para evitar resurrección del documento antiguo. Si hay divergencia remota, el guardado local se conserva y se muestra el conflicto. No hay fusión automática.
- Preview: origen aislado por cuenta/proyecto, bloqueo de navegación y recursos externos, sin descargas ni accesos a archivos, cierre de WebView al eliminar la vista. El localStorage del origen anterior no se traslada.
- Restaurar una versión crea una revisión nueva, sin borrar historial. Las ediciones comprueban que su snapshot base no cambió.

## Despliegue y validación

1. Ejecutar el flujo de CI de la PR, incluidas las pruebas Room/Robolectric y las del editor. Ejecutar las pruebas de reglas con Firebase Emulator (incluidas en `firestore.test.js`).
2. Probar en Android una actualización desde una instalación con proyectos existentes, historial de más de diez versiones, Unicode, archivos muy grandes, cierre forzado durante guardado, cambio de cuenta y recuperación explícita.
3. Probar creación, iteración, cancelación previa al commit, edición, restauración, duplicación, transición sin red, Gemini/OpenRouter (incluyendo salida truncada), y dos dispositivos editando el mismo proyecto.
4. Probar aislamiento de localStorage por cuenta y proyecto, descargas, navegación, red y acceso a orígenes nativos. Verificar destrucción de WebView. 
5. Desplegar las reglas de Firestore v2 **antes** de distribuir el APK. Hasta entonces, la app conserva el almacenamiento local y lee el formato antiguo en modo de recuperación; los cambios nuevos quedan pendientes. No hay despliegue automático de reglas desde esta rama.
6. Validar la sincronización en un entorno de prueba y una cuenta de prueba antes de distribuir a producción. Mantener los respaldos originales durante la ventana de migración.

## Limitaciones de la candidata

- El cliente antiguo puede modificar su colección después de migrar; se conserva esa colección, se detecta la divergencia y se informa. No se promete compatibilidad de escritura bidireccional ni se recomienda volver al APK anterior.
- No se ha incorporado todavía una UI completa para comparar y resolver conflictos; se conserva la copia local pendiente, la edición remota y el respaldo anterior. Reintentar no fuerza una sobrescritura.
- Los fragmentos sin referencia, lápidas y archivos locales históricos no se eliminan automáticamente: se requiere una política de limpieza verificada para no borrar el único respaldo. Una eliminación lógica oculta el proyecto, no representa purga física del historial/respaldo.
- La lectura del catálogo remoto todavía materializa los proyectos completos; paginación y limpieza siguen pendientes.
- El historial ya truncado por versiones publicadas previamente no puede reconstruirse si no existe una copia local o de respaldo. No se elimina ningún respaldo antiguo para ocultar esa limitación.
- Las pruebas con proveedores reales, emulador de Firestore y APK instalado son requisitos de salida, no resultados que se puedan dar por hechos.
