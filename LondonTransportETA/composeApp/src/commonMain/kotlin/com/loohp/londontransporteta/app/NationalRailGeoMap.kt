package com.loohp.londontransporteta.app

import androidx.compose.runtime.Composable
import com.loohp.londontransporteta.common.appcontext.AppActiveContext

@Composable
internal expect fun LondonRailMapInterface(instance: AppActiveContext, isOnPage: Boolean)
