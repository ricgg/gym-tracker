# Gym Tracker

App nativa de Android para llevar los entrenamientos, el peso y las medidas. En español e inglés, sin cuenta, sin anuncios y con **tus datos solo en el móvil**: internet se usa únicamente para buscar versiones nuevas, y se puede apagar.

*Native Android workout, body-weight and measurements tracker (Kotlin, Jetpack Compose, Room). Spanish and English, no account; data stays on the phone and the internet is only used to look for new versions.*

<p>
  <img src="docs/images/sesion.png" width="200" alt="Una sesión con sus series y descansos">
  <img src="docs/images/ejercicios.png" width="200" alt="La lista de ejercicios, cada uno con su dibujo">
  <img src="docs/images/grafico.png" width="200" alt="El gráfico del peso con una línea de tendencia y la regla">
  <img src="docs/images/perfil.png" width="200" alt="El perfil con la racha">
</p>

## Qué hace

- **Sesiones:** series de calentamiento, decrecientes y al fallo, superseries, RPE, calculadora de discos, notas, cronómetro y descansos con aviso, sonido y vibración en 3, 2 y 1, también con la app cerrada.
- **140 ejercicios** con su dibujo, que en la ficha hace el movimiento, y los que tú crees. <img src="docs/images/movimiento.gif" width="90" align="right" alt="Un ejercicio en movimiento">
- **Plantillas** con carpetas, iconos y colores, que se pueden variar al azar; las de ejemplo generan además rutinas nuevas y equilibradas.
- **Peso y medidas** en un toque, con widget para la pantalla de inicio y un recordatorio opcional.
- **Gráficos** con rango de tiempo, líneas de tendencia, regla y medias móviles, sobre TradingView Lightweight Charts™.
- **Calendario, racha, récords, 1RM estimado** y mapa de músculos.
- **Copia de seguridad** en un archivo, para guardarla o pasarla a otro móvil.

## Partes

- `app/`: la app. `domain/` son los cálculos y la edición de una sesión, sin Android y con pruebas; `data/` guarda; `timer/` es el descanso y sus avisos; `widget/` es el peso en la pantalla de inicio; `ui/` son las pantallas.
- `chart-web/`: el gráfico ampliado, TradingView Lightweight Charts con las herramientas de dibujo de Eraria. Compila a `app/src/main/assets/chart/`, que se guarda en Git para que la app compile sin Node.
- `docs/ejercicios-y-animaciones.md`: cómo añadir un ejercicio, dibujarlo y animarlo.
- `docs/sesion-de-entrenamiento.md`: cómo funciona una sesión en Strong y qué hace aquí cada cosa.

## Compilar e instalar

Hace falta JDK 17 y el SDK de Android 36. `local.properties`, que no está en Git, dice dónde está el SDK: `sdk.dir=/ruta/al/sdk`. Funciona desde Android 8.

```bash
./gradlew testDebugUnitTest      # pruebas de los cálculos
./gradlew assembleRelease        # app/build/outputs/apk/release/app-release.apk
adb install -r app/build/outputs/apk/release/app-release.apk
```

La firma es la clave de depuración del ordenador que compila (`~/.android/debug.keystore`). Una versión compilada en otro no se instala encima: antes hay que guardar una copia desde Ajustes, desinstalar y restaurarla.

## Cambiar el gráfico ampliado

```bash
cd chart-web
npm install
npm test && npm run typecheck && npm run build
```

La versión de pruebas (`./gradlew assembleDebug`) se instala al lado de la buena como "Gym (prueba)", con sus propios datos.

Los ficheros de `src/lib/chart-drawings/`, `src/hooks/` y `drawings-primitive.ts` están copiados de Eraria sin cambios, con sus pruebas: una mejora allí se puede volver a copiar.

## Decisiones

- **Una sesión, una plantilla y un entrenamiento terminado son lo mismo** (`Workout`), y se guardan como JSON: se leen siempre enteros y un campo nuevo no necesita migración.
- **La sesión en curso se escribe con cada cambio**, así que sobrevive a que Android cierre la app.
- **El descanso acaba con una alarma exacta**, no con un servicio: suena con la pantalla apagada y la app cerrada.
- **El peso de una mancuerna cuenta doble** en el volumen, como en Strong. Se cambia en las preferencias del ejercicio.
- **Los ejercicios del catálogo se identifican por su línea** en `Seed.kt`: los nuevos van al final, también en `SeedEnglish.kt`. Para que lleguen a las apps ya instaladas hay que subir `SEED_VERSION` en `Store.kt`.
- **Los iconos de los ejercicios se dibujan con `python tools/exercise_icons.py [hoja.html]`**, uno por línea del catálogo, quietos (lista y sesión) y en movimiento (ficha); la hoja los enseña todos. Un ejercicio creado por el usuario lleva el de su músculo.
- **Español e inglés van juntos donde se usa cada texto**: `t("Guardar", "Save")`. Así ninguno se puede olvidar.
- **La pantalla al abrir depende de la hora** (`StartScreen.kt`), pero manda la sesión en curso. Volver antes de diez minutos no cuenta como abrir la app.
- **La racha cuenta días seguidos.** Un día sin entrenar la pone a cero; el de hoy no la rompe hasta que acaba.
- **Un peso por día:** guardar otro el mismo día corrige el anterior.

## Licencia

MIT (`LICENSE`). Lo que usa de otros, en `THIRD_PARTY_NOTICES.md`.

Proyecto personal, sin relación con Strong, Hevy ni TradingView; sus nombres son de sus dueños.
