// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 heyyntn47

package com.flint.player.util

import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat

/**
 * Android 17 asks the user before an app that targets it talks to devices on the local network
 * (SMB / NFS / FTP servers, UPnP / DLNA, cast devices). Older versions never ask.
 */
object LocalNetwork {
    const val PERMISSION = "android.permission.ACCESS_LOCAL_NETWORK"

    fun required(): Boolean = Build.VERSION.SDK_INT >= 37

    fun granted(context: android.content.Context): Boolean =
        !required() ||
            ContextCompat.checkSelfPermission(context, PERMISSION) == PackageManager.PERMISSION_GRANTED
}

/**
 * True once local network access is allowed. Asks once when first used on Android 17 and newer,
 * and is always true on older versions.
 */
@Composable
fun rememberLocalNetworkAccess(): Boolean {
    val context = LocalContext.current
    var allowed by remember { mutableStateOf(LocalNetwork.granted(context)) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        allowed = it
    }
    LaunchedEffect(Unit) {
        if (!allowed) runCatching { launcher.launch(LocalNetwork.PERMISSION) }
    }
    return allowed
}
