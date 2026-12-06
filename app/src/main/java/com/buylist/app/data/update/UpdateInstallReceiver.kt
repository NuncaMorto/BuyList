package com.buylist.app.data.update

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import androidx.core.content.IntentCompat

internal object UpdateInstallCallbackRegistry {
    @Volatile
    var onStatusReceived: ((status: Int, message: String?) -> Unit)? = null
}

class UpdateInstallReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_INSTALL_COMMIT) return

        val status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)
        val statusMessage = intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE)

        if (status == PackageInstaller.STATUS_PENDING_USER_ACTION) {
            val confirmIntent = IntentCompat.getParcelableExtra(
                intent,
                Intent.EXTRA_INTENT,
                Intent::class.java,
            )
            if (confirmIntent != null) {
                confirmIntent.addFlags(
                    Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP,
                )
                runCatching {
                    context.startActivity(confirmIntent)
                }.onFailure {
                    UpdateInstallCallbackRegistry.onStatusReceived?.invoke(
                        PackageInstaller.STATUS_FAILURE,
                        "Não foi possível abrir o instalador do sistema.",
                    )
                }
            } else {
                UpdateInstallCallbackRegistry.onStatusReceived?.invoke(
                    PackageInstaller.STATUS_FAILURE,
                    "Instalador do sistema indisponível.",
                )
            }
            return
        }

        UpdateInstallCallbackRegistry.onStatusReceived?.invoke(status, statusMessage)
    }

    companion object {
        const val ACTION_INSTALL_COMMIT = "com.buylist.app.action.INSTALL_UPDATE_COMMIT"
    }
}
