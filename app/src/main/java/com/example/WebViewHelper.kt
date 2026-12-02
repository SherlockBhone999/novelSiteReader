package com.example

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.webkit.WebSettings
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.webkit.WebSettingsCompat
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import androidx.core.content.edit

object WebViewHelper {

    private const val PREFS_NAME = "webview_prefs"
    private const val KEY_UPDATE_PROMPT_SHOWN = "update_prompt_shown"
    private const val MIN_RECOMMENDED_WEBVIEW_MAJOR = 110
    private const val PLAY_STORE_WEBVIEW_URL =
        "https://play.google.com/store/apps/details?id=com.google.android.webview"

    /**
     * Derives a standard Chrome-mobile User-Agent from the device's installed WebView UA
     * by removing only the "; wv" and "Version/4.0 " markers.
     * Preserves Android version, device model, and exact installed Chromium version.
     */
    fun buildChromeUserAgent(context: Context): String {
        return WebSettings.getDefaultUserAgent(context)
            .replace("; wv", "")
            .replace("Version/4.0 ", "")
    }

    /**
     * Suppresses the X-Requested-With HTTP header (which otherwise leaks the app package name)
     * when supported by the installed WebView implementation.
     */
    fun stripRequestedWithHeader(settings: WebSettings) {
        if (WebViewFeature.isFeatureSupported(WebViewFeature.REQUESTED_WITH_HEADER_ALLOW_LIST)) {
            WebSettingsCompat.setRequestedWithHeaderOriginAllowList(settings, emptySet())
        }
    }

    /**
     * Hands non-http(s) URIs (intent:, mailto:, tel:, etc.) off to the Android system safely.
     */
    fun openExternalUri(context: Context, uri: Uri) {
        try {
            val intent = if (uri.scheme.equals("intent", ignoreCase = true)) {
                Intent.parseUri(uri.toString(), Intent.URI_INTENT_SCHEME).apply {
                    addCategory(Intent.CATEGORY_BROWSABLE)
                    component = null
                    selector = null
                }
            } else {
                Intent(Intent.ACTION_VIEW, uri)
            }
            context.startActivity(intent)
        } catch (_: Exception) {
            // Ignore malformed URIs or missing handler apps gracefully.
        }
    }

    /**
     * Shows a one-time dialog if the system WebView package is missing or noticeably outdated.
     */
    fun checkWebViewUpdateIfNeeded(activity: AppCompatActivity) {
        val prefs = activity.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        if (prefs.getBoolean(KEY_UPDATE_PROMPT_SHOWN, false)) return

        val pkg = WebViewCompat.getCurrentWebViewPackage(activity)
        val majorVersion = pkg?.versionName?.substringBefore('.')?.toIntOrNull()
        val needsUpdate = pkg == null || (majorVersion != null && majorVersion < MIN_RECOMMENDED_WEBVIEW_MAJOR)
        if (!needsUpdate) return

        prefs.edit { putBoolean(KEY_UPDATE_PROMPT_SHOWN, true) }

        AlertDialog.Builder(activity)
            .setTitle(R.string.webview_update_title)
            .setMessage(R.string.webview_update_message)
            .setPositiveButton(R.string.webview_update_action) { _, _ ->
                openExternalUri(activity, Uri.parse(PLAY_STORE_WEBVIEW_URL))
            }
            .setNegativeButton(R.string.dismiss, null)
            .show()
    }
}
