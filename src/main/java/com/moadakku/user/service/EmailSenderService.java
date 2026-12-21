package com.moadakku.user.service;

import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class EmailSenderService {

    private final JavaMailSender javaMailSender;

    @Value("${spring.mail.username}")
    private String senderEmail;

    public void sendVerificationCode(String email, String code) {

        SimpleMailMessage message = new SimpleMailMessage();

        message.setFrom(senderEmail);
        message.setTo(email);
        message.setSubject("[모아다꾸] 이메일 인증번호 안내");

        message.setText("""
                안녕하세요. 모아다꾸입니다.

                이메일 인증번호는 다음과 같습니다.

                인증번호: %s

                인증번호는 발급 후 5분 동안 유효합니다.
                타인에게 인증번호를 공유하지 마세요.

                본인이 요청하지 않은 경우 이 메일을 무시해 주세요.

                감사합니다.
                모아다꾸 드림
                """.formatted(code));

        javaMailSender.send(message);
    }
}
