package app.liftbook.data.seed

import app.liftbook.data.db.ExerciseEntity
import app.liftbook.data.model.Equipment
import app.liftbook.data.model.Equipment.Barbell
import app.liftbook.data.model.Equipment.Bodyweight
import app.liftbook.data.model.Equipment.Cable
import app.liftbook.data.model.Equipment.Dumbbell
import app.liftbook.data.model.Equipment.EzBar
import app.liftbook.data.model.Equipment.Kettlebell
import app.liftbook.data.model.Equipment.Machine
import app.liftbook.data.model.Muscle
import app.liftbook.data.model.Muscle.Abs
import app.liftbook.data.model.Muscle.Adductors
import app.liftbook.data.model.Muscle.Biceps
import app.liftbook.data.model.Muscle.Calves
import app.liftbook.data.model.Muscle.Chest
import app.liftbook.data.model.Muscle.Forearms
import app.liftbook.data.model.Muscle.FrontDelts
import app.liftbook.data.model.Muscle.Glutes
import app.liftbook.data.model.Muscle.Hamstrings
import app.liftbook.data.model.Muscle.Lats
import app.liftbook.data.model.Muscle.LowerBack
import app.liftbook.data.model.Muscle.Obliques
import app.liftbook.data.model.Muscle.Quads
import app.liftbook.data.model.Muscle.RearDelts
import app.liftbook.data.model.Muscle.SideDelts
import app.liftbook.data.model.Muscle.Traps
import app.liftbook.data.model.Muscle.Triceps
import app.liftbook.data.model.Muscle.UpperBack
import app.liftbook.data.model.Muscle.UpperChest

private fun ex(
    name: String,
    equipment: Equipment,
    primary: List<Muscle>,
    secondary: List<Muscle> = emptyList(),
    aliases: List<String> = emptyList(),
) = ExerciseEntity(
    name = name,
    aliases = aliases,
    primaryMuscles = primary,
    secondaryMuscles = secondary,
    equipment = equipment,
    // Whole kilos: loads are never changed by fractions here.
    incrementGrams = 1000,
)

/** Built-in library. How-to links default to a video search, so none are stored here. */
internal val seedExercises: List<ExerciseEntity> = listOf(
    // Legs
    ex("Barbell Squat", Barbell, listOf(Quads, Glutes), listOf(Adductors, LowerBack), listOf("Back Squat", "Приседания со штангой")),
    ex("Front Squat", Barbell, listOf(Quads), listOf(Glutes, UpperBack)),
    ex("Romanian Deadlift", Barbell, listOf(Hamstrings, Glutes), listOf(LowerBack), listOf("RDL", "Румынская тяга")),
    ex("Deadlift", Barbell, listOf(Hamstrings, Glutes, LowerBack), listOf(Traps, Forearms), listOf("Становая тяга")),
    ex("Leg Press", Machine, listOf(Quads, Glutes), aliases = listOf("Жим ногами")),
    ex("Hack Squat", Machine, listOf(Quads), listOf(Glutes)),
    ex("Seated Leg Press", Machine, listOf(Quads, Glutes), listOf(Hamstrings), listOf("Сидячий жим ногами")),
    ex("Bulgarian Split Squat", Dumbbell, listOf(Quads, Glutes)),
    ex("Walking Lunge", Dumbbell, listOf(Quads, Glutes), listOf(Hamstrings)),
    ex("Leg Extension", Machine, listOf(Quads), aliases = listOf("Разгибание ног")),
    ex("Machine Leg Curl", Machine, listOf(Hamstrings), aliases = listOf("Leg Curl", "Сгибание ног")),
    ex("Hip Thrust", Barbell, listOf(Glutes), listOf(Hamstrings)),
    ex("Standing Calf Raise", Machine, listOf(Calves), aliases = listOf("Calf Raise", "Подъём на носки")),
    ex("Seated Calf Raise", Machine, listOf(Calves)),
    ex("Hip Adduction", Machine, listOf(Adductors)),
    // Chest
    ex("Bench Press", Barbell, listOf(Chest), listOf(FrontDelts, Triceps), listOf("Barbell Bench Press", "Жим лёжа")),
    ex("Incline Bench Press", Barbell, listOf(UpperChest), listOf(FrontDelts, Triceps)),
    ex("Dumbbell Bench Press", Dumbbell, listOf(Chest), listOf(FrontDelts, Triceps)),
    ex("Incline Dumbbell Press", Dumbbell, listOf(UpperChest), listOf(FrontDelts, Triceps)),
    ex("Machine Chest Press", Machine, listOf(Chest), listOf(Triceps)),
    ex("Cable Fly", Cable, listOf(Chest)),
    ex("Dips", Bodyweight, listOf(Chest, Triceps), listOf(FrontDelts), listOf("Брусья")),
    ex("Push-up", Bodyweight, listOf(Chest), listOf(Triceps, FrontDelts), listOf("Отжимания")),
    // Back
    ex("Chest-Supported Row", Machine, listOf(UpperBack, Lats), listOf(RearDelts, Biceps), listOf("Тяга с упором в грудь")),
    ex("Barbell Row", Barbell, listOf(UpperBack, Lats), listOf(LowerBack, Biceps)),
    ex("One-Arm Dumbbell Row", Dumbbell, listOf(Lats, UpperBack), listOf(Biceps)),
    ex("Seated Cable Row", Cable, listOf(UpperBack, Lats), listOf(Biceps)),
    ex("Lat Pulldown", Cable, listOf(Lats), listOf(Biceps), listOf("Тяга верхнего блока")),
    ex("Machine Front Pulldown", Machine, listOf(Lats), listOf(Biceps, UpperBack), listOf("Plate-Loaded Pulldown")),
    ex("Neutral-Grip Lat Pulldown", Cable, listOf(Lats), listOf(Biceps, UpperBack), listOf("Close-Grip Lat Pulldown")),
    ex("Pull-up", Bodyweight, listOf(Lats), listOf(Biceps, UpperBack), listOf("Подтягивания")),
    ex("Face Pull", Cable, listOf(RearDelts), listOf(UpperBack)),
    ex("Barbell Shrug", Barbell, listOf(Traps)),
    ex("Back Extension", Bodyweight, listOf(LowerBack), listOf(Glutes, Hamstrings)),
    // Shoulders
    ex("Overhead Press", Barbell, listOf(FrontDelts), listOf(Triceps, SideDelts), listOf("OHP", "Жим стоя")),
    ex("Seated Dumbbell Press", Dumbbell, listOf(FrontDelts), listOf(Triceps, SideDelts)),
    ex("Dumbbell Lateral Raise", Dumbbell, listOf(SideDelts), aliases = listOf("Lateral Raise", "Махи в стороны")),
    ex("Cable Lateral Raise", Cable, listOf(SideDelts)),
    ex("Reverse Pec Deck", Machine, listOf(RearDelts), listOf(UpperBack)),
    // Arms
    ex("EZ-Bar Curl", EzBar, listOf(Biceps), listOf(Forearms), listOf("EZ Curl", "Подъём EZ-штанги на бицепс")),
    ex("Barbell Curl", Barbell, listOf(Biceps), listOf(Forearms)),
    ex("Dumbbell Curl", Dumbbell, listOf(Biceps)),
    ex("Hammer Curl", Dumbbell, listOf(Biceps, Forearms)),
    ex("Preacher Curl", EzBar, listOf(Biceps), aliases = listOf("Scott Curl")),
    ex("Machine Preacher Curl", Machine, listOf(Biceps), aliases = listOf("Machine Biceps Curl", "Biceps Curl Machine", "Бицепс-машина")),
    ex("Reverse Wrist Curl", Dumbbell, listOf(Forearms), aliases = listOf("Wrist Extension")),
    ex("Cable Triceps Pushdown", Cable, listOf(Triceps), aliases = listOf("Triceps Pushdown", "Разгибание на блоке")),
    ex("Overhead Triceps Extension", Cable, listOf(Triceps)),
    ex("Skull Crusher", EzBar, listOf(Triceps)),
    ex("Close-Grip Bench Press", Barbell, listOf(Triceps), listOf(Chest)),
    // Core
    ex("Hanging Leg Raise", Bodyweight, listOf(Abs)),
    ex("Cable Crunch", Cable, listOf(Abs)),
    ex("Machine Crunch", Machine, listOf(Abs), aliases = listOf("Ab Crunch Machine")),
    ex("Plank", Bodyweight, listOf(Abs), listOf(Obliques)),
    ex("Kettlebell Swing", Kettlebell, listOf(Glutes, Hamstrings), listOf(LowerBack)),
)

