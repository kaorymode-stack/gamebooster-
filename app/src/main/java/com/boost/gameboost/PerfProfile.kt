package com.boost.gameboost

enum class PerfProfile(
    val title: String,
    val subtitle: String,
    val renderScalePercent: Int,
    val disableAnimations: Boolean,
    val unlockPower: Boolean,
    val aggressiveGpu: Boolean,
    val maxPower: Boolean
) {
    BATTERY(
        title = "Энергосбережение",
        subtitle = "Меньше нагрев, дольше батарея",
        renderScalePercent = 100,
        disableAnimations = false,
        unlockPower = false,
        aggressiveGpu = false,
        maxPower = false
    ),
    STANDARD(
        title = "Стандартный",
        subtitle = "Баланс качества и плавности",
        renderScalePercent = 100,
        disableAnimations = true,
        unlockPower = false,
        aggressiveGpu = false,
        maxPower = false
    ),
    HIGH(
        title = "Высокий",
        subtitle = "Больше кадров, обычное качество",
        renderScalePercent = 90,
        disableAnimations = true,
        unlockPower = true,
        aggressiveGpu = true,
        maxPower = true
    ),
    EXTREME(
        title = "Максимальный FPS",
        subtitle = "Рендер 75%, максимум кадров",
        renderScalePercent = 75,
        disableAnimations = true,
        unlockPower = true,
        aggressiveGpu = true,
        maxPower = true
    );

    companion object {
        fun fromName(name: String?): PerfProfile =
            entries.firstOrNull { it.name == name } ?: STANDARD
    }
}