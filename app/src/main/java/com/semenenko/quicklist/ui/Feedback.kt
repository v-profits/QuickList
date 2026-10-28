package com.semenenko.quicklist.ui

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.widget.Toast
import com.semenenko.quicklist.R

object AppLinks {
    const val DEVELOPER_EMAIL = "vl.profits@gmail.com"

    /** TODO: replace with the public URL of your privacy policy before publishing. */
    const val PRIVACY_POLICY_URL = "https://REPLACE-WITH-YOUR-PRIVACY-POLICY-URL"
}

fun openUrl(context: Context, url: String) {
    if (url.contains("REPLACE-WITH")) {
        Toast.makeText(context, R.string.privacy_not_set, Toast.LENGTH_LONG).show()
        return
    }
    try {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
    } catch (_: ActivityNotFoundException) {
        Toast.makeText(context, R.string.no_browser_app, Toast.LENGTH_SHORT).show()
    }
}

/** Opens this app's page in RuStore (the RuStore app if installed, otherwise the web page). */
fun openStorePage(context: Context) {
    val pkg = context.packageName
    for (url in listOf("rustore://apps.rustore.ru/app/$pkg", "https://www.rustore.ru/catalog/app/$pkg")) {
        try {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
            return
        } catch (_: ActivityNotFoundException) {
        }
    }
    Toast.makeText(context, R.string.no_store_app, Toast.LENGTH_SHORT).show()
}

/** Opens the user's email app with a prepared message to the developer. */
fun sendFeedbackEmail(context: Context, stars: Int) {
    val version = runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull().orEmpty()
    val body = context.getString(R.string.mail_intro) +
            "\n\n\n—\n" +
            "v$version · Android ${Build.VERSION.RELEASE} · ${Build.MANUFACTURER} ${Build.MODEL}"
    val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:"))
        .putExtra(Intent.EXTRA_EMAIL, arrayOf(AppLinks.DEVELOPER_EMAIL))
        .putExtra(Intent.EXTRA_SUBJECT, context.getString(R.string.mail_subject, stars))
        .putExtra(Intent.EXTRA_TEXT, body)
    try {
        context.startActivity(intent)
    } catch (_: ActivityNotFoundException) {
        Toast.makeText(context, R.string.no_mail_app, Toast.LENGTH_LONG).show()
    }
}
