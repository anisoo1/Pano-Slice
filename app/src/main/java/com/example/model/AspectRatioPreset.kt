package com.example.model

enum class AspectRatioPreset(
    val label: String,
    val widthRatio: Float,
    val heightRatio: Float
) {
    RATIO_1_1("1:1", 1f, 1f),
    RATIO_4_5("4:5", 4f, 5f),
    RATIO_5_4("5:4", 5f, 4f),
    RATIO_4_3("4:3", 4f, 3f),
    RATIO_3_2("3:2", 3f, 2f),
    RATIO_16_9("16:9", 16f, 9f);

    val ratio: Float
        get() = widthRatio / heightRatio
}
