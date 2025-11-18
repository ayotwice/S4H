package com.example.searching4hope

import android.app.AppOpsManager
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity

class MainActivity : AppCompatActivity() {

    companion object {
        private const val PREFS_NAME = "WellbeingPrefs"
        private const val EMAIL_KEY = "partner_email"
    }

    private lateinit var editTextEmail: EditText
    private lateinit var buttonSaveEmail: Button
    private lateinit var buttonSetupPermissions: Button
    private lateinit var buttonUsageStats: Button
    private lateinit var buttonAccessibility: Button
    private lateinit var textUsageStatus: TextView
    private lateinit var textAccessibilityStatus: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        initializeViews()
        loadSavedPhoneNumber()
        setupClickListeners()
    }

    private fun initializeViews() {
        editTextEmail = findViewById(R.id.editTextPhoneNumber)
        buttonSaveEmail = findViewById(R.id.buttonSaveEmail)
        buttonSetupPermissions = findViewById(R.id.buttonSetupPermissions)
        buttonUsageStats = findViewById(R.id.buttonUsageStats)
        buttonAccessibility = findViewById(R.id.buttonAccessibility)
        textUsageStatus = findViewById(R.id.textUsageStatus)
        textAccessibilityStatus = findViewById(R.id.textAccessibilityStatus)
    }

    private fun loadSavedPhoneNumber() {
        val sharedPrefs = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val savedEmail = sharedPrefs.getString(EMAIL_KEY, "")
        editTextEmail.setText(savedEmail)
    }

    private fun setupClickListeners() {
        buttonSaveEmail.setOnClickListener {
            saveEmail()
        }
        
        buttonSetupPermissions.setOnClickListener {
            requestAllPermissions()
        }
        
        buttonUsageStats.setOnClickListener {
            openUsageStatsSettings()
        }
        
        buttonAccessibility.setOnClickListener {
            openAccessibilitySettings()
        }
    }

    private fun saveEmail() {
        val email = editTextEmail.text.toString().trim()
        if (email.isEmpty()) {
            Toast.makeText(this, "Please enter an email address first", Toast.LENGTH_SHORT).show()
            return
        }

        val sharedPrefs = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        sharedPrefs.edit()
            .putString(EMAIL_KEY, email)
            .apply()

        Toast.makeText(this, "Email saved: $email", Toast.LENGTH_SHORT).show()
    }
    
    private fun saveEmailSilently() {
        val email = editTextEmail.text.toString().trim()
        if (email.isNotEmpty()) {
            val sharedPrefs = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            sharedPrefs.edit()
                .putString(EMAIL_KEY, email)
                .apply()
        }
    }

    private fun requestAllPermissions() {
        // Step 1: Check Usage Stats permission
        if (!hasUsageStatsPermission()) {
            Toast.makeText(this, "Please enable Usage Access permission", Toast.LENGTH_LONG).show()
            openUsageStatsSettings()
            return
        }

        // Step 2: Check Accessibility Service
        if (!isAccessibilityServiceEnabled()) {
            Toast.makeText(this, "Please enable the Keyword Detection Service", Toast.LENGTH_LONG).show()
            openAccessibilitySettings()
            return
        }

        // All permissions granted
        Toast.makeText(this, "Setup complete! App is ready to monitor.", Toast.LENGTH_LONG).show()
    }

    private fun hasUsageStatsPermission(): Boolean {
        val appOpsManager = getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
        val mode = appOpsManager.checkOpNoThrow(
            AppOpsManager.OPSTR_GET_USAGE_STATS,
            android.os.Process.myUid(),
            packageName
        )
        return mode == AppOpsManager.MODE_ALLOWED
    }

    private fun openUsageStatsSettings() {
        val intent = Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)
        startActivity(intent)
    }

    private fun isAccessibilityServiceEnabled(): Boolean {
        val accessibilityEnabled = Settings.Secure.getInt(
            contentResolver,
            Settings.Secure.ACCESSIBILITY_ENABLED,
            0
        )

        if (accessibilityEnabled == 1) {
            val services = Settings.Secure.getString(
                contentResolver,
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
            )
            val serviceName = "com.example.searching4hope/com.example.searching4hope.KeywordDetectionService"
            return services?.contains(serviceName) == true
        }
        return false
    }

    private fun openAccessibilitySettings() {
        val intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
        startActivity(intent)
    }



    override fun onResume() {
        super.onResume()
        updatePermissionStatus()
    }

    private fun updatePermissionStatus() {
        val hasUsage = hasUsageStatsPermission()
        val hasAccessibility = isAccessibilityServiceEnabled()

        // Update Usage Stats status
        if (hasUsage) {
            textUsageStatus.text = "✓ Usage Access Permission"
            buttonUsageStats.text = "Enabled"
            buttonUsageStats.isEnabled = false
        } else {
            textUsageStatus.text = "❌ Usage Access Permission"
            buttonUsageStats.text = "Enable"
            buttonUsageStats.isEnabled = true
        }

        // Update Accessibility Service status
        if (hasAccessibility) {
            textAccessibilityStatus.text = "✓ Accessibility Service"
            buttonAccessibility.text = "Enabled"
            buttonAccessibility.isEnabled = false
        } else {
            textAccessibilityStatus.text = "❌ Accessibility Service"
            buttonAccessibility.text = "Enable"
            buttonAccessibility.isEnabled = true
        }

        // Update main button
        if (hasUsage && hasAccessibility) {
            buttonSetupPermissions.text = "All Permissions Granted ✓"
            buttonSetupPermissions.isEnabled = false
        } else {
            buttonSetupPermissions.text = "Setup Permissions"
            buttonSetupPermissions.isEnabled = true
        }
    }
}