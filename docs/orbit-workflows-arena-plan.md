# Orbit Workflows y Orbit Arena — plan técnico
Estado: propuesta del editor genérico Workflows/Arena. Code Studio Pro incorpora la implementación candidata de ModelExecutor y un workflow especializado secuencial de programación, reutilizable por Workflows. El editor general y Arena aún no se han implementado. Ver [Code Studio Pro](orbit-code-studio-phase-2.md).

## Decisiones comunes
- Reutilizar OrbitContainer, OpenRouterClient, GeminiAiService, OrbitModelPicker y el sistema de diseño Atelier. No crear otro cliente HTTP ni otra bóveda de llaves.
- Introducir una fachada ModelExecutor con petición (modelo, prompt, historial explícito, temperatura, límite de tokens, capacidades requeridas) y resultado (modelo solicitado, modelo devuelto si está disponible, texto, uso, coste, estado). Mantener los respaldos identificados y no sustituir silenciosamente el modelo de una batalla.
- No inyectar memoria global ni historial de chat por defecto. Permitir contexto explícito y mostrar qué contenido se envía a cada proveedor.
- Persistencia local primero: entidades Room separadas, migración no destructiva y repositorios. Sincronización Firestore optativa en una fase posterior, con reglas por propietario.
- Ejecuciones en primer plano inicialmente; coroutines estructuradas, timeout por paso, cancelación de HTTP, estados persistidos, reintentos explícitos y límites de concurrencia. Al cerrar o morir el proceso, marcar ejecuciones interrumpidas, no afirmar que siguen trabajando.
- Antes de ejecutar, mostrar modelos, número de llamadas, presupuesto estimado y límite de tokens; parar al alcanzar el límite configurable. Uso real cuando el proveedor lo informa; estimaciones etiquetadas, sin garantía de coste exacto.

## Workflows
### MVP
Editor de pasos ordenados, no editor DAG todavía. Un workflow tiene nombre, descripción, entradas de texto, lista de pasos y presupuesto. Cada paso tiene modelo, instrucción, entradas referenciadas, salida con nombre, parámetros, política de error y límite.
Plantillas: investigar > redactar > revisar; traducir > corregir; idea > brief > composición.
Ejemplo: paso 1 genera un informe con {{input.topic}}; paso 2 usa {{steps.research.output}}; paso 3 revisa la salida del paso 2. Las referencias son interpolación de datos, no código arbitrario. Validar variables, referencias hacia atrás, tamaño de contexto, capacidades y credenciales antes de iniciar.
Entidades WorkflowDefinition, WorkflowStep, WorkflowRun, StepRun. Estados queued/running/succeeded/failed/cancelled/interrupted. Guardar salida parcial y resultado por paso; reintentar un paso fallido sin repetir los que ya finalizaron, invalidar resultados posteriores al cambiar una entrada.
UI: biblioteca, editor, previsualización del presupuesto y ejecución con timeline, modelo por paso, salida editable/copiable y uso. Navegación desde Intelligence Lab inicialmente. No ejecutar herramientas con efectos externos sin aprobación expresa. Tavily será un paso opcional específico, con presupuesto y registro separados; no afirmar que un LLM investigó la web si no tiene fuentes.
### Fase 2
Ramas paralelas acotadas, uniones, condiciones declarativas, editor visual DAG con detección de ciclos, exportación/importación JSON versionada, almacenamiento de versiones. Ejecutar en segundo plano solo con mecanismo Android apropiado y autorización, no en MVP.
### Aceptación MVP
- Tres modelos seleccionables ejecutan tres pasos secuenciales usando salidas anteriores.
- Cancelación y fallo de paso no disparan pasos posteriores; reintento conserva pasos válidos.
- Presupuesto y uso visibles; workflow reabrible; resultado exportable.
- Pruebas unitarias con ejecutor falso para interpolación, errores, cancelación, límites y persistencia.

## Arena
### MVP
Dos modelos elegidos de un catálogo compatible con texto. Opción de elegir ambos o sortear de una lista aprobada. Mismo prompt, contexto, herramientas desactivadas y parámetros equivalentes cuando se admitan. Solicitudes independientes y concurrentes; no compartir respuestas. Sin respaldos automáticos no identificados; router automático excluido inicialmente o identidad verificada.
Asignación aleatoria A/B por batalla, no mostrar nombres, costes, tiempos o razonamiento hasta votar. Para reducir pistas, mostrar respuestas completas juntas; no prometer anonimato perfecto (el contenido puede revelar identidad). Permitir voto A, B, empate o ambas malas; omitir/invalidar batalla si una llamada falla. Guardar una decisión por battleId mediante transacción.
Entidades ArenaBattle, ArenaResponse, ArenaVote y ArenaRating. Guardar modelos solicitados/resueltos, semilla/asignación, prompt, configuración, resultados, uso y decisión. Ranking local personal, no global. Elo inicial 1500, K=32, victoria 1, empate 0.5, derrota 0; ambas malas se registra sin Elo. Mostrar votos y número de batallas, separar por modelo/versiones y advertir que pocas muestras no prueban superioridad. Guardar votos como fuente de verdad y reconstruir ranking de forma determinista.
UI: battle setup, A/B en tarjetas o pestañas en móvil, voto, revelación de identidad, ranking, historial. No cargar memoria ni títulos inteligentes en batallas.
### Fase 2
Categorías (programación, escritura, razonamiento), emparejamiento equilibrado, filtros por coste, exportación de resultados, pruebas ciegas repetidas y métricas de latencia/coste después de votar. Ranking comunitario solo como proyecto posterior con backend, antiabuso, consentimiento, moderación y privacidad.
### Aceptación MVP
- A/B reciben exactamente el mismo prompt, orden aleatorio verificable en tests y nombres ocultos antes de votar.
- Una batalla incompleta no puede alterar el ranking; un voto no puede contarse dos veces.
- Elo determinista, empate y ambas malas correctos; ranking persiste tras reinicio.

## Orden recomendado de entrega
1. Compilar y probar los cambios actuales de main; desplegar reglas Firestore pendientes si corresponde.
2. ModelExecutor común, contratos, tests y presupuesto.
3. Arena MVP (dos ejecuciones paralelas, voto y ranking local) para validar la infraestructura.
4. Workflows MVP (secuencias, referencias, persistencia y recuperación).
5. Integrar navegación, revisión de accesibilidad, pruebas con APIs reales y regresión.
6. Fases avanzadas solo después de comprobar los MVP. No introducir dependencias de backend, ejecución autónoma de herramientas, ranking público ni grafo visual antes de tiempo.

