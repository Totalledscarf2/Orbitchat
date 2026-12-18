# Orbitchat 1.1 · candidata de lanzamiento

Esta rama privada parte de main en `a7ba122f`. El primer corte incorpora la marca Orbitchat, el encabezado compacto de Llaves y el versionado de candidata (1.1.0-rc.1, código 5) sin cambiar el identificador de aplicación. El workflow prueba la app y verifica un binario de release **sin firma**; no publica un instalador.

## Integración, en orden
1. **Chat y catálogo.** Comparar PR #2 y #7 con el chat actual de main. Conservar streaming, ramas y títulos ya presentes. Validar la recuperación tras interrupción, la edición, el contexto adaptativo, la selección exacta del modelo y que regenerar no borre la respuesta anterior si falla.
2. **Atelier.** Portar la separación ya probada en la rama del Laboratorio: Atelier crea estéticas de cero y Estilo permite edición, refinado y fusión. Integrar el trabajo posterior de Atelier cuando esté revisado; comprobar catálogos, estéticas guardadas, pantallas estrechas y teclado en 4 Colours.
3. **Code Studio.** Integrar las fases de los PR #4–#6 en orden y reconciliar sus pantallas con #7. Probar migración de proyectos con datos desechables, uso como invitado/con sesión, permisos y reglas de Firestore en staging. Los flujos de GitHub no deben publicar ni escribir sin confirmación del usuario. No asumir que un APK de CI autoriza despliegues externos.

## Antes de distribuir
- Identificar la versión instalada y comparar su firma con la candidata. No recomendar desinstalar para resolver una incompatibilidad. Validar actualización y conservación de datos con una instalación de prueba; si la firma previa es irrecuperable, requerir un respaldo/restauración verificado o una instalación de QA aparte, no fingir una actualización.
- Mantener la clave de distribución fuera del repositorio, del APK de pruebas y de sus logs. Revisar código de versión contra la última compilación realmente distribuida.
- Probar en Android: chat, cancelación/regeneración, Atelier/Laboratorio, Spotify, Code Studio y restauración de datos. Registrar SHA, pruebas y bloqueos reales. No fusionar ni publicar desde esta rama sin decisión de lanzamiento.
