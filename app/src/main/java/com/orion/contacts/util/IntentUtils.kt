package com.orion.contacts.util

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast

object IntentUtils {
    fun dial(context: Context, number: String) {
        val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:${Uri.encode(number)}"))
        launch(context, intent)
    }

    fun sms(context: Context, number: String) {
        val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:${Uri.encode(number)}"))
        launch(context, intent)
    }

    fun email(context: Context, address: String) {
        val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:${Uri.encode(address)}"))
        launch(context, intent)
    }

    fun openUrl(context: Context, url: String) {
        val safe = if (url.startsWith("http://") || url.startsWith("https://")) url else "https://$url"
        launch(context, Intent(Intent.ACTION_VIEW, Uri.parse(safe)))
    }

    fun openGeo(context: Context, address: String) {
        val uri = Uri.parse("geo:0,0?q=${Uri.encode(address)}")
        launch(context, Intent(Intent.ACTION_VIEW, uri))
    }

    fun shareText(context: Context, subject: String, text: String) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, subject)
            putExtra(Intent.EXTRA_TEXT, text)
        }
        launch(context, Intent.createChooser(intent, "Compartilhar contato"))
    }

    fun openWhatsApp(context: Context, number: String) {
        val digits = PhoneNormalizer.normalize(number).removePrefix("+")
        val uri = Uri.parse("https://wa.me/$digits")
        val intent = Intent(Intent.ACTION_VIEW, uri)
        launch(context, intent)
    }

    fun openTelegram(context: Context, handleOrPhone: String) {
        val clean = handleOrPhone.trim().removePrefix("@")
        val uri = if (clean.any { it.isLetter() }) Uri.parse("https://t.me/$clean")
        else Uri.parse("https://t.me/+${PhoneNormalizer.normalize(clean).removePrefix("+")}")
        launch(context, Intent(Intent.ACTION_VIEW, uri))
    }

    fun openSignal(context: Context, number: String) {
        val digits = PhoneNormalizer.normalize(number)
        launch(context, Intent(Intent.ACTION_VIEW, Uri.parse("https://signal.me/#p/$digits")))
    }

    fun shareVcf(context: Context, uri: Uri, displayName: String) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/x-vcard"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, displayName)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        launch(context, Intent.createChooser(intent, "Compartilhar contato"))
    }

    private fun launch(context: Context, intent: Intent) {
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        try {
            context.startActivity(intent)
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(context, "Nenhum aplicativo disponível para esta ação", Toast.LENGTH_SHORT).show()
        } catch (_: SecurityException) {
            Toast.makeText(context, "Ação bloqueada pelo sistema", Toast.LENGTH_SHORT).show()
        }
    }
}
