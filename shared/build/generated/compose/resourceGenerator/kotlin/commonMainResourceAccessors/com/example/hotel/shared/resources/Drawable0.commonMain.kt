@file:OptIn(org.jetbrains.compose.resources.InternalResourceApi::class)

package com.example.hotel.shared.resources

import kotlin.OptIn
import kotlin.String
import kotlin.collections.MutableMap
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.InternalResourceApi

private object CommonMainDrawable0 {
  public val burgerr: DrawableResource by 
      lazy { init_burgerr() }

  public val meal: DrawableResource by 
      lazy { init_meal() }
}

@InternalResourceApi
internal fun _collectCommonMainDrawable0Resources(map: MutableMap<String, DrawableResource>) {
  map.put("burgerr", CommonMainDrawable0.burgerr)
  map.put("meal", CommonMainDrawable0.meal)
}

public val Res.drawable.burgerr: DrawableResource
  get() = CommonMainDrawable0.burgerr

private fun init_burgerr(): DrawableResource = org.jetbrains.compose.resources.DrawableResource(
  "drawable:burgerr",
    setOf(
      org.jetbrains.compose.resources.ResourceItem(setOf(),
    "composeResources/com.example.hotel.shared.resources/drawable/burgerr.jpg", -1, -1),
    )
)

public val Res.drawable.meal: DrawableResource
  get() = CommonMainDrawable0.meal

private fun init_meal(): DrawableResource = org.jetbrains.compose.resources.DrawableResource(
  "drawable:meal",
    setOf(
      org.jetbrains.compose.resources.ResourceItem(setOf(),
    "composeResources/com.example.hotel.shared.resources/drawable/meal.png", -1, -1),
    )
)
