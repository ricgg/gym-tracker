# Añadir un ejercicio y animarlo

Guía para quien siga con esto, persona o asistente. Todo sale de un fichero, `tools/exercise_icons.py`, sin dependencias.

## Las piezas

| Fichero | Qué es |
| --- | --- |
| `app/src/main/java/app/gymtracker/data/Seed.kt` | El catálogo en español: `nombre\|MÚSCULO\|TIPO\|instrucciones`, un ejercicio por línea |
| `app/src/main/java/app/gymtracker/data/SeedEnglish.kt` | El mismo en inglés, **línea a línea en el mismo orden** |
| `tools/exercise_icons.py` | Un `d(...)` por ejercicio, también en ese orden |
| `app/src/main/assets/exercise-icons.txt` | Generado: los dibujos quietos (lista y sesión) |
| `app/src/main/assets/exercise-motion.txt` | Generado: los mismos en movimiento (ficha) |
| `app/src/main/java/app/gymtracker/ui/ExerciseIcon.kt` | Lee y pinta los dos |

El número de línea es el identificador del ejercicio. Por eso **los nuevos van siempre al final** y nunca se borra ni se mueve uno.

## Pasos

1. Añade la línea al final de `Seed.kt` y de `SeedEnglish.kt`.
2. Añade su `d(...)` al final de los demás en `tools/exercise_icons.py`.
3. Sube en uno `SEED_VERSION` en `Store.kt`, para que llegue a las apps ya instaladas.
4. Genera y míralo: `python tools/exercise_icons.py hoja.html` y abre `hoja.html`. Enseña cada ejercicio al principio, a la mitad y al final.
5. `./gradlew testDebugUnitTest` comprueba que todos tienen dibujo y movimiento y que ninguno se sale de su cuadro.

## Cómo se dibuja

Un cuadro de 100 × 100, con la `y` hacia abajo. Cuatro trazos: `L(color, grosor, puntos…)` línea, `C(color, radio, x, y)` disco, `O(color, radio, grosor, x, y)` aro y `G(color, puntos…)` forma redondeada. Lo que va después tapa a lo anterior.

Colores: `b` cuerpo, `f` la pierna o el brazo del fondo, `m` el músculo trabajado (naranja), `e` material, `g` material claro, `h` el centro de un disco. La app los cambia en el tema oscuro.

Casi nunca hace falta dibujar a mano. Hay figuras hechas:

- `side(cadera, rodilla, tobillo, hombro, cabeza, codo, mano, "músculos")`: de lado, mirando a la derecha.
- `front(codo, mano, hl="músculos", legs="stand")`: de frente; el lado derecho se copia del izquierdo.
- `standing`, `seated`, `hinge` (inclinado), `squat`, `lying` (en banco), `hang` (colgado), `legpress`, `striding` (andar y correr).
- Material: `plate`, `bell`, `dumbbell`, `longbar`, `kettle`, `cable`, `tower`, `seat`, `floor`.

`mid` es lo que va entre el cuerpo y el brazo, normalmente el peso. Medidas de siempre: tronco 14, muslo 11, pierna 8, brazo 7, cabeza de radio 7,5.

## Cómo se mueve

`v(a, b)` es un valor que va de `a`, el dibujo quieto, a `b`, el otro extremo de la repetición. Vale para números y para puntos.

```python
def curl_simple():
    mano = polar((48, 49), 20, -33, 78)          # gira alrededor del codo, de -33° a 78°
    standing((48, 49), mano, "upper", lambda: bell(*mano))
d(curl_simple)
```

- **Todo lo que use `v` va dentro de una función o un `lambda`**, que se ejecuta en cada momento. `F(f, …)` fija sus argumentos al principio: sirve solo para lo que no se mueve.
- **Codos y rodillas son una pista.** Mueve la mano o el pie; `bend` coloca la articulación hacia el lado de la pista, sin que el brazo o la pierna cambien de largo.
- `polar(centro, radio, de, a)` gira un punto y `turn(punto, centro, v(0, 60))` gira un cuerpo rígido.
- `front(…, facing=True)` para brazos que vienen hacia quien mira: se acortan en vez de abrirse.
- `d(…, lo=-.3)` empieza la repetición antes del dibujo quieto, cuando este está a medio camino.
- `d(…, ms=4200)` cambia lo que dura. Los de aguantar, como la plancha, respiran: un `v` muy pequeño y lento.
- `d(…, turns=850, still=…)` es para lo que da vueltas (correr, pedalear): `now` va de 0 a 1 en 850 ms y vuelve a empezar, y `still` es el dibujo quieto.

## Ejercicios que crea el usuario

No llevan dibujo propio: enseñan el icono de su músculo o, si `Exercise.drawing` tiene el número de uno del catálogo, el dibujo de ese. Así toman uno parecido los que llegan de Strong (`StrongImport.kt`).

## Qué mirar al revisar

- Que se reconozca a 48 píxeles, que es como sale en la lista.
- Que lo apoyado no se mueva: pies en el suelo, espalda en el banco, manos en la barra.
- Que el peso siga a la mano y el cable llegue a ella.
- Que codos y rodillas doblen hacia donde doblan de verdad.
- Que el naranja esté en el músculo del catálogo.

El "Crunch putero" (el 118) es un buen ejemplo de uno hecho a medida: la espalda queda fija y solo suben la cabeza, el pecho, los brazos y las piernas.
