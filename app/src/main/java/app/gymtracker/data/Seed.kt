package app.gymtracker.data

import app.gymtracker.domain.*

/** name | body part | category | how to do it */
private const val CATALOGUE = """
Press de banca (barra)|CHEST|BARBELL|Escápulas juntas y pies firmes. Baja la barra al esternón y empuja hasta estirar los brazos.
Press de banca (mancuernas)|CHEST|DUMBBELL|Baja las mancuernas a los lados del pecho y súbelas acercándolas sin chocar.
Press inclinado (barra)|CHEST|BARBELL|Banco a unos 30°. Baja la barra a la parte alta del pecho.
Press inclinado (mancuernas)|CHEST|DUMBBELL|Banco a unos 30°. Codos a medio camino entre el cuerpo y la línea del hombro.
Press declinado (barra)|CHEST|BARBELL|Banco inclinado hacia abajo. Baja la barra a la parte baja del pecho.
Press de pecho (máquina)|CHEST|MACHINE|Ajusta el asiento para que los agarres queden a media altura del pecho.
Press de banca (multipower)|CHEST|MACHINE|Como el press de banca, con la barra guiada. Coloca el banco para bajar al esternón.
Aperturas (mancuernas)|CHEST|DUMBBELL|Codos algo flexionados y fijos. Abre hasta notar el estiramiento y cierra abrazando.
Aperturas inclinadas (mancuernas)|CHEST|DUMBBELL|Aperturas en banco a 30°, bajando con control.
Contractora de pecho|CHEST|MACHINE|Espalda pegada al respaldo. Junta los brazos delante y vuelve despacio.
Cruce de poleas|CHEST|CABLE|Un pie adelantado. Lleva las manos juntas delante de la cadera.
Cruce de poleas bajo|CHEST|CABLE|Poleas abajo. Sube las manos hasta la altura de la barbilla.
Flexiones|CHEST|REPS|Cuerpo recto de cabeza a talones. Baja hasta casi tocar el suelo.
Fondos en paralelas|CHEST|WEIGHTED_BODYWEIGHT|Inclina el torso hacia delante y baja hasta que el codo pase de 90°.
Fondos asistidos|CHEST|ASSISTED_BODYWEIGHT|Igual que los fondos, con la máquina quitándote parte del peso.
Dominadas pronas|BACK|WEIGHTED_BODYWEIGHT|Palmas al frente. Lleva el pecho hacia la barra sin balancearte.
Dominadas supinas|BACK|WEIGHTED_BODYWEIGHT|Palmas hacia ti, manos a la anchura de los hombros.
Dominadas asistidas|BACK|ASSISTED_BODYWEIGHT|Igual que las dominadas, con ayuda de la máquina.
Jalón al pecho|BACK|CABLE|Saca pecho y lleva la barra a la clavícula tirando con los codos.
Jalón al pecho agarre estrecho|BACK|CABLE|Agarre neutro y estrecho. Codos pegados al cuerpo.
Pullover en polea|BACK|CABLE|Brazos casi rectos. Baja la barra hasta los muslos en arco.
Remo con barra|BACK|BARBELL|Torso inclinado y espalda recta. Lleva la barra al ombligo.
Remo Pendlay|BACK|BARBELL|Cada repetición arranca con la barra en el suelo y el torso paralelo a él.
Remo con mancuerna a una mano|BACK|OTHER|Mano y rodilla en el banco. Lleva la mancuerna a la cadera.
Remo sentado en polea|BACK|CABLE|Tira hacia el abdomen juntando las escápulas, sin balancear el torso.
Remo en máquina|BACK|MACHINE|Pecho apoyado. Lleva los codos atrás y aguanta un instante.
Remo en T|BACK|OTHER|Espalda recta y cadera atrás. Tira hacia el pecho.
Peso muerto|BACK|BARBELL|Barra pegada a las espinillas, espalda neutra. Empuja el suelo y bloquea la cadera.
Peso muerto sumo|BACK|BARBELL|Pies muy abiertos y manos por dentro de las rodillas.
Rack pull|BACK|BARBELL|Peso muerto parcial desde soportes a la altura de la rodilla.
Extensión lumbar|BACK|WEIGHTED_BODYWEIGHT|Baja con la espalda neutra y sube hasta quedar recto, sin pasarte.
Extensión lumbar (máquina)|BACK|MACHINE|Empuja el respaldo hacia atrás con control.
Encogimientos (barra)|BACK|BARBELL|Sube los hombros hacia las orejas sin girarlos.
Encogimientos (mancuernas)|BACK|DUMBBELL|Brazos rectos a los lados. Sube, aguanta y baja despacio.
Press militar (barra)|SHOULDERS|BARBELL|De pie, glúteos y abdomen firmes. Empuja la barra por encima de la cabeza.
Press de hombros (mancuernas)|SHOULDERS|DUMBBELL|Sentado, empuja desde la altura de las orejas.
Press de hombros (máquina)|SHOULDERS|MACHINE|Ajusta el asiento para empezar con las manos a la altura del hombro.
Press Arnold|SHOULDERS|DUMBBELL|Empieza con las palmas hacia ti y gira las muñecas al subir.
Elevaciones laterales (mancuernas)|SHOULDERS|DUMBBELL|Sube los brazos hasta la altura del hombro, guiando con el codo.
Elevaciones laterales (polea)|SHOULDERS|CABLE|Polea abajo, por detrás del cuerpo. Un brazo cada vez.
Elevaciones laterales (máquina)|SHOULDERS|MACHINE|Empuja con los codos, no con las manos.
Elevaciones frontales (mancuernas)|SHOULDERS|DUMBBELL|Sube al frente hasta la altura de los ojos.
Pájaros (mancuernas)|SHOULDERS|DUMBBELL|Torso inclinado. Abre los brazos apretando la parte trasera del hombro.
Contractora inversa|SHOULDERS|MACHINE|De cara al respaldo, abre los brazos hacia atrás.
Face pull|SHOULDERS|CABLE|Tira de la cuerda hacia la frente separando las manos.
Remo al mentón|SHOULDERS|BARBELL|Agarre a la anchura de los hombros. Sube los codos hasta el hombro.
Curl de bíceps (barra)|BICEPS|BARBELL|Codos pegados al cuerpo y sin balanceo.
Curl de bíceps (barra Z)|BICEPS|OTHER|El agarre inclinado descansa las muñecas.
Curl de bíceps (mancuernas)|BICEPS|DUMBBELL|Gira la palma hacia arriba al subir.
Curl martillo|BICEPS|DUMBBELL|Palmas enfrentadas durante todo el recorrido.
Curl inclinado (mancuernas)|BICEPS|DUMBBELL|Banco a 45°, brazos colgando por detrás del cuerpo.
Curl predicador|BICEPS|OTHER|Brazo apoyado en el banco. Baja casi hasta estirarlo.
Curl en polea|BICEPS|CABLE|Tensión constante. No dejes que los codos se adelanten.
Curl concentrado|BICEPS|OTHER|Codo apoyado en el muslo, un brazo cada vez.
Extensión de tríceps en polea|TRICEPS|CABLE|Codos fijos a los lados. Estira del todo abajo.
Extensión de tríceps con cuerda|TRICEPS|CABLE|Separa los extremos de la cuerda al final.
Extensión de tríceps sobre la cabeza|TRICEPS|OTHER|Codos apuntando al techo. Baja por detrás de la cabeza.
Press francés|TRICEPS|OTHER|Tumbado, baja la barra hacia la frente doblando solo los codos.
Press de banca agarre cerrado|TRICEPS|BARBELL|Manos a la anchura de los hombros y codos cerca del cuerpo.
Patada de tríceps|TRICEPS|DUMBBELL|Torso inclinado y brazo paralelo al suelo. Estira el codo.
Fondos en banco|TRICEPS|REPS|Manos en el banco detrás de ti. Baja la cadera y empuja.
Curl de muñeca|FOREARMS|BARBELL|Antebrazos apoyados en los muslos. Mueve solo la muñeca.
Curl inverso|FOREARMS|BARBELL|Curl con las palmas hacia abajo.
Paseo del granjero|FOREARMS|DURATION|Camina erguido con peso en ambas manos.
Colgarse de la barra|FOREARMS|DURATION|Hombros activos, aguanta el máximo tiempo posible.
Sentadilla (barra)|QUADS|BARBELL|Barra en la espalda. Baja al menos hasta la paralela con las rodillas siguiendo los pies.
Sentadilla frontal|QUADS|BARBELL|Barra sobre los hombros y codos altos. Torso vertical.
Sentadilla hack (máquina)|QUADS|MACHINE|Espalda apoyada. Baja profundo sin despegar la cadera.
Sentadilla en multipower|QUADS|MACHINE|Pies algo adelantados respecto a la barra.
Sentadilla goblet|QUADS|OTHER|Sujeta la mancuerna contra el pecho.
Sentadilla búlgara|QUADS|DUMBBELL|Pie trasero en el banco. Baja en vertical.
Prensa de piernas|QUADS|MACHINE|Baja hasta 90° o algo más sin redondear la zona lumbar.
Extensión de cuádriceps|QUADS|MACHINE|Estira del todo, aguanta un segundo y baja despacio.
Zancadas (mancuernas)|QUADS|DUMBBELL|Paso largo. La rodilla trasera casi toca el suelo.
Zancadas caminando|QUADS|DUMBBELL|Encadena los pasos avanzando.
Subida al cajón|QUADS|DUMBBELL|Sube empujando solo con la pierna de arriba.
Peso muerto rumano (barra)|HAMSTRINGS|BARBELL|Cadera atrás con las rodillas casi fijas. Baja hasta notar el estiramiento.
Peso muerto rumano (mancuernas)|HAMSTRINGS|DUMBBELL|Mancuernas pegadas a las piernas y espalda recta.
Curl femoral tumbado|HAMSTRINGS|MACHINE|Lleva los talones al glúteo sin levantar la cadera.
Curl femoral sentado|HAMSTRINGS|MACHINE|Muslos bien sujetos. Flexiona del todo.
Curl nórdico|HAMSTRINGS|REPS|Pies sujetos. Baja el cuerpo recto tan lento como puedas.
Buenos días|HAMSTRINGS|BARBELL|Barra en la espalda. Inclina el torso llevando la cadera atrás.
Hip thrust (barra)|GLUTES|BARBELL|Espalda alta en el banco. Sube la cadera hasta alinear el cuerpo.
Puente de glúteo|GLUTES|REPS|Tumbado, sube la cadera apretando el glúteo.
Abducción de cadera (máquina)|GLUTES|MACHINE|Abre las piernas con control y no dejes caer el peso.
Aducción de cadera (máquina)|GLUTES|MACHINE|Cierra las piernas y vuelve despacio.
Patada de glúteo en polea|GLUTES|CABLE|Lleva la pierna atrás sin arquear la espalda.
Elevación de gemelos de pie|CALVES|MACHINE|Baja el talón al máximo y sube de puntillas.
Elevación de gemelos sentado|CALVES|MACHINE|Rodillas a 90°. Pausa abajo y arriba.
Gemelos en prensa|CALVES|MACHINE|Solo la punta del pie en la plataforma.
Plancha|CORE|DURATION|Codos bajo los hombros y cuerpo recto. Aprieta abdomen y glúteos.
Plancha lateral|CORE|DURATION|Cadera arriba, en línea con hombros y pies.
Encogimientos abdominales|CORE|REPS|Despega solo la parte alta de la espalda.
Abdominales en polea|CORE|CABLE|De rodillas, lleva los codos hacia los muslos.
Elevación de piernas colgado|CORE|REPS|Sube las piernas sin balancearte.
Rueda abdominal|CORE|REPS|Avanza sin hundir la zona lumbar.
Giro ruso|CORE|REPS|Sentado con el torso inclinado, gira de lado a lado.
Press Pallof|CORE|CABLE|Estira los brazos al frente sin dejar que la polea te gire.
Dead bug|CORE|REPS|Tumbado, estira brazo y pierna contrarios sin despegar la espalda.
Cargada de potencia|FULL_BODY|BARBELL|Del suelo a los hombros en un gesto explosivo de cadera.
Cargada y envión|FULL_BODY|BARBELL|Lleva la barra a los hombros y luego por encima de la cabeza.
Arrancada|FULL_BODY|BARBELL|Del suelo a encima de la cabeza en un solo movimiento.
Swing con kettlebell|FULL_BODY|OTHER|El impulso sale de la cadera, no de los brazos.
Thruster|FULL_BODY|BARBELL|Sentadilla frontal que acaba en press sobre la cabeza.
Burpees|FULL_BODY|REPS|Al suelo, flexión, arriba y salto.
Cinta de correr|CARDIO|TIME_SPEED|Mantén un ritmo que puedas sostener.
Correr|CARDIO|TIME_SPEED|Apunta el tiempo y, si quieres, la velocidad. Para series, añade una por cada tramo.
Caminar|CARDIO|CARDIO|Paso vivo y brazos sueltos.
Bicicleta|CARDIO|CARDIO|Rodilla casi estirada abajo.
Bicicleta estática|CARDIO|CARDIO|Ajusta el sillín a la altura de la cadera.
Elíptica|CARDIO|CARDIO|Reparte el esfuerzo entre brazos y piernas.
Remo (máquina de cardio)|CARDIO|CARDIO|Primero piernas, luego espalda y por último brazos.
Stairmaster (subir escaleras)|CARDIO|DURATION|Pisa con todo el pie y sin colgarte de las barandillas.
Saltar a la comba|CARDIO|DURATION|Saltos bajos y muñecas sueltas.
Natación|CARDIO|CARDIO|Apunta la distancia total.
Calentamiento|CARDIO|TIME_SPEED|Unos 10 minutos suaves en la cinta, la bici o la elíptica antes de las pesas.
Correr con distancia|CARDIO|CARDIO|Apunta los kilómetros y el tiempo.
Crunch putero|CORE|MACHINE|Tumbado en la máquina, con las piernas sujetas y agarrado con los brazos atrás. La espalda se queda recta y apoyada: lleva hacia delante la cabeza, la parte alta del pecho y los brazos hasta juntar codos y rodillas, y vuelve despacio.
Jalón al pecho (máquina, brazos libres)|BACK|MACHINE|Cada mano mueve su propia palanca. Baja los codos hacia los costados, a la vez o alternando, y sube con control.
Jalón al pecho (máquina)|BACK|MACHINE|Las dos palancas van unidas, sin barra entre las manos. Saca pecho y lleva los codos hacia los costados.
Remo isolateral (máquina)|BACK|MACHINE|Sentado con la espalda recta y agarre estrecho. Échate un poco hacia atrás mientras llevas los codos atrás, y vuelve estirando los brazos.
Curl predicador (barra)|BICEPS|BARBELL|Brazos apoyados en el banco. Baja la barra casi hasta estirarlos, sin despegar los codos.
Curl predicador (máquina)|BICEPS|MACHINE|Alinea los codos con el eje de la máquina. Sube del todo y baja despacio.
Curl de bíceps (máquina)|BICEPS|MACHINE|Brazos apoyados delante, a la altura del pecho. Lleva las manos hacia los hombros.
Extensión de tríceps (máquina)|TRICEPS|MACHINE|Codos apoyados y quietos. Estira los brazos del todo y vuelve frenando.
Empuje de tríceps (máquina)|TRICEPS|MACHINE|Sentado, empuja los agarres hacia abajo junto al cuerpo hasta estirar los brazos.
Extensión de tríceps sobre la cabeza (polea)|TRICEPS|CABLE|De espaldas a la polea baja, algo inclinado y con un extremo de la cuerda en cada mano. La cuerda sube por detrás de la espalda: estira los brazos hacia arriba.
Elevación de gemelos de pie (barra)|CALVES|BARBELL|Barra en la espalda y puntas en un escalón. Baja el talón y sube de puntillas.
Elevación de gemelos de pie (mancuernas)|CALVES|DUMBBELL|Mancuernas a los lados y puntas en un escalón. Pausa arriba.
Press inclinado (multipower)|CHEST|MACHINE|Banco a unos 30° con la barra guiada. Baja a la parte alta del pecho.
Curl inverso (mancuernas)|FOREARMS|DUMBBELL|Curl con las palmas hacia abajo y los codos quietos.
Prensa de piernas sentado|QUADS|MACHINE|Espalda pegada al respaldo. Empuja la plataforma sin bloquear las rodillas.
Curl de muñeca (mancuernas)|FOREARMS|DUMBBELL|Antebrazos en los muslos y palmas arriba. Mueve solo la muñeca.
Pájaros en polea|SHOULDERS|CABLE|Cables cruzados a la altura del hombro. Abre los brazos hacia atrás.
Press inclinado (máquina)|CHEST|MACHINE|Empuja hacia arriba y adelante sin despegar la espalda.
Elevación de piernas tumbado|CORE|REPS|Zona lumbar pegada al suelo. Baja las piernas sin que toquen.
Prensa de piernas isolateral (máquina)|QUADS|MACHINE|Sentado, con un plato para cada pie. Empuja casi en horizontal, con una pierna o con las dos a la vez, sin bloquear las rodillas.
Crunches verticales|CORE|REPS|Cuerpo en vertical, apoyado en los antebrazos y con la espalda en el respaldo. Sube las rodillas hacia el pecho encogiendo el abdomen y baja despacio.
Pullover (mancuerna)|BACK|OTHER|Tumbado en el banco, lleva la mancuerna por detrás de la cabeza con los brazos casi rectos y vuelve sobre el pecho.
Rodillo de muñeca|FOREARMS|OTHER|Brazos al frente. Enrolla la cuerda girando las muñecas hasta subir el peso y bájalo despacio.
"""

