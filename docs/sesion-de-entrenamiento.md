# Cómo funciona una sesión

Estudio de una sesión real hecha en Strong para Android el 28 de diciembre de 2026, y lo que hace esta app.

## Durante la sesión

| Strong | Aquí |
| --- | --- |
| Nombre según la hora, reloj, minimizar, temporizador y Terminar | Igual |
| Menú de la sesión: nombre, inicio y fin, nota | Igual |
| Tabla por ejercicio: serie, anterior, kg, reps y marca | Igual; al tocar "anterior" se copian sus valores |
| Tipos de serie: calentamiento (W), decreciente (D), fallo (F), con ayuda | Igual |
| Descanso bajo cada serie; al marcarla empieza la cuenta atrás | Igual, con un "ting" al marcarla, un golpe seco en 3, 2 y 1 y otro "ting" al acabar (`tools/sounds.py`) |
| Al empezar el descanso, su línea se ensancha en una barra que se vacía; al acabar se comprime en verde, junto a la serie hecha | Igual, animado |
| Si el descanso acaba con sus controles abiertos, pasa a la serie siguiente con el teclado listo | Igual |
| Una serie nueva sugiere en gris los valores de la anterior | Igual |
| Controles del descanso: pausa, − / +, reiniciar, omitir | Igual, con −10, +10 y +30 s |
| Aviso con cuenta atrás, "Siguiente: …", Pausa, Omitir y +30 s | Igual, y dice también el peso y las repeticiones |
| Teclado propio con − / +, discos, RPE de 6 a 10 y Siguiente | Igual |
| Métrica de enfoque: volumen, aumento, repeticiones, peso por repetición | Igual |
| Menú del ejercicio: nota, nota fija, calentamiento, descansos, reemplazar, superserie, preferencias, eliminar | Igual, y además mover arriba o abajo |
| Superseries con una franja de color | Igual; el aviso alterna entre sus ejercicios |
| Borrar una serie (vi el ajuste de confirmación, no el gesto) | Deslizando hacia la izquierda o desde el menú del número |

## Al terminar

- Solo se guardan las series marcadas. Si alguna tiene datos y no está marcada, la app pregunta.
- Resumen con el número de entrenamiento y los récords, y la opción de guardarlo como plantilla. Si venía de una y hoy fue distinto, hay tres botones: actualizar solo sus pesos, pesos y ejercicios, o dejarla como estaba.
- El historial va por meses, con duración, volumen y récords. La ficha enseña el 1RM de cada serie y qué récords batió.
- El calendario de Strong pone una marca pequeña en los días entrenados. Aquí el día entero va en verde y al tocarlo se ve lo que se hizo.

## Cuentas

- 1RM estimado con la fórmula de Epley: 20 kg × 10 son 27 kg, lo mismo que enseña Strong.
- Volumen: 20 kg × 10 con mancuernas son 400 kg, porque se levantan dos.
- El calentamiento no cuenta para el volumen ni los récords.
