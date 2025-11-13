package com.example.searching4hope

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.*
import javax.mail.*
import javax.mail.internet.InternetAddress
import javax.mail.internet.MimeMessage

class EmailSender {
    
    companion object {
        // Use a temporary Gmail account for sending alerts
        private const val SENDER_EMAIL = "ayotwice@gmail.com"
        private const val SENDER_PASSWORD = "qxmd xcow ysgx ovwx"
    }
    
    suspend fun sendAlert(recipientEmail: String, keyword: String) {
        withContext(Dispatchers.IO) {
            try {
                val props = Properties().apply {
                    put("mail.smtp.host", "smtp.gmail.com")
                    put("mail.smtp.port", "587")
                    put("mail.smtp.auth", "true")
                    put("mail.smtp.starttls.enable", "true")
                }
                
                val session = Session.getInstance(props, object : Authenticator() {
                    override fun getPasswordAuthentication(): PasswordAuthentication {
                        return PasswordAuthentication(SENDER_EMAIL, SENDER_PASSWORD)
                    }
                })
                
                val message = MimeMessage(session).apply {
                    setFrom(InternetAddress(SENDER_EMAIL))
                    setRecipients(Message.RecipientType.TO, InternetAddress.parse(recipientEmail))
                    subject = "Searching4Hope Wellbeing Alert"
                    setText("ALERT: Your accountability partner may need support. Sensitive search detected. Please check on them.")
                }
                
                Transport.send(message)
                
            } catch (e: Exception) {
                throw e
            }
        }
    }
}