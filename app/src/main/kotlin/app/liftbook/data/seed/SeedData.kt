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
    incrementKg: Double,
    primary: List<Muscle>,
    secondary: List<Muscle> = emptyList(),
    aliases: List<String> = emptyList(),
) = ExerciseEntity(
    name = name,
    aliases = aliases,
    primaryMuscles = primary,
    secondaryMuscles = secondary,
    equipment = equipment,
    incrementGrams = (incrementKg * 1000).toInt(),
)

/** Built-in library. How-to links default to a video search, so none are stored here. */
internal val seedExercises: List<ExerciseEntity> = listOf(
    // Legs
    ex("Barbell Squat", Barbell, 2.5, listOf(Quads, Glutes), listOf(Adductors, LowerBack), listOf("Back Squat", "Приседания со штангой")),
    ex("Front Squat", Barbell, 2.5, listOf(Quads), listOf(Glutes, UpperBack)),
    ex("Romanian Deadlift", Barbell, 2.5, listOf(Hamstrings, Glutes), listOf(LowerBack), listOf("RDL", "Румынская тяга")),
    ex("Deadlift", Barbell, 5.0, listOf(Hamstrings, Glutes, LowerBack), listOf(Traps, Forearms), listOf("Становая тяга")),
    ex("Leg Press", Machine, 5.0, listOf(Quads, Glutes), aliases = listOf("Жим ногами")),
    ex("Hack Squat", Machine, 5.0, listOf(Quads), listOf(Glutes)),
    ex("Bulgarian Split Squat", Dumbbell, 2.0, listOf(Quads, Glutes)),
    ex("Walking Lunge", Dumbbell, 2.0, listOf(Quads, Glutes), listOf(Hamstrings)),
    ex("Leg Extension", Machine, 5.0, listOf(Quads), aliases = listOf("Разгибание ног")),
    ex("Machine Leg Curl", Machine, 5.0, listOf(Hamstrings), aliases = listOf("Leg Curl", "Сгибание ног")),
    ex("Hip Thrust", Barbell, 5.0, listOf(Glutes), listOf(Hamstrings)),
    ex("Standing Calf Raise", Machine, 5.0, listOf(Calves), aliases = listOf("Calf Raise", "Подъём на носки")),
    ex("Seated Calf Raise", Machine, 5.0, listOf(Calves)),
    ex("Hip Adduction", Machine, 5.0, listOf(Adductors)),
    // Chest
    ex("Bench Press", Barbell, 2.5, listOf(Chest), listOf(FrontDelts, Triceps), listOf("Barbell Bench Press", "Жим лёжа")),
    ex("Incline Bench Press", Barbell, 2.5, listOf(UpperChest), listOf(FrontDelts, Triceps)),
    ex("Dumbbell Bench Press", Dumbbell, 2.0, listOf(Chest), listOf(FrontDelts, Triceps)),
    ex("Incline Dumbbell Press", Dumbbell, 2.0, listOf(UpperChest), listOf(FrontDelts, Triceps)),
    ex("Machine Chest Press", Machine, 5.0, listOf(Chest), listOf(Triceps)),
    ex("Cable Fly", Cable, 2.5, listOf(Chest)),
    ex("Dips", Bodyweight, 2.5, listOf(Chest, Triceps), listOf(FrontDelts), listOf("Брусья")),
    ex("Push-up", Bodyweight, 2.5, listOf(Chest), listOf(Triceps, FrontDelts), listOf("Отжимания")),
    // Back
    ex("Chest-Supported Row", Machine, 2.5, listOf(UpperBack, Lats), listOf(RearDelts, Biceps), listOf("Тяга с упором в грудь")),
    ex("Barbell Row", Barbell, 2.5, listOf(UpperBack, Lats), listOf(LowerBack, Biceps)),
    ex("One-Arm Dumbbell Row", Dumbbell, 2.0, listOf(Lats, UpperBack), listOf(Biceps)),
    ex("Seated Cable Row", Cable, 5.0, listOf(UpperBack, Lats), listOf(Biceps)),
    ex("Lat Pulldown", Cable, 5.0, listOf(Lats), listOf(Biceps), listOf("Тяга верхнего блока")),
    ex("Neutral-Grip Lat Pulldown", Cable, 5.0, listOf(Lats), listOf(Biceps, UpperBack), listOf("Close-Grip Lat Pulldown")),
    ex("Pull-up", Bodyweight, 2.5, listOf(Lats), listOf(Biceps, UpperBack), listOf("Подтягивания")),
    ex("Face Pull", Cable, 2.5, listOf(RearDelts), listOf(UpperBack)),
    ex("Barbell Shrug", Barbell, 5.0, listOf(Traps)),
    ex("Back Extension", Bodyweight, 2.5, listOf(LowerBack), listOf(Glutes, Hamstrings)),
    // Shoulders
    ex("Overhead Press", Barbell, 2.5, listOf(FrontDelts), listOf(Triceps, SideDelts), listOf("OHP", "Жим стоя")),
    ex("Seated Dumbbell Press", Dumbbell, 2.0, listOf(FrontDelts), listOf(Triceps, SideDelts)),
    ex("Dumbbell Lateral Raise", Dumbbell, 1.0, listOf(SideDelts), aliases = listOf("Lateral Raise", "Махи в стороны")),
    ex("Cable Lateral Raise", Cable, 1.25, listOf(SideDelts)),
    ex("Reverse Pec Deck", Machine, 2.5, listOf(RearDelts), listOf(UpperBack)),
    // Arms
    ex("EZ-Bar Curl", EzBar, 2.5, listOf(Biceps), listOf(Forearms), listOf("EZ Curl", "Подъём EZ-штанги на бицепс")),
    ex("Barbell Curl", Barbell, 2.5, listOf(Biceps), listOf(Forearms)),
    ex("Dumbbell Curl", Dumbbell, 1.0, listOf(Biceps)),
    ex("Hammer Curl", Dumbbell, 1.0, listOf(Biceps, Forearms)),
    ex("Preacher Curl", EzBar, 2.5, listOf(Biceps), aliases = listOf("Scott Curl")),
    ex("Reverse Wrist Curl", Dumbbell, 1.0, listOf(Forearms), aliases = listOf("Wrist Extension")),
    ex("Cable Triceps Pushdown", Cable, 2.5, listOf(Triceps), aliases = listOf("Triceps Pushdown", "Разгибание на блоке")),
    ex("Overhead Triceps Extension", Cable, 2.5, listOf(Triceps)),
    ex("Skull Crusher", EzBar, 2.5, listOf(Triceps)),
    ex("Close-Grip Bench Press", Barbell, 2.5, listOf(Triceps), listOf(Chest)),
    // Core
    ex("Hanging Leg Raise", Bodyweight, 2.5, listOf(Abs)),
    ex("Cable Crunch", Cable, 2.5, listOf(Abs)),
    ex("Machine Crunch", Machine, 5.0, listOf(Abs), aliases = listOf("Ab Crunch Machine")),
    ex("Plank", Bodyweight, 2.5, listOf(Abs), listOf(Obliques)),
    ex("Kettlebell Swing", Kettlebell, 4.0, listOf(Glutes, Hamstrings), listOf(LowerBack)),
)

