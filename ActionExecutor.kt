package com.shahid.vivo

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.ContactsContract
import android.provider.Settings
import android.telephony.PhoneNumberUtils
import androidx.core.content.ContextCompat
import org.json.JSONObject

object ActionExecutor {
    data class PendingAction(val type: String, val value: String = "", val message: String = "", val direction: String = "FORWARD")

    fun parse(json: JSONObject): PendingAction {
        val a = json.optJSONObject("action") ?: JSONObject()
        return PendingAction(a.optString("type", "NONE").uppercase(), a.optString("value"), a.optString("message"), a.optString("direction", "FORWARD"))
    }

    fun execute(context: Context, action: PendingAction): String {
        return when (action.type) {
            "NONE" -> ""
            "OPEN_APP" -> openApp(context, action.value)
            "MAKE_CALL" -> call(context, action.value)
            "SEND_WHATSAPP" -> whatsapp(context, action.value, action.message)
            "SEARCH_YOUTUBE" -> youtube(context, action.value)
            "CLICK_TEXT" -> if (VivoAccessibilityService.instance?.clickVisibleText(action.value) == true) "Screen par ${action.value} select kar diya." else "Woh text screen par nahi mila."
            "SCROLL" -> if (VivoAccessibilityService.instance?.scroll(!action.direction.equals("BACKWARD", true)) == true) "Screen scroll kar di." else "Is screen par scroll nahi ho paya."
            "GO_HOME" -> { val ok = VivoAccessibilityService.instance?.performGlobalAction(android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_HOME) == true; if (ok) "Home screen khol di." else "Accessibility service enable karo." }
            "GO_BACK" -> { val ok = VivoAccessibilityService.instance?.performGlobalAction(android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_BACK) == true; if (ok) "Back kar diya." else "Accessibility service enable karo." }
            "READ_SCREEN" -> VivoAccessibilityService.instance?.readVisibleText()?.ifBlank { "Screen ka text nahi mil raha." } ?: "Pehle Vivo Accessibility enable karo."
            else -> "Yeh action abhi supported nahi hai."
        }
    }

    private fun openApp(context: Context, appName: String): String {
        val pm = context.packageManager
        val packages = pm.getInstalledApplications(PackageManager.GET_META_DATA)
        val match = packages.firstOrNull { pm.getApplicationLabel(it).toString().equals(appName, true) }
            ?: packages.firstOrNull { pm.getApplicationLabel(it).toString().contains(appName, true) }
        val launch = match?.let { pm.getLaunchIntentForPackage(it.packageName) }
            ?: when (appName.lowercase()) {
                "youtube" -> pm.getLaunchIntentForPackage("com.google.android.youtube")
                "whatsapp" -> pm.getLaunchIntentForPackage("com.whatsapp")
                else -> null
            }
        if (launch == null) return "$appName app nahi mili."
        launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(launch)
        return "$appName open kar rahi hoon."
    }

    private fun call(context: Context, target: String): String {
        val number = if (target.any { it.isDigit() } && target.count { it.isDigit() } >= 5) target else findContactNumber(context, target)
        if (number.isNullOrBlank()) return "Contact ya phone number nahi mila."
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.CALL_PHONE) != PackageManager.PERMISSION_GRANTED) {
            context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:${Uri.encode(number)}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            return "Call permission nahi hai, dialer khol diya hai."
        }
        context.startActivity(Intent(Intent.ACTION_CALL, Uri.parse("tel:${Uri.encode(number)}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        return "Call start kar di."
    }

    private fun findContactNumber(context: Context, name: String): String? {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS) != PackageManager.PERMISSION_GRANTED) return null
        val cursor = context.contentResolver.query(ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
            arrayOf(ContactsContract.CommonDataKinds.Phone.NUMBER), "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} LIKE ?",
            arrayOf("%$name%"), null)
        cursor?.use { if (it.moveToFirst()) return it.getString(0) }
        return null
    }

    private fun whatsapp(context: Context, target: String, message: String): String {
        if (message.isBlank()) return "Message ka text nahi mila."
        val digits = target.filter { it.isDigit() || it == '+' }
        val uri = if (digits.length >= 8) Uri.parse("https://wa.me/${digits.removePrefix("+")}?text=${Uri.encode(message)}")
                  else Uri.parse("https://wa.me/?text=${Uri.encode(message)}")
        context.startActivity(Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        return "WhatsApp chat khol di hai aur message draft mein hai. Bhejne se pehle Send check kar lena."
    }

    private fun youtube(context: Context, query: String): String {
        if (query.isBlank()) return "Kya search karna hai?"
        val uri = Uri.parse("https://www.youtube.com/results?search_query=${Uri.encode(query)}")
        context.startActivity(Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        return "YouTube par $query search kar diya."
    }
}