private val TEN_MINUTES = setOf("Correr", "Cinta de correr", "Calentamiento", "Stairmaster (subir escaleras)")

/** Ids are the line numbers, so new exercises only go at the end. */
val seedExercises: List<Exercise> = CATALOGUE.trim().lines().mapIndexed { i, line ->
    val (name, part, category, how) = line.split("|")
    val body = BodyPart.valueOf(part)
    val isolation = body in setOf(BodyPart.BICEPS, BodyPart.TRICEPS, BodyPart.FOREARMS, BodyPart.CORE, BodyPart.CALVES)
    Exercise(i + 1L, name, body, Category.valueOf(category), how, restSec = if (isolation) 90 else 120, targetSec = if (name in TEN_MINUTES) 600 else null)
}

private class Example(val name: String, val icon: String, val color: Long, val plan: List<Pair<String, Int>>)

private val EXAMPLES = listOf(
    Example("Cuerpo entero A", "barbell", 0xFF35A7FF, listOf("Sentadilla (barra)" to 5, "Press de banca (barra)" to 5, "Remo con barra" to 5)),
    Example("Cuerpo entero B", "barbell", 0xFF5C6BC0, listOf("Sentadilla (barra)" to 5, "Press militar (barra)" to 5, "Peso muerto" to 1)),
    Example("Empuje", "push", 0xFFEF5350, listOf("Press de banca (barra)" to 4, "Press de hombros (mancuernas)" to 3, "Press inclinado (mancuernas)" to 3, "Elevaciones laterales (mancuernas)" to 3, "Extensión de tríceps con cuerda" to 3)),
    Example("Tirón", "back", 0xFF9B51E0, listOf("Dominadas pronas" to 4, "Remo sentado en polea" to 3, "Jalón al pecho" to 3, "Face pull" to 3, "Curl de bíceps (mancuernas)" to 3)),
    Example("Pierna", "legs", 0xFF2EBD6B, listOf("Sentadilla (barra)" to 4, "Peso muerto rumano (barra)" to 3, "Prensa de piernas" to 3, "Curl femoral tumbado" to 3, "Elevación de gemelos de pie" to 4)),
    Example("Cardio", "run", 0xFFF5A623, listOf("Calentamiento" to 1, "Correr" to 1, "Stairmaster (subir escaleras)" to 1)),
)

