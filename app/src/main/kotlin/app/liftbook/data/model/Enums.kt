package app.liftbook.data.model

enum class MuscleGroup { Legs, Back, Shoulders, Arms, Chest, Core }

enum class Muscle(val group: MuscleGroup) {
    Quads(MuscleGroup.Legs),
    Glutes(MuscleGroup.Legs),
    Hamstrings(MuscleGroup.Legs),
    Calves(MuscleGroup.Legs),
    Adductors(MuscleGroup.Legs),
    Lats(MuscleGroup.Back),
    UpperBack(MuscleGroup.Back),
    LowerBack(MuscleGroup.Back),
    Traps(MuscleGroup.Back),
    FrontDelts(MuscleGroup.Shoulders),
    SideDelts(MuscleGroup.Shoulders),
    RearDelts(MuscleGroup.Shoulders),
    Biceps(MuscleGroup.Arms),
    Triceps(MuscleGroup.Arms),
    Forearms(MuscleGroup.Arms),
    Chest(MuscleGroup.Chest),
    UpperChest(MuscleGroup.Chest),
    Abs(MuscleGroup.Core),
    Obliques(MuscleGroup.Core),
}

enum class Equipment { Barbell, Dumbbell, EzBar, Machine, Cable, Bodyweight, Kettlebell }

enum class SetType(val code: Char) {
    WarmUp('U'),
    Working('W'),
    Drop('D'),
    Failure('F');

    companion object {
        fun fromCode(code: Char): SetType = entries.first { it.code == code }
    }
}

enum class TagKind { Unavailable, Custom }

enum class SessionSource { Button, Auto }

enum class BodyWeightSource { Manual, HealthConnect }
