package com.example.searching4hope

import android.accessibilityservice.AccessibilityService
import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import android.util.Log
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo

class KeywordDetectionService : AccessibilityService() {

    companion object {
        private const val TAG = "KeywordDetectionService"
        private const val PREFS_NAME = "WellbeingPrefs"
        private const val EMAIL_KEY = "partner_email"
    }
    
    private lateinit var mlAnalyzer: MLAnalyzer

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        event?.let { accessibilityEvent ->
            // Only process text change and focus events
            if (accessibilityEvent.eventType == AccessibilityEvent.TYPE_VIEW_TEXT_CHANGED ||
                accessibilityEvent.eventType == AccessibilityEvent.TYPE_VIEW_FOCUSED) {
                
                Log.d(TAG, "Processing accessibility event from: ${accessibilityEvent.packageName}")
                
                // Get text content from the event
                val text = extractTextFromEvent(accessibilityEvent)
                if (text.isNotEmpty()) {
                    checkForSensitiveKeywords(text)
                }
            }
        }
    }

    private fun extractTextFromEvent(event: AccessibilityEvent): String {
        val text = StringBuilder()
        
        // Get text from event
        event.text?.forEach { charSequence ->
            text.append(charSequence.toString().lowercase())
        }
        
        // Also check content description
        event.contentDescription?.let {
            text.append(" ").append(it.toString().lowercase())
        }
        
        // Get text from source node if available
        event.source?.let { nodeInfo ->
            extractTextFromNode(nodeInfo, text)
        }
        
        return text.toString()
    }

    private fun extractTextFromNode(nodeInfo: AccessibilityNodeInfo, text: StringBuilder) {
        // Get text from current node
        nodeInfo.text?.let {
            text.append(" ").append(it.toString().lowercase())
        }
        
        // Recursively check child nodes
        for (i in 0 until nodeInfo.childCount) {
            nodeInfo.getChild(i)?.let { childNode ->
                extractTextFromNode(childNode, text)
                childNode.recycle()
            }
        }
    }

    private fun checkForSensitiveKeywords(text: String) {
        Log.d(TAG, "Analyzing text with ML: ${text.take(50)}...")
        
        if (mlAnalyzer.isConcerning(text)) {
            val score = mlAnalyzer.analyzeSentiment(text)
            Log.w(TAG, "Concerning content detected with confidence: $score")
            sendAlertEmail("ML detected concerning content (score: $score)")
        }
    }

    private fun sendAlertEmail(detectedKeyword: String) {
        val sharedPrefs = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val email = sharedPrefs.getString(EMAIL_KEY, null)
        
        if (email.isNullOrEmpty()) {
            Log.e(TAG, "No email configured for alerts")
            return
        }
        
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val emailSender = EmailSender()
                emailSender.sendAlert(email, detectedKeyword)
                Log.i(TAG, "Alert email sent to $email for keyword: $detectedKeyword")
            } catch (e: Exception) {
                Log.e(TAG, "Failed to send email alert", e)
            }
        }
    }

    override fun onInterrupt() {
        Log.d(TAG, "Accessibility service interrupted")
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        mlAnalyzer = MLAnalyzer(this)
        Log.i(TAG, "Keyword Detection Service connected with ML analyzer")
    }
}