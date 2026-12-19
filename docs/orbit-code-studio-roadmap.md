# Orbit Code Studio — hoja de ruta de desarrollo

Estado: roadmap condensado. Las tres fases tienen implementaciones candidatas. La fase 0 y Code Studio 2.0 pasaron CI; las comprobaciones de aceptación, nueva CI de Code Studio Pro y despliegue de Firebase siguen siendo requisitos de publicación.

## Fase 0 — Estabilización y datos

Implementación candidata y condiciones de despliegue: [fase 0](orbit-code-studio-phase-0.md). La fase no se considera cerrada hasta validar APK, migración, reglas y pruebas manuales.

- Verificar creación, iteración, cancelación antes del guardado, catálogo, preferencias por proyecto, duplicación, búsqueda, edición, deshacer/rehacer y métricas.
- Ejecutar pruebas unitarias, instrumentadas y manuales con Gemini y OpenRouter. Comprobar pérdida de conexión, límites de contexto/salida, respuesta truncada y errores de sincronización.
- Aislar el origen y almacenamiento web de cada proyecto; bloquear red y accesos nativos por defecto. Comprobar que la WebView se destruye correctamente. El cambio de origen no migra el localStorage antiguo.
- Migrar CodeAppsLocalStore de un único JSON en DataStore a repositorios de proyectos, revisiones y archivos persistidos por separado (Room + almacenamiento privado de archivos). Identificar propietario local/cuenta, preservar todas las revisiones, importar el formato antiguo idempotentemente, verificar hashes y dejar respaldo antes de finalizar la migración.
- Sustituir el documento de Firestore que contiene código y versiones recortadas por metadatos + contenido por revisión, con sincronización incremental y conflictos explícitos. Nunca truncar ni eliminar código sin informar. Mantener compatibilidad con el formato anterior durante la migración.

Criterio de salida: APK validado; pruebas de regresión pasan y ningún proyecto existente se pierde al migrar ni al cancelar una generación.

## Fase 1 — Code Studio 2.0 (fases originales 1, 2 y 3)

Implementación candidata: [fase 1 unificada](orbit-code-studio-phase-1.md).

### Módulo A — Code Studio Agent y proyectos multifichero (grandes 1 y 2)

- Añadir conversación independiente por proyecto, con turnos, instrucciones, plan de tareas, historial y contexto limitado/seleccionable.
- Crear modelo ProjectFile con rutas relativas normalizadas, MIME, texto/binario, hash y revisión. Validar rutas, tamaños y archivos; impedir traversal, enlaces simbólicos y ejecutables nativos.
- Migrar cada app HTML existente a un proyecto con index.html sin alterar contenido. Admitir HTML, CSS, JS, JSON, SVG y assets privados. MVP sin npm, Node ni ejecución de shell.
- Añadir explorador de archivos, editor por pestañas y operaciones de crear, renombrar y eliminar. Preview resuelve recursos del proyecto desde origen local aislado, no mediante file://.
- El agente produce operaciones estructuradas (crear, actualizar, eliminar) en vez de una única página; validar manifiesto antes de aplicar.

Criterio de salida: generar, abrir, editar, guardar y reabrir un proyecto con index.html, styles.css y app.js; migrar una app antigua; el contexto de un proyecto no aparece en otro.

### Módulo B — Parches y Code Doctor (grandes 3 y 5)

- Cambios propuestos por archivo, diff unificado, vista previa, aceptar/rechazar individualmente o en conjunto, guardado transaccional con hash base y control de concurrencia.
- Consola de errores, advertencias y eventos con archivo/línea, inspección HTML/CSS/JS y validación previa a la aplicación. Pruebas de humo en sandbox aislado.
- Reparación asistida limitada: proponer, validar y mostrar diff; conservar último snapshot funcional. No usar eval, shell ni instalar dependencias arbitrariamente. Restauración explícita.
- Gestionar respuestas demasiado largas mediante selección de archivos y parches, no truncado silencioso.

Criterio de salida: modificar un solo archivo sin cambiar los demás; rechazar parches obsoletos, incompletos o inseguros; recuperar el proyecto tras un fallo.

### Módulo C — Preview Studio, editor visual y Atelier Design System (grandes 8, 4 y 9)

- Preview móvil/tablet/escritorio, pantalla completa y controles de recarga, zoom y estado. Presets de viewport verificables.
- Modo inspección DOM local: seleccionar elemento, mostrar selector/atributos y enviarlo al agente con contexto mínimo. El código generado no puede invocar funciones nativas ni leer credenciales.
- Previsualizar y aprobar los parches visuales; destacar cambios sin modificar el original.
- Transformar las estéticas de Atelier en tokens CSS, temas y componentes accesibles; versionar kits y permitir conservar el diseño al regenerar.
- Red desactivada por defecto; cualquier excepción futura requiere autorización por proyecto/origen, controles de privacidad y revisión de seguridad. Evitar puentes JavaScript privilegiados.

Criterio de salida: seleccionar un elemento, modificarlo aisladamente y revisar el resultado en varios viewports; cambiar tema sin romper funcionalidad; superar pruebas de aislamiento.

## Fase 2 — Code Studio Pro (fases originales 4 y 5)

Implementación candidata: [fase 2 unificada](orbit-code-studio-phase-2.md).

### Módulo A — GitHub y publicación (grandes 7 y 10)

- Importar repositorios web compatibles como snapshot, autenticación mediante mecanismo oficial con permisos mínimos, ramas y commits explícitos. Vista previa del diff antes de cualquier escritura remota; PR como opción preferente.
- Exportar ZIP con rutas seguras, manifiesto y recursos; importar el ZIP sin traversal ni descompresión excesiva. PWA instalable (manifest, iconos y service worker cuando corresponda), pruebas offline.
- Publicación opcional mediante un proveedor compatible, previa confirmación del destino y contenido público. No exportar secretos ni memoria. APK nativo fuera del MVP: requiere toolchain de compilación, firma y entorno aislado adicionales.

Criterio de salida: importar, editar y exportar un repositorio de prueba; crear commit/PR con consentimiento; exportar ZIP/PWA reproducible e instalar una PWA de prueba.

### Módulo B — Desarrollo multiagente y Orbit Workflows (grande 6)

- Reutilizar el ModelExecutor y contratos del plan de Orbit Workflows: roles de planificador, programador y revisor, selección independiente de modelos y presupuestos por tarea.
- Encadenar plan -> parche -> revisión -> pruebas -> aprobación. Salidas estructuradas y referencias explícitas; el revisor no puede aplicar cambios sin aprobación.
- Ejecuciones cancelables y persistentes con estados y reintentos de pasos. Mostrar coste estimado/real cuando exista, modelos solicitados/resueltos y límites de contexto. No afirmar que una ejecución sigue si el proceso termina.
- Integración posterior con Workflows mediante pasos de Code Studio que reciben un snapshot de proyecto y devuelven una propuesta de cambios.

Criterio de salida: un flujo de tres modelos produce y revisa un parche; el usuario lo aprueba antes de guardar; un fallo o cancelación no altera el snapshot previo.

## Dependencias y definición de terminado

Fase 0 -> Fase 1 (A -> B -> C) -> Fase 2 (A -> B). Los prototipos visuales pueden adelantarse, pero no se publicarán antes de estabilizar sus dependencias. Cada fase exige tests, compatibilidad de datos, revisión de seguridad, documentación de limitaciones y validación Android. La integración GitHub/publicación y el multiagente implican permisos, cuotas y servicios externos; no se activarán silenciosamente.

Referencia: [Orbit Workflows y Arena](orbit-workflows-arena-plan.md).

