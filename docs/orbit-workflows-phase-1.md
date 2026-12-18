# Orbit Workflows: fase 1

Abre Intelligence → Workflows. La simulación no usa proveedores durante la ejecución. Para planificación o ejecución real, selecciona Pruebas con API o Producción, configura las credenciales privadas de ese entorno, elige la IA planificadora y asigna modelos a cada bloque de IA. Ejecuta el plan tras revisarlo. Los únicos servicios de ejecución son OpenRouter y búsqueda pública de Tavily; no hay scripts arbitrarios, URLs configurables, escritura a servicios externos ni ejecución nocturna.

El grafo admite hasta doce pasos y dependencias acíclicas. Las columnas muestran niveles de dependencia y sus etapas, los enlaces están nombrados en cada tarjeta y el orden entre pasos hermanos puede cambiarse manteniendo pulsado su asa. Editar un bloque permite elegir los pasos que le entregan datos. Fija una salida para repetir sus descendientes. Los resultados de cada entorno son independientes y se guardan solo en el dispositivo. El bloque de transformación admite operaciones locales predefinidas sin I/O; no evalúa JavaScript ni código de los modelos.

El almacenamiento local de flujos está en una base separada de Room y excluida de respaldos; las credenciales se cifran con Android Keystore y se guardan fuera de los respaldos. El motor funciona solo mientras la pantalla sigue activa. El servicio remoto, eventos y Turno nocturno son Fase 2.