internal data class SeedProgramItem(
    val name: String,
    val sets: Int,
    val repMin: Int,
    val repMax: Int = repMin,
    val note: String? = null,
    /** First logged workout: weight per set, every set at [repMin]. Only Workout A has one. */
    val loggedKg: Double? = null,
)

internal data class SeedDay(val name: String, val items: List<SeedProgramItem>)

/** Full Body A, B and C, rotated in order. A carries the values from the first logged gym session. */
internal val seedDays: List<SeedDay> = listOf(
    SeedDay(
        "Workout A",
        listOf(
            SeedProgramItem("Barbell Squat", 3, 8, loggedKg = 100.0),
            SeedProgramItem("Bench Press", 3, 10, loggedKg = 80.0),
            SeedProgramItem("Chest-Supported Row", 3, 8, loggedKg = 110.0),
            SeedProgramItem("Machine Leg Curl", 3, 12, loggedKg = 80.0),
            SeedProgramItem("Dumbbell Lateral Raise", 3, 12, loggedKg = 5.0),
            SeedProgramItem("EZ-Bar Curl", 3, 12, loggedKg = 20.0),
            SeedProgramItem("Cable Triceps Pushdown", 3, 12, loggedKg = 32.0),
            SeedProgramItem("Standing Calf Raise", 3, 12, note = "Machine starting resistance: 43 kg", loggedKg = 80.0),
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
            SeedProgramItem("Preacher Curl", 2, 10, 12),
            SeedProgramItem("Overhead Triceps Extension", 2, 10, 15),
            SeedProgramItem("Reverse Wrist Curl", 2, 12, 20),
            SeedProgramItem("Standing Calf Raise", 2, 15, 20),
        ),
    ),
)

/** Date of the first logged session. Its set times are unknown, so they share one instant. */
internal val seedLoggedDate: java.time.LocalDate = java.time.LocalDate.of(2026, 12, 9)
