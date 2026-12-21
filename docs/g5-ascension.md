# Orbit G5 Ascension

## Uso

En Intelligence, abre Orbit G5 para activar un perfil y elige Ascension para configurar el estilo, comparar respuestas y consultar el consumo. El modelo base se elige en el catálogo existente. La configuración y los perfiles se guardan por cuenta en el dispositivo.

Studio conserva hasta cinco versiones por perfil. Las fuentes extensas se recortan a 48.000 caracteres durante la ejecución y se conserva el texto original para editarlo. Las instrucciones de herramientas de la fuente no habilitan herramientas adicionales.

Lab y Arena realizan dos solicitudes al modelo seleccionado. Arena oculta la asignación hasta votar. La estimación de coste usa precios de OpenRouter y límites de salida. El coste real puede variar. Los modelos integrados sin tarifa conocida no se admiten en pruebas con presupuesto. El enrutamiento adaptativo es opcional, solo considera un modelo alternativo de OpenRouter cuando el modelo base también pertenece a OpenRouter para solicitudes largas sin adjuntos y respeta el presupuesto estimado.

Para usar Ollama o llama.cpp, configura un servidor compatible con `/v1/chat/completions` y streaming SSE en la pestaña Local. Escribe su nombre de modelo y una dirección privada accesible desde Android. En el teléfono, localhost se refiere al propio teléfono. El modelo local admite texto.

La integración de estilo con Code Studio y Atelier requiere activación explícita. El catálogo comunitario se consulta desde GitHub y permite previsualizar e importar perfiles. La publicación se realiza mediante una solicitud de incorporación de cambios siguiendo las instrucciones de `g5-community`.

## Verificación

Ejecuta `bash gradlew :app:testDebugUnitTest :app:assembleDebug` con Java 17 y el SDK Android requerido. El flujo G5 Ascension verification permite ejecutar la comprobación manualmente en GitHub Actions.
