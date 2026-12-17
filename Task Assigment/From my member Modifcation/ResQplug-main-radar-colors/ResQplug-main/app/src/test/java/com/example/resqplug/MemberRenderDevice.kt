package com.example.resqplug

import app.cash.paparazzi.DeviceConfig
import com.android.resources.Density
import com.android.resources.Keyboard
import com.android.resources.KeyboardState
import com.android.resources.LayoutDirection
import com.android.resources.Navigation
import com.android.resources.NightMode
import com.android.resources.ScreenOrientation
import com.android.resources.ScreenRatio
import com.android.resources.ScreenRound
import com.android.resources.ScreenSize
import com.android.resources.TouchScreen
import com.android.resources.UiMode

fun memberDeviceConfig(screenHeight: Int) = DeviceConfig(
    screenHeight = screenHeight,
    screenWidth = 1080,
    xdpi = 480,
    ydpi = 480,
    orientation = ScreenOrientation.PORTRAIT,
    uiMode = UiMode.NORMAL,
    nightMode = NightMode.NOTNIGHT,
    density = Density.XXHIGH,
    fontScale = 1f,
    layoutDirection = LayoutDirection.LTR,
    locale = "en",
    ratio = ScreenRatio.LONG,
    size = ScreenSize.NORMAL,
    keyboard = Keyboard.NOKEY,
    touchScreen = TouchScreen.FINGER,
    keyboardState = KeyboardState.SOFT,
    softButtons = true,
    navigation = Navigation.NONAV,
    screenRound = ScreenRound.NOTROUND,
    released = ""
)
