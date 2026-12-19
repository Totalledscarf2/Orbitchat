# Code Studio 2.0 — fase 1 unificada

Rama candidata sobre fase 0. Incluye las fases originales 1, 2 y 3. La fase 2 (GitHub, publicación, multiagente y Workflows) se mantiene fuera de este cambio.

## Alcance de la implementación

- Cada proyecto conserva index.html y archivos adicionales con rutas lógicas validadas y MIME inferido. HTML/CSS/JS/MJS/JSON/SVG/TXT/MD se editan como texto; PNG/JPG/WEBP/GIF/ICO se importan como recursos binarios. El explorador permite crear, renombrar, eliminar, importar y editar archivos; los cambios y restauraciones crean snapshots completos, conservando el historial. Los archivos adicionales se guardan como blobs privados verificados por hash, sin una nueva migración destructiva de Room. Firestore v2 usa referencias por archivo y conserva la lectura de manifiestos anteriores.
- La conversación y las instrucciones del agente pertenecen al proyecto. La selección de contexto e inclusión del historial se eligen por proyecto. El modelo recibe únicamente archivos de texto seleccionados, listado de rutas, instrucciones y el historial si se habilita. No se añaden memorias globales a este contexto ni se exportan imágenes al modelo. El historial, plan, propuestas pendientes y decisiones se guardan con el proyecto. El agente devuelve operaciones create/update/delete en JSON; para proyectos nuevos se crea el snapshot inicial, para iteración se guarda una propuesta antes de modificar código.
- La revisión muestra diff de cada archivo, permite seleccionar subconjuntos, aprobar, descartar y ejecutar una prueba en otro origen sandbox. Se comprueba un hash del snapshot base antes de aplicar y el callback de persistencia comprueba la versión local completa. Restaurar conserva todos los archivos de la revisión.
- Code Doctor muestra comprobaciones de HTML, JSON, referencias locales/externas y mensajes de ejecución (errores/advertencias con origen y línea). Una reparación es una propuesta revisable, no una modificación automática. No hay ejecución de shell, npm, eval de código generado fuera de WebView ni un compilador general de JavaScript/CSS; las comprobaciones estáticas son parciales.
- Preview Studio ofrece presets de 390/768/1280 px, ancho CSS observado, recarga, zoom y pantalla completa. Sirve archivos únicamente desde el origen HTTPS sintético de la cuenta/proyecto; los recursos externos y accesos nativos permanecen bloqueados. El inspector DOM permite seleccionar un elemento y preparar un prompt con selector/etiqueta/id/clases. No usa puente JavaScript nativo y no envía el contenido hasta que el usuario pulse enviar.
- Atelier genera una hoja versionada con tokens CSS y clases de componentes. Los proyectos nuevos que heredan la estética reciben automáticamente el kit. En proyectos existentes se propone un parche revisable; actualizar el kit conserva los archivos que no se modifican.

## Límites y decisiones

- Hasta 64 archivos, 1 MB por archivo y 5 MB de contenido por snapshot; si el límite se supera se rechaza el cambio local explícitamente. Los proyectos antiguos siguen siendo legibles (incluso si superan el límite), pero un cambio debe respetarlo. Las imágenes se validan por tipo y tamaño; SVG se trata como texto. No hay ejecutables, proyectos nativos ni dependencias remotas.
- Las carpetas son rutas virtuales; no hay directorios vacíos ni movimiento masivo. Renombrar un archivo no reescribe referencias automáticamente: Code Doctor puede señalar referencias rotas.
- El diff usa prefijo/sufijo comunes con contexto; no es un motor Myers/LCS ni permite aplicar hunks sueltos. La selección es por archivo. El inspector genera contexto para la IA, no arrastra ni redimensiona elementos visualmente.
- La prueba de candidato es manual y está separada del almacenamiento de la vista previa principal. No se ejecuta automáticamente código no aprobado. El preview no promete reproducir exactamente todos los navegadores ni todos los tamaños físicos.
- La exportación HTML solo se ofrece si el proyecto contiene exclusivamente index.html; la exportación de árboles/ZIP/PWA, GitHub y publicación quedan en fase 2.
- Editar un proyecto requiere un proveedor que pueda devolver JSON completo. Si la respuesta está truncada, el contexto supera el límite, la propuesta queda obsoleta o la ruta es inválida, no se aplican los cambios. Para reducir contexto puede desactivarse el historial o seleccionar menos archivos.
- Las reglas de Firestore de fase 0 siguen siendo requisito para sincronizar; no se han desplegado desde esta rama. No publicar el APK hasta validar la prueba de actualización desde versiones anteriores.

## Validación requerida

CI: pruebas de almacenamiento heredado y multifichero, aislamiento de cuentas, propuesta selectiva, hash obsoleto, ruta insegura, truncamiento, tipos binarios, viewport y diagnóstico. Prueba Android real: crear HTML/CSS/JS con recursos, importación PNG, ejecución de JS local y CSS, diagnóstico de errores, bloqueo de red y acceso a archivos, inspector, preview de candidato, restauración completa, y dos cuentas. Probar generación y revisión con Gemini y OpenRouter; validar Firestore con Emulator y reglas desplegadas en entorno de prueba.

Esta documentación describe el alcance de la candidata; una compilación exitosa no sustituye las comprobaciones manuales de seguridad, proveedores, vista previa ni migración real.
