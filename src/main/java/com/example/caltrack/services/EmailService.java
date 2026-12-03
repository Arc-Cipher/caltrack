package com.example.caltrack.services;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

/**
 * Must stay a separate bean from AuthService: @Async only works when the
 * method is called through the Spring proxy, not from inside the same class.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class EmailService {

    private final JavaMailSender mailSender;

    @Async("mailExecutor")
    public void sendOtpEmail(String toEmail, String otp) {
        try {
            SimpleMailMessage message = new SimpleMailMessage();
            message.setTo(toEmail);
            message.setSubject("CalTrack Email Verification OTP");
            message.setText("Your CalTrack verification OTP is: " + otp
                    + "\nThis OTP expires in 15 minutes.");
            mailSender.send(message);
        } catch (Exception e) {
            // Never log the OTP itself. The user can request a new one after the cooldown.
            log.error("Failed to send verification email", e);
        }
    }
}