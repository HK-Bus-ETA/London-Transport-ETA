package com.loohp.londontransporteta.app

import androidx.compose.runtime.Composable
import com.loohp.londontransporteta.common.appcontext.AppActiveContext

@Composable
internal actual fun LondonRailMapInterface(instance: AppActiveContext, isOnPage: Boolean) {
    TubeMapInterface(instance, isOnPage)
}