fun seedTemplates(folderId: Long): List<Workout> = EXAMPLES.map { example ->
    Workout(kind = Kind.TEMPLATE, name = example.name, folderId = folderId, icon = example.icon, color = example.color, exercises = example.plan.map { (exercise, sets) ->
        val found = seedExercises.first { it.name == exercise }
        ExerciseEntry(newUid(), found.id, sets = List(sets) { SetEntry(newUid(), seconds = found.targetSec, restSec = found.restSec) })
    })
}

private val english: Map<Long, Pair<String, String>> =
    CATALOGUE_ENGLISH.trim().lines().mapIndexed { i, line -> (i + 1L) to line.split("|").let { it[0] to it[1] } }.toMap()
private val byId = seedExercises.associateBy { it.id }
internal val spanishExamples = EXAMPLES_ENGLISH.entries.associate { it.value to it.key }

val englishNames: Map<Long, String> = english.mapValues { it.value.first }

/** A catalogue exercise in the language on screen, whichever it was saved in; a text its user wrote stays as it is. */
fun localized(exercise: Exercise): Exercise {
    val (nameEn, howEn) = english[exercise.id] ?: return exercise
    val es = byId[exercise.id] ?: return exercise
    if (exercise.custom) return exercise
    return exercise.copy(
        name = if (exercise.name == es.name || exercise.name == nameEn) t(es.name, nameEn) else exercise.name,
        instructions = if (exercise.instructions == es.instructions || exercise.instructions == howEn) t(es.instructions, howEn) else exercise.instructions,
    )
}

/** What the search looks at: also the name in the other language, the muscle, the equipment and how it is done. */
fun searchable(exercise: Exercise): Searchable {
    val seed = byId[exercise.id] ?: byId[exercise.drawing]?.takeIf { exercise.name == it.name || exercise.name == englishNames[it.id] }
    val named = seed?.let { listOf(it.name, english.getValue(it.id).first, it.instructions, english.getValue(it.id).second) }.orEmpty()
    return Searchable(exercise.name, named + exercise.bodyPart.label + exercise.category.label + exercise.instructions)
}

/** The same for the names of the example templates and their folder. */
fun localizedExample(name: String): String = (spanishExamples[name] ?: name).let { es -> EXAMPLES_ENGLISH[es]?.let { t(es, it) } ?: name }
