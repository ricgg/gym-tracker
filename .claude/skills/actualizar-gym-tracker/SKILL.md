---
name: actualizar-gym-tracker
description: Cómo corregir o ampliar Gym Tracker y hacer llegar la versión nueva al móvil (probar, subir el número de versión, publicar en GitHub para que salga el aviso de actualizar, o instalar por cable). Úsala cuando se pida arreglar, cambiar, actualizar, publicar o instalar esta app.
---

# Actualizar Gym Tracker

La app mira al abrirse si hay una versión nueva en las *releases* de `ricgg/gym-tracker` y ofrece **Actualizar** o **Posponer**. Publicar una versión es lo que hace salir ese aviso.

## 1. Hacer el cambio

Lee `CLAUDE.md` y la guía de la parte que toques. Escribe la prueba en `DomainTest.kt` si hay lógica.

## 2. Probarlo sin tocar los datos reales

- `./gradlew testDebugUnitTest assembleDebug`, con `JAVA_HOME` en un JDK 17 (en este equipo, `C:/Users/ricar/.bubblewrap/jdk/jdk-17.0.21.1+2`).
- Con el móvil por cable y la depuración USB activada: `adb install -r app/build/outputs/apk/debug/app-debug.apk`. Se instala aparte, como "Gym (prueba)".
- Si cambia `Seed.kt` o algo que se guarda, comprueba también que una instalación anterior con datos se actualiza sin perder nada.
- Guarda el cambio en Git, sin publicarlo todavía.

## 3. Publicar

Es público y no se puede retirar de quien ya lo haya descargado: **pide el sí antes**, enseñando el número de versión y las novedades.

```bash
tools/publicar.sh 0.3.0 "- Primera novedad
- Segunda novedad"
```

Pasa las pruebas, sube `versionCode` y `versionName`, compila, comprueba la firma, guarda el cambio, lo sube y crea la *release* con `Gym-Tracker.apk`. Las novedades son lo que se lee en el aviso: cortas y en español.

Número: el último sube para arreglos (0.3.1) y el del medio para novedades (0.4.0). Nunca baja.

## 4. En el móvil

Al abrir la app sale el aviso (mira en cada apertura, como mucho cada dos minutos, y cada cuarto de hora si sigue abierta; con un entrenamiento en curso espera a que acabe). **Posponer** calla un día esa versión, no las siguientes; a mano está en Ajustes → Buscar actualizaciones. La primera vez, Android pide permitir que Gym Tracker instale aplicaciones. En un Samsung, el **Bloqueador automático** lo impide: hay que apagarlo para actualizar y volver a encenderlo después.

Sin publicar, por cable: `./gradlew assembleRelease` y `adb install -r app/build/outputs/apk/release/app-release.apk`.

## Lo que no se puede romper

- **Nunca desinstales la app buena**: borra el historial. Actualizar encima lo conserva.
- **La firma**: todas las versiones van firmadas con `~/.android/debug.keystore` de este equipo. Con otra, Android rechaza la actualización y solo quedaría desinstalar. Si se cambia de ordenador, hay que llevarse ese archivo; no se sube al repositorio.
- `applicationId` no cambia y los campos nuevos de lo que se guarda llevan valor por defecto.

## Probar el propio actualizador

La versión de prueba busca en `http://127.0.0.1:8099/latest.json`, con el formato de la API de GitHub. Sirve una carpeta con ese archivo y un APK de prueba de versión mayor con `python -m http.server 8099 --bind 127.0.0.1` y une el puerto con `adb reverse tcp:8099 tcp:8099`.