internal data class SeedProgramItem(
    val name: String,
    val sets: Int,
    val repMin: Int,
    val repMax: Int = repMin,
    val note: String? = null,
)

internal data class SeedDay(val name: String, val items: List<SeedProgramItem>)

/** Full Body A, B and C, rotated in order. */
internal val seedDays: List<SeedDay> = listOf(
    SeedDay(
        "Workout A",
        listOf(
            SeedProgramItem("Barbell Squat", 3, 8),
            SeedProgramItem("Bench Press", 3, 10),
            SeedProgramItem("Chest-Supported Row", 3, 8),
            SeedProgramItem("Machine Leg Curl", 3, 12),
            SeedProgramItem("Dumbbell Lateral Raise", 3, 12),
            SeedProgramItem("EZ-Bar Curl", 3, 12),
            SeedProgramItem("Cable Triceps Pushdown", 3, 12),
            SeedProgramItem("Seated Calf Raise", 3, 12),
            SeedProgramItem("Machine Crunch", 2, 12, 15),
        ),
    ),
    SeedDay(
        "Workout B",
        listOf(
            SeedProgramItem("Romanian Deadlift", 3, 8, 10),
            SeedProgramItem("Lat Pulldown", 3, 8, 12, note = "Or pull-ups"),
            SeedProgramItem("Incline Dumbbell Press", 3, 8, 12),
            SeedProgramItem("Leg Press", 3, 10, 12),
            SeedProgramItem("Seated Dumbbell Press", 2, 8, 12),
            SeedProgramItem("Cable Lateral Raise", 2, 12, 20),
            SeedProgramItem("Reverse Pec Deck", 2, 12, 20),
            SeedProgramItem("Hammer Curl", 2, 10, 12),
            SeedProgramItem("Seated Calf Raise", 3, 12, 20),
            SeedProgramItem("Machine Crunch", 2, 12, 15),
        ),
    ),
    SeedDay(
        "Workout C",
        listOf(
            SeedProgramItem("Bulgarian Split Squat", 3, 8, 12),
            SeedProgramItem("Machine Chest Press", 3, 10, 12, note = "Or dumbbell bench press"),
            SeedProgramItem("Seated Cable Row", 3, 10, 12),
            SeedProgramItem("Neutral-Grip Lat Pulldown", 2, 10, 12),
            SeedProgramItem("Machine Leg Curl", 3, 10, 15),
            SeedProgramItem("Cable Lateral Raise", 3, 12, 20),
            SeedProgramItem("Machine Preacher Curl", 2, 10, 12),
            SeedProgramItem("Cable Triceps Pushdown", 2, 10, 15),
            SeedProgramItem("Reverse Pec Deck", 2, 12, 20),
            SeedProgramItem("Seated Calf Raise", 2, 15, 20),
        ),
    ),
)

/** Invented starting weights for the benchmark build's history. */
internal val benchStartKg: Map<String, Int> = mapOf(
    "Barbell Squat" to 60,
    "Bench Press" to 50,
    "Chest-Supported Row" to 45,
    "Machine Leg Curl" to 35,
    "Dumbbell Lateral Raise" to 6,
    "EZ-Bar Curl" to 20,
    "Cable Triceps Pushdown" to 20,
    "Seated Calf Raise" to 40,
    "Machine Crunch" to 30,
    "Romanian Deadlift" to 60,
    "Lat Pulldown" to 45,
    "Incline Dumbbell Press" to 18,
    "Leg Press" to 100,
    "Seated Dumbbell Press" to 14,
    "Cable Lateral Raise" to 5,
    "Reverse Pec Deck" to 25,
    "Hammer Curl" to 10,
    "Bulgarian Split Squat" to 12,
    "Machine Chest Press" to 40,
    "Seated Cable Row" to 45,
    "Neutral-Grip Lat Pulldown" to 45,
    "Machine Preacher Curl" to 20,
)
