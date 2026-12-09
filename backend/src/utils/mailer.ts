import nodemailer from 'nodemailer';
import { env } from '../config/env';
import { AppError } from '../middlewares/error.middleware';

/**
 * Masks an email address preserving the beginning and end of the local part.
 */
export function maskEmail(email: string): string {
  const clean = email.trim();
  const atIndex = clean.indexOf('@');
  if (atIndex <= 0) return '***';

  const local = clean.slice(0, atIndex);
  const domain = clean.slice(atIndex + 1);

  const maskedLocal = whenMaskedLocal(local);
  return `${maskedLocal}@${domain}`;
}

function whenMaskedLocal(local: string): string {
  if (local.length <= 2) {
    return `${local[0]}***`;
  }
  if (local.length <= 4) {
    return `${local[0]}***${local[local.length - 1]}`;
  }
  return `${local.slice(0, 2)}***${local[local.length - 1]}`;
}

export function isSmtpConfigured(): boolean {
  return Boolean(env.SMTP_HOST.trim() && env.SMTP_USER.trim() && env.SMTP_PASS.trim());
}

export interface SendOtpResult {
  sent: boolean;
  mode: 'smtp' | 'console';
}

/**
 * Sends a 6-digit password recovery OTP code to the user's registered email.
 */
export async function sendPasswordResetOtpEmail(
  toEmail: string,
  nombre: string,
  otpCode: string,
  expiresMinutes: number
): Promise<SendOtpResult> {
  if (!isSmtpConfigured()) {
    if (env.NODE_ENV === 'production') {
      throw new AppError(
        'El servicio de correo (SMTP) no está configurado en el servidor. Solicita restablecimiento en ventanilla con un Administrador.',
        503
      );
    }

    console.info(
      `[DEV OTP] Código de recuperación para ${toEmail} (${nombre}): ${otpCode} (expira en ${expiresMinutes} min)`
    );
    return { sent: false, mode: 'console' };
  }

  const transporter = nodemailer.createTransport({
    host: env.SMTP_HOST.trim(),
    port: env.SMTP_PORT,
    secure: env.SMTP_SECURE,
    auth: {
      user: env.SMTP_USER.trim(),
      pass: env.SMTP_PASS
    }
  });

  const safeName = nombre.trim() || 'Usuario';
  const subject = 'Código de recuperación de contraseña — Biblioteca Central UNAMAD';
  const text = [
    `Hola ${safeName},`,
    '',
    'Recibimos una solicitud para restablecer la contraseña de tu cuenta en la Biblioteca Central UNAMAD.',
    '',
    `Tu código de verificación es: ${otpCode}`,
    `Este código es válido durante ${expiresMinutes} minutos.`,
    '',
    'Si no solicitaste este cambio, puedes ignorar este mensaje.'
  ].join('\n');

  const html = `
    <div style="font-family: Arial, sans-serif; max-width: 520px; margin: 0 auto; color: #0F172A; border: 1px solid #CBD5E1; border-radius: 12px; padding: 24px;">
      <h2 style="color: #164E3F; margin-top: 0;">Biblioteca Central — UNAMAD</h2>
      <p>Hola <strong>${safeName}</strong>,</p>
      <p>Recibimos una solicitud para restablecer la contraseña de tu cuenta.</p>
      <div style="background: #F1F5F9; border-left: 4px solid #164E3F; padding: 16px; margin: 20px 0; text-align: center;">
        <span style="font-size: 12px; color: #475569; display: block; margin-bottom: 6px;">CÓDIGO DE VERIFICACIÓN</span>
        <span style="font-size: 28px; font-weight: bold; letter-spacing: 6px; color: #164E3F;">${otpCode}</span>
      </div>
      <p style="font-size: 13px; color: #334155;">Este código expira en <strong>${expiresMinutes} minutos</strong> y admite un máximo de 5 intentos.</p>
      <p style="font-size: 12px; color: #64748B;">Si no solicitaste restablecer tu contraseña, ignora este correo.</p>
    </div>
  `.trim();

  await transporter.sendMail({
    from: env.SMTP_FROM,
    to: toEmail,
    subject,
    text,
    html
  });

  return { sent: true, mode: 'smtp' };
}
