# Gym Tracker

App nativa de Android (Kotlin, Compose, Room), sin permiso de internet. Empieza por `README.md`: partes, comandos y decisiones.

Antes de tocar una de estas partes, lee su guía:

- **Añadir un ejercicio, dibujarlo o animarlo:** `docs/ejercicios-y-animaciones.md`. Los dibujos se generan con `tools/exercise_icons.py`; los `.txt` de `app/src/main/assets/` no se editan a mano.
- **La sesión de entrenamiento:** `docs/sesion-de-entrenamiento.md`.
- **El gráfico ampliado:** `chart-web/`; tras un cambio, `npm run build` y se guarda lo que genera.

Reglas:

- Todo texto en pantalla va en los dos idiomas: `t("Guardar", "Save")`.
- Los cálculos y la edición de una sesión van en `domain/`, sin Android y con pruebas en `DomainTest.kt`.
- El móvil guarda datos reales. Prueba con `assembleDebug`, que se instala aparte como "Gym (prueba)", y nunca desinstales la buena: borraría el historial.
- Al cambiar algo que se guarda, los datos antiguos tienen que seguir leyéndose: los campos nuevos llevan valor por defecto.
- Antes de cada commit: `./gradlew testDebugUnitTest`.
