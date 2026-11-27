package com.shahid.vivo

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import com.shahid.vivo.databinding.ActivitySettingsBinding

class SettingsActivity : AppCompatActivity() {
    private lateinit var binding: ActivitySettingsBinding
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivitySettingsBinding.inflate(layoutInflater)
        setContentView(binding.root)
        val prefs = getSharedPreferences("vivo_prefs", MODE_PRIVATE)
        binding.apiKeyInput.setText(prefs.getString("gemini_api_key", ""))
        binding.saveKeyButton.setOnClickListener {
            val key = binding.apiKeyInput.text?.toString()?.trim().orEmpty()
            if (key.isBlank()) toast("API key enter karo.") else {
                prefs.edit().putString("gemini_api_key", key).apply()
                toast("API key save ho gayi.")
            }
        }
        binding.micPermissionButton.setOnClickListener { request(Manifest.permission.RECORD_AUDIO, 201) }
        binding.contactsPermissionButton.setOnClickListener { request(Manifest.permission.READ_CONTACTS, 202) }
        binding.phonePermissionButton.setOnClickListener { request(Manifest.permission.CALL_PHONE, 203) }
        binding.overlayPermissionButton.setOnClickListener {
            if (!Settings.canDrawOverlays(this)) startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
            else toast("Overlay permission pehle se enabled hai.")
        }
        binding.accessibilitySettingsButton.setOnClickListener { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
    }
    private fun request(permission: String, code: Int) = ActivityCompat.requestPermissions(this, arrayOf(permission), code)
    private fun toast(message: String) = Toast.makeText(this, message, Toast.LENGTH_LONG).show()
}
