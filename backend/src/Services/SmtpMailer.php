<?php
declare(strict_types=1);

namespace RouteMate\Services;

require_once dirname(__DIR__, 2) . '/config/env.php';

/**
 * Lightweight pure-PHP SMTP client supporting STARTTLS (port 587) and SSL (port 465)
 * for sending Gmail OTP verification emails using .env credentials.
 */
class SmtpMailer {
    private static function envVal(string $key, string $default = ''): string {
        $v = $_ENV[$key] ?? $_SERVER[$key] ?? getenv($key);
        if ($v === false || $v === null) {
            return $default;
        }
        return trim((string)$v);
    }

    private static function getNormalizedPass(): string {
        // Gmail App Passwords are 16 chars; strip spaces if copied as "xxxx xxxx xxxx xxxx"
        return str_replace(' ', '', self::envVal('SMTP_PASS'));
    }

    public static function isConfigured(): bool {
        $user = self::envVal('SMTP_USER');
        $pass = self::getNormalizedPass();
        return $user !== '' && $pass !== '';
    }

    public static function sendOtpEmail(string $toEmail, string $recipientName, string $otp): void {
        $host = self::envVal('SMTP_HOST', 'smtp.gmail.com');
        $port = (int)self::envVal('SMTP_PORT', '587');
        $encryption = strtolower(self::envVal('SMTP_ENCRYPTION', $port === 465 ? 'ssl' : 'tls'));
        $user = self::envVal('SMTP_USER');
        $pass = self::getNormalizedPass();
        $fromEmail = self::envVal('SMTP_FROM_EMAIL', $user);
        $fromName = self::envVal('SMTP_FROM_NAME', 'RouteMate');

        if ($user === '' || $pass === '') {
            throw new \RuntimeException('Email OTP service is not configured on the server. Please configure SMTP_USER and SMTP_PASS in backend/.env.');
        }

        $safeName = htmlspecialchars($recipientName !== '' ? $recipientName : 'Rider', ENT_QUOTES, 'UTF-8');
        $safeOtp = htmlspecialchars($otp, ENT_QUOTES, 'UTF-8');
        $subject = 'RouteMate - Your Gmail Verification OTP';

        $htmlBody = "<!DOCTYPE html><html><body style='font-family:Arial,sans-serif;background:#f4f7fb;padding:24px;'>"
            . "<div style='max-width:480px;margin:0 auto;background:#ffffff;border-radius:12px;padding:24px;border:1px solid #e2e8f0;'>"
            . "<h2 style='color:#101D40;margin-top:0;'>RouteMate Email Verification</h2>"
            . "<p>Hi {$safeName},</p>"
            . "<p>Use the 6-digit One-Time Password (OTP) below to verify your Gmail address:</p>"
            . "<div style='font-size:28px;font-weight:bold;letter-spacing:8px;color:#1764C0;background:#EDF5FF;padding:16px;text-align:center;border-radius:8px;margin:18px 0;'>{$safeOtp}</div>"
            . "<p style='color:#475569;font-size:13px;'>This OTP expires in <strong>5 minutes</strong>. Do not share this code with anyone.</p>"
            . "<p style='color:#94a3b8;font-size:12px;margin-bottom:0;'>If you did not request this, you can safely ignore this email.</p>"
            . "</div></body></html>";

        $textBody = "Hi {$recipientName},\n\nYour RouteMate Gmail verification OTP is: {$otp}\nThis code expires in 5 minutes.\n";

        $transport = ($encryption === 'ssl' || $port === 465) ? "ssl://{$host}:{$port}" : "tcp://{$host}:{$port}";
        $errno = 0;
        $errstr = '';
        $socket = @stream_socket_client($transport, $errno, $errstr, 15);
        if (!$socket) {
            error_log("SmtpMailer connection failed to {$host}:{$port} ({$errstr})");
            throw new \RuntimeException("Unable to connect to SMTP server ({$errstr})");
        }
        stream_set_timeout($socket, 15);

        try {
            self::expectCode($socket, 220);
            $ehloHost = $_SERVER['SERVER_NAME'] ?? 'localhost';
            self::sendCmd($socket, "EHLO {$ehloHost}", 250);

            if ($encryption !== 'ssl' && $port !== 465) {
                self::sendCmd($socket, "STARTTLS", 220);
                if (!@stream_socket_enable_crypto($socket, true, STREAM_CRYPTO_METHOD_TLS_CLIENT)) {
                    throw new \RuntimeException('Failed to establish TLS encryption with SMTP server');
                }
                self::sendCmd($socket, "EHLO {$ehloHost}", 250);
            }

            self::sendCmd($socket, "AUTH LOGIN", 334);
            self::sendCmd($socket, base64_encode($user), 334);
            self::sendCmd($socket, base64_encode($pass), 235);

            self::sendCmd($socket, "MAIL FROM:<{$fromEmail}>", 250);
            self::sendCmd($socket, "RCPT TO:<{$toEmail}>", 250);
            self::sendCmd($socket, "DATA", 354);

            $boundary = 'rm_' . bin2hex(random_bytes(8));
            $headers = [
                "From: =?UTF-8?B?" . base64_encode($fromName) . "?= <{$fromEmail}>",
                "To: <{$toEmail}>",
                "Subject: =?UTF-8?B?" . base64_encode($subject) . "?=",
                "MIME-Version: 1.0",
                "Content-Type: multipart/alternative; boundary=\"{$boundary}\"",
            ];

            $payload = implode("\r\n", $headers) . "\r\n\r\n"
                . "--{$boundary}\r\n"
                . "Content-Type: text/plain; charset=UTF-8\r\nContent-Transfer-Encoding: 8bit\r\n\r\n"
                . $textBody . "\r\n\r\n"
                . "--{$boundary}\r\n"
                . "Content-Type: text/html; charset=UTF-8\r\nContent-Transfer-Encoding: 8bit\r\n\r\n"
                . $htmlBody . "\r\n\r\n"
                . "--{$boundary}--\r\n.";

            fwrite($socket, $payload . "\r\n");
            self::expectCode($socket, 250);
            @fwrite($socket, "QUIT\r\n");
            error_log("SmtpMailer: OTP email delivered via {$host}:{$port}");
        } finally {
            @fclose($socket);
        }
    }

    private static function sendCmd($socket, string $cmd, int $expectedCode): void {
        fwrite($socket, $cmd . "\r\n");
        self::expectCode($socket, $expectedCode);
    }

    private static function expectCode($socket, int $expectedCode): void {
        $resp = '';
        while (($line = fgets($socket, 515)) !== false) {
            $resp .= $line;
            if (strlen($line) < 4 || $line[3] === ' ') {
                break;
            }
        }
        $code = (int)substr(trim($resp), 0, 3);
        if ($code !== $expectedCode) {
            throw new \RuntimeException("SMTP error (expected {$expectedCode}, got {$code})");
        }
    }
}
