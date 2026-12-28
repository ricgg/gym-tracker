# Gym Tracker

App nativa de Android (Kotlin, Jetpack Compose, Room) para llevar los entrenamientos, el peso y las medidas. Todo se guarda en el móvil: la app no tiene permiso de internet.

## Partes

- `app/`: la app. `domain/` son los cálculos y la edición de una sesión, sin Android y con pruebas; `data/` guarda; `timer/` es el descanso y sus avisos; `widget/` es el peso en la pantalla de inicio; `ui/` son las pantallas.
- `chart-web/`: el gráfico ampliado, TradingView Lightweight Charts con las herramientas de dibujo de Eraria. Compila a `app/src/main/assets/chart/`, que se guarda en Git para que la app compile sin Node.
- `docs/sesion-de-entrenamiento.md`: cómo funciona una sesión en Strong y qué hace aquí cada cosa.

## Compilar e instalar

Hace falta JDK 17 y el SDK de Android (`local.properties` dice dónde está).

```bash
./gradlew testDebugUnitTest      # pruebas de los cálculos
./gradlew assembleRelease        # app/build/outputs/apk/release/app-release.apk
adb install -r app/build/outputs/apk/release/app-release.apk
```

La firma es la clave de depuración de este ordenador (`~/.android/debug.keystore`). Una versión compilada en otro no se instala encima: antes hay que guardar una copia desde Ajustes, desinstalar y restaurarla.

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
