package com.example.searching4hope

import android.accessibilityservice.AccessibilityService
import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import android.graphics.Bitmap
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
    private lateinit var visualAnalyzer: VisualContentAnalyzer
    private val alertedContentHashes = mutableSetOf<Int>()
    private var currentPageUrl = ""

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        event?.let { accessibilityEvent ->
            // Process multiple event types to catch all content changes
            when (accessibilityEvent.eventType) {
                AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED,
                AccessibilityEvent.TYPE_VIEW_TEXT_CHANGED,
                AccessibilityEvent.TYPE_VIEW_FOCUSED,
                AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED -> {
                    
                    Log.d(TAG, "Processing event type ${accessibilityEvent.eventType} from: ${accessibilityEvent.packageName}")
                    
                    // Analyze all visible text content on screen
                    analyzeScreenContent(accessibilityEvent)
                }
            }
        }
    }

    private fun analyzeScreenContent(event: AccessibilityEvent) {
        try {
            // Get root node to analyze entire screen
            val rootNode = rootInActiveWindow ?: event.source
            rootNode?.let { node ->
                val allText = StringBuilder()
                val urlText = StringBuilder()
                
                extractAllTextFromScreen(node, allText, urlText)
                
                val screenText = allText.toString()
                val detectedUrl = urlText.toString()
                
                // Check if we're on a new page
                if (detectedUrl != currentPageUrl && detectedUrl.isNotEmpty()) {
                    currentPageUrl = detectedUrl
                    alertedContentHashes.clear() // Reset for new page
                    Log.d(TAG, "New page detected: $detectedUrl")
                }
                
                if (screenText.isNotEmpty()) {
                    Log.d(TAG, "Analyzing screen content: ${screenText.take(100)}...")
                    checkForSensitiveKeywords(screenText)
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error analyzing screen content", e)
        }
    }
    
    private fun extractAllTextFromScreen(nodeInfo: AccessibilityNodeInfo, text: StringBuilder, urlText: StringBuilder) {
        // Get text from current node
        nodeInfo.text?.let { nodeText ->
            val textStr = nodeText.toString()
            text.append(" ").append(textStr.lowercase())
            
            // Check if this looks like a URL (for page tracking)
            if (textStr.contains("http") || textStr.contains(".com") || textStr.contains(".org")) {
                urlText.append(" ").append(textStr)
            }
        }
        
        // Get content description
        nodeInfo.contentDescription?.let {
            text.append(" ").append(it.toString().lowercase())
        }
        
        // Recursively check all child nodes
        for (i in 0 until nodeInfo.childCount) {
            try {
                nodeInfo.getChild(i)?.let { childNode ->
                    extractAllTextFromScreen(childNode, text, urlText)
                    childNode.recycle()
                }
            } catch (e: Exception) {
                // Continue if a child node fails
            }
        }
    }



    private fun checkForSensitiveKeywords(text: String) {
        Log.d(TAG, "Analyzing text with ML: ${text.take(50)}...")
        
        if (mlAnalyzer.isConcerning(text)) {
            val score = mlAnalyzer.analyzeSentiment(text)
            Log.w(TAG, "Concerning content detected with confidence: $score")
            
            // Create unique hash for this concerning content
            val contentHash = "$currentPageUrl-${text.take(200)}".hashCode()
            
            if (!alertedContentHashes.contains(contentHash)) {
                alertedContentHashes.add(contentHash)
                val alertMessage = "Concerning content detected on: $currentPageUrl (confidence: $score)"
                sendAlertEmail(alertMessage)
                
                // Limit stored hashes to prevent memory issues
                if (alertedContentHashes.size > 50) {
                    alertedContentHashes.clear()
                }
            } else {
                Log.d(TAG, "Alert skipped - already sent for this content")
            }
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

    private fun analyzeVisualContent(nodeInfo: AccessibilityNodeInfo) {
        try {
            // Take screenshot of the current screen
            val screenshot = takeScreenshot()
            screenshot?.let { bitmap ->
                val result = visualAnalyzer.analyzeScreenContent(bitmap)
                result?.let { concerningContent ->
                    val contentHash = "visual-$currentPageUrl".hashCode()
                    if (!alertedContentHashes.contains(contentHash)) {
                        alertedContentHashes.add(contentHash)
                        Log.w(TAG, "Visual content concern: $concerningContent")
                        sendAlertEmail("Visual content: $concerningContent")
                    }
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error analyzing visual content", e)
        }
    }
    
    private fun takeScreenshot(): Bitmap? {
        return try {
            // This requires additional permissions and setup
            // For now, return null - full implementation needs MediaProjection
            null
        } catch (e: Exception) {
            Log.e(TAG, "Failed to take screenshot", e)
            null
        }
    }

    override fun onInterrupt() {
        Log.d(TAG, "Accessibility service interrupted")
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        mlAnalyzer = MLAnalyzer(this)
        visualAnalyzer = VisualContentAnalyzer(this)
        Log.i(TAG, "Detection Service connected with ML and visual analyzers")
    }
}