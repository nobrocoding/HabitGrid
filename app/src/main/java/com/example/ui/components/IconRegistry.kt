package com.example.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.DirectionsBike
import androidx.compose.material.icons.rounded.DirectionsRun
import androidx.compose.material.icons.rounded.DirectionsWalk
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.LocalCafe
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.LocalFlorist
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.NoDrinks
import androidx.compose.material.icons.rounded.Pets
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.SelfImprovement
import androidx.compose.material.icons.rounded.Spa
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.ui.graphics.vector.ImageVector

data class HabitIconOption(
    val key: String,
    val label: String,
    val icon: ImageVector
)

object IconRegistry {
    val options: List<HabitIconOption> = listOf(
        HabitIconOption("fitness_center", "Workout", Icons.Rounded.FitnessCenter),
        HabitIconOption("menu_book", "Reading", Icons.Rounded.MenuBook),
        HabitIconOption("water_drop", "Hydration", Icons.Rounded.WaterDrop),
        HabitIconOption("directions_run", "Run", Icons.Rounded.DirectionsRun),
        HabitIconOption("directions_walk", "Walk", Icons.Rounded.DirectionsWalk),
        HabitIconOption("directions_bike", "Cycle", Icons.Rounded.DirectionsBike),
        HabitIconOption("self_improvement", "Meditate", Icons.Rounded.SelfImprovement),
        HabitIconOption("bedtime", "Sleep", Icons.Rounded.Bedtime),
        HabitIconOption("code", "Code", Icons.Rounded.Code),
        HabitIconOption("edit_note", "Journal", Icons.Rounded.EditNote),
        HabitIconOption("favorite", "Wellness", Icons.Rounded.Favorite),
        HabitIconOption("local_fire_department", "Streak", Icons.Rounded.LocalFireDepartment),
        HabitIconOption("restaurant", "Nutrition", Icons.Rounded.Restaurant),
        HabitIconOption("local_cafe", "Caffeine", Icons.Rounded.LocalCafe),
        HabitIconOption("no_drinks", "No Alcohol", Icons.Rounded.NoDrinks),
        HabitIconOption("music_note", "Music", Icons.Rounded.MusicNote),
        HabitIconOption("brush", "Creative", Icons.Rounded.Brush),
        HabitIconOption("language", "Language", Icons.Rounded.Language),
        HabitIconOption("psychology", "Focus", Icons.Rounded.Psychology),
        HabitIconOption("savings", "Savings", Icons.Rounded.Savings),
        HabitIconOption("spa", "Skincare", Icons.Rounded.Spa),
        HabitIconOption("local_florist", "Outdoors", Icons.Rounded.LocalFlorist),
        HabitIconOption("pets", "Pets", Icons.Rounded.Pets),
        HabitIconOption("auto_awesome", "Mindful", Icons.Rounded.AutoAwesome),
        HabitIconOption("check_circle", "Daily", Icons.Rounded.CheckCircle)
    )

    private val byKey: Map<String, ImageVector> = options.associate { it.key to it.icon }

    fun iconFor(key: String): ImageVector = byKey[key] ?: Icons.Rounded.CheckCircle
}
