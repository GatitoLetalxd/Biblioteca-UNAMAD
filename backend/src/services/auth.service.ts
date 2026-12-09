import * as crypto from 'crypto';
import { OAuth2Client } from 'google-auth-library';
import { prisma } from '../config/prisma';
import { env } from '../config/env';
import { RolUsuario, Usuario } from '@prisma/client';
import { hashPassword, comparePassword } from '../utils/hash';
import { generateToken } from '../utils/jwt';
import { AppError } from '../middlewares/error.middleware';
import { esCarreraValida } from '../utils/carreras';
import { maskEmail, sendPasswordResetOtpEmail } from '../utils/mailer';
import { z } from 'zod';

// Esquema de validación para registro de estudiante
export const registroEstudianteSchema = z.object({
  codigo: z
    .string()
    .trim()
    .regex(/^\d{8}$/, 'El código de estudiante debe tener exactamente 8 dígitos numéricos'),
  password: z
    .string()
    .min(6, 'La contraseña debe tener al menos 6 caracteres'),
  nombre: z
    .string()
    .trim()
    .min(2, 'El primer nombre es obligatorio y debe tener al menos 2 caracteres'),
  apellido: z
    .string()
    .trim()
    .min(2, 'El primer apellido es obligatorio y debe tener al menos 2 caracteres'),
  carrera: z
    .string()
    .refine((val) => esCarreraValida(val), {
      message: 'La carrera seleccionada no es una carrera oficial válida de la UNAMAD'
    }),
  telefono: z
    .string()
    .trim()
    .min(6, 'El número de teléfono es obligatorio para notificaciones'),
  email: z
    .string()
    .trim()
    .toLowerCase()
    .email('Ingresa un correo electrónico válido')
});

export type RegistroEstudianteDTO = z.infer<typeof registroEstudianteSchema>;

// Esquema de validación para inicio de sesión (código o correo)
export const loginSchema = z.object({
  codigo: z.string().trim().min(1, 'El código universitario o correo es obligatorio'),
  password: z.string().min(1, 'La contraseña es obligatoria')
});

export type LoginDTO = z.infer<typeof loginSchema>;

export const forgotPasswordSchema = z.object({
  identificador: z.string().trim().min(3, 'Ingresa tu código universitario o correo registrado')
});

export const resetPasswordOtpSchema = z.object({
  identificador: z.string().trim().min(3, 'El identificador es obligatorio'),
  codigoOtp: z.string().trim().regex(/^\d{6}$/, 'El código de verificación debe tener 6 dígitos'),
  nuevaPassword: z.string().min(6, 'La nueva contraseña debe tener al menos 6 caracteres')
});

export const changePasswordSchema = z.object({
  passwordActual: z.string().optional(),
  nuevaPassword: z.string().min(6, 'La nueva contraseña debe tener al menos 6 caracteres')
});

export const updateEmailSchema = z.object({
  nuevoEmail: z.string().trim().toLowerCase().email('Ingresa un correo electrónico válido'),
  passwordActual: z.string().optional()
});

export const googleAuthSchema = z.object({
  idToken: z.string().min(20, 'Token de Google inválido')
});

export const googleCompleteSchema = z.object({
  idToken: z.string().min(20, 'Token de Google inválido'),
  codigo: z
    .string()
    .trim()
    .regex(/^\d{8}$/, 'El código de estudiante debe tener exactamente 8 dígitos numéricos'),
  nombre: z
    .string()
    .trim()
    .min(2, 'El primer nombre es obligatorio y debe tener al menos 2 caracteres'),
  apellido: z
    .string()
    .trim()
    .min(2, 'El primer apellido es obligatorio y debe tener al menos 2 caracteres'),
  carrera: z
    .string()
    .refine((val) => esCarreraValida(val), {
      message: 'La carrera seleccionada no es una carrera oficial válida de la UNAMAD'
    }),
  telefono: z
    .string()
    .trim()
    .min(6, 'El número de teléfono es obligatorio para notificaciones')
});

const googleOAuthClient = new OAuth2Client();

function serializeUsuario(u: Usuario) {
  return {
    id: u.id,
    codigo: u.codigo,
    nombre: u.nombre,
    apellido: u.apellido,
    carrera: u.carrera,
    telefono: u.telefono,
    email: u.email,
    rol: u.rol,
    activo: u.activo,
    debeCambiarPassword: u.debeCambiarPassword,
    googleVinculado: Boolean(u.googleId),
    createdAt: u.createdAt
  };
}

function hashOtpCode(usuarioId: number, otp: string): string {
  return crypto
    .createHash('sha256')
    .update(`${usuarioId}:${otp}`)
    .digest('hex');
}

export class AuthService {
  private async verifyGoogleIdToken(idToken: string) {
    const audiences = env.GOOGLE_CLIENT_ID
      .split(',')
      .map((id) => id.trim())
      .filter(Boolean);

    if (audiences.length === 0) {
      throw new AppError(
        'La autenticación con Google aún no está configurada en el servidor (falta GOOGLE_CLIENT_ID).',
        503
      );
    }

    try {
      const ticket = await googleOAuthClient.verifyIdToken({
        idToken,
        audience: audiences
      });
      const payload = ticket.getPayload();
      if (!payload || !payload.sub || !payload.email || payload.email_verified !== true) {
        throw new AppError('Cuenta de Google no verificada o token inválido', 401);
      }

      return {
        sub: payload.sub,
        email: payload.email.trim().toLowerCase(),
        nombre: (payload.given_name || '').trim(),
        apellido: (payload.family_name || '').trim()
      };
    } catch (error) {
      if (error instanceof AppError) throw error;
      throw new AppError('No se pudo validar el inicio de sesión con Google. Intenta nuevamente.', 401);
    }
  }

  /**
   * Registro público de alumnos (auto-asignación de rol ESTUDIANTE con correo real)
   */
  async registrarEstudiante(dto: RegistroEstudianteDTO) {
    const validated = registroEstudianteSchema.parse(dto);

    const codigoExistente = await prisma.usuario.findUnique({
      where: { codigo: validated.codigo }
    });
    if (codigoExistente) {
      throw new AppError('El código de estudiante ya se encuentra registrado en el sistema', 409);
    }

    const emailExistente = await prisma.usuario.findUnique({
      where: { email: validated.email }
    });
    if (emailExistente) {
      throw new AppError('El correo electrónico ya se encuentra registrado por otra cuenta', 409);
    }

    const hashedPassword = await hashPassword(validated.password);

    const nuevoEstudiante = await prisma.usuario.create({
      data: {
        codigo: validated.codigo,
        password: hashedPassword,
        nombre: validated.nombre,
        apellido: validated.apellido,
        carrera: validated.carrera,
        telefono: validated.telefono,
        email: validated.email,
        rol: RolUsuario.ESTUDIANTE,
        activo: true
      }
    });

    const token = generateToken({
      id: nuevoEstudiante.id,
      codigo: nuevoEstudiante.codigo,
      email: nuevoEstudiante.email,
      rol: nuevoEstudiante.rol
    });

    return {
      usuario: serializeUsuario(nuevoEstudiante),
      token
    };
  }

  /**
   * Inicio de sesión institucional para cualquier rol (por código universitario o correo)
   */
  async login(dto: LoginDTO) {
    const validated = loginSchema.parse(dto);
    const identificador = validated.codigo.trim();

    const usuario = await prisma.usuario.findFirst({
      where: {
        OR: [
          { codigo: identificador },
          { email: identificador.toLowerCase() }
        ]
      }
    });

    if (!usuario) {
      throw new AppError('Credenciales incorrectas: Código/correo o contraseña no válidos', 401);
    }

    if (!usuario.activo) {
      throw new AppError('Cuenta institucional deshabilitada. Contacte con la Dirección de Biblioteca', 403);
    }

    const passwordValida = await comparePassword(validated.password, usuario.password);
    if (!passwordValida) {
      throw new AppError('Credenciales incorrectas: Código/correo o contraseña no válidos', 401);
    }

    const token = generateToken({
      id: usuario.id,
      codigo: usuario.codigo,
      email: usuario.email,
      rol: usuario.rol
    });

    return {
      usuario: serializeUsuario(usuario),
      token
    };
  }

  /**
   * Consulta del perfil autenticado a partir del ID en el token
   */
  async obtenerPerfil(usuarioId: number) {
    const usuario = await prisma.usuario.findUnique({
      where: { id: usuarioId }
    });

    if (!usuario) {
      throw new AppError('Usuario no encontrado', 404);
    }

    return serializeUsuario(usuario);
  }

  /**
   * Solicita un código OTP de 6 dígitos al correo real registrado del usuario
   */
  async solicitarRecuperacionPassword(dto: unknown) {
    const validated = forgotPasswordSchema.parse(dto);
    const identificador = validated.identificador.trim();

    const usuario = await prisma.usuario.findFirst({
      where: {
        OR: [
          { codigo: identificador },
          { email: identificador.toLowerCase() }
        ]
      }
    });

    if (!usuario || !usuario.activo) {
      return {
        correoEnmascarado: null as string | null,
        expiraEnMinutos: env.OTP_EXPIRES_MINUTES
      };
    }

    const now = new Date();
    const ultimoToken = await prisma.passwordResetToken.findFirst({
      where: { usuarioId: usuario.id },
      orderBy: { createdAt: 'desc' }
    });

    if (ultimoToken && now.getTime() - ultimoToken.createdAt.getTime() < 60_000) {
      throw new AppError('Espera 1 minuto antes de solicitar otro código de verificación', 429);
    }

    const otpCode = crypto.randomInt(100000, 1000000).toString();
    const codeHash = hashOtpCode(usuario.id, otpCode);
    const expiresAt = new Date(now.getTime() + env.OTP_EXPIRES_MINUTES * 60_000);

    await prisma.$transaction([
      prisma.passwordResetToken.updateMany({
        where: { usuarioId: usuario.id, usedAt: null },
        data: { usedAt: now }
      }),
      prisma.passwordResetToken.create({
        data: {
          usuarioId: usuario.id,
          codeHash,
          expiresAt
        }
      })
    ]);

    await sendPasswordResetOtpEmail(
      usuario.email,
      `${usuario.nombre} ${usuario.apellido}`.trim(),
      otpCode,
      env.OTP_EXPIRES_MINUTES
    );

    return {
      correoEnmascarado: maskEmail(usuario.email),
      expiraEnMinutos: env.OTP_EXPIRES_MINUTES
    };
  }

  /**
   * Valida el OTP recibido y actualiza la contraseña en PostgreSQL
   */
  async restablecerPasswordConOtp(dto: unknown) {
    const validated = resetPasswordOtpSchema.parse(dto);
    const identificador = validated.identificador.trim();

    const usuario = await prisma.usuario.findFirst({
      where: {
        OR: [
          { codigo: identificador },
          { email: identificador.toLowerCase() }
        ]
      }
    });

    if (!usuario || !usuario.activo) {
      throw new AppError('Código de verificación inválido o expirado.', 400);
    }

    const now = new Date();
    const tokenRecord = await prisma.passwordResetToken.findFirst({
      where: {
        usuarioId: usuario.id,
        usedAt: null,
        expiresAt: { gt: now }
      },
      orderBy: { createdAt: 'desc' }
    });

    if (!tokenRecord) {
      throw new AppError('El código de verificación es inválido o ha expirado. Solicita uno nuevo.', 400);
    }

    if (tokenRecord.attempts >= 5) {
      await prisma.passwordResetToken.update({
        where: { id: tokenRecord.id },
        data: { usedAt: now }
      });
      throw new AppError('Se excedió el límite de intentos. Solicita un nuevo código.', 429);
    }

    const expectedBuf = Buffer.from(tokenRecord.codeHash, 'hex');
    const actualBuf = Buffer.from(hashOtpCode(usuario.id, validated.codigoOtp), 'hex');
    const matches =
      expectedBuf.length === actualBuf.length &&
      crypto.timingSafeEqual(expectedBuf, actualBuf);

    if (!matches) {
      const nextAttempts = tokenRecord.attempts + 1;
      await prisma.passwordResetToken.update({
        where: { id: tokenRecord.id },
        data: {
          attempts: nextAttempts,
          ...(nextAttempts >= 5 ? { usedAt: now } : {})
        }
      });
      throw new AppError('Código de verificación incorrecto.', 400);
    }

    const hashedPassword = await hashPassword(validated.nuevaPassword);

    await prisma.$transaction([
      prisma.usuario.update({
        where: { id: usuario.id },
        data: {
          password: hashedPassword,
          debeCambiarPassword: false
        }
      }),
      prisma.passwordResetToken.updateMany({
        where: { usuarioId: usuario.id, usedAt: null },
        data: { usedAt: now }
      })
    ]);
  }

  /**
   * Cambio de contraseña autenticado (también utilizado tras reset temporal de Admin)
   */
  async cambiarPassword(usuarioId: number, dto: unknown) {
    const validated = changePasswordSchema.parse(dto);
    const usuario = await prisma.usuario.findUnique({ where: { id: usuarioId } });

    if (!usuario) {
      throw new AppError('Usuario no encontrado', 404);
    }

    const currentProvided = validated.passwordActual?.trim() ?? '';
    if (!usuario.googleId || currentProvided.length > 0) {
      if (!currentProvided) {
        throw new AppError('Debes ingresar tu contraseña actual', 400);
      }
      const valida = await comparePassword(currentProvided, usuario.password);
      if (!valida) {
        throw new AppError('La contraseña actual es incorrecta', 401);
      }
    }

    const hashedPassword = await hashPassword(validated.nuevaPassword);
    const actualizado = await prisma.usuario.update({
      where: { id: usuarioId },
      data: {
        password: hashedPassword,
        debeCambiarPassword: false
      }
    });

    return serializeUsuario(actualizado);
  }

  /**
   * Actualización del correo del usuario autenticado
   */
  async actualizarEmail(usuarioId: number, dto: unknown) {
    const validated = updateEmailSchema.parse(dto);
    const usuario = await prisma.usuario.findUnique({ where: { id: usuarioId } });

    if (!usuario) {
      throw new AppError('Usuario no encontrado', 404);
    }

    if (!usuario.googleId) {
      const currentProvided = validated.passwordActual?.trim() ?? '';
      if (!currentProvided) {
        throw new AppError('Ingresa tu contraseña actual para confirmar el cambio de correo', 400);
      }
      const valida = await comparePassword(currentProvided, usuario.password);
      if (!valida) {
        throw new AppError('La contraseña actual es incorrecta', 401);
      }
    }

    const conflicto = await prisma.usuario.findFirst({
      where: {
        email: validated.nuevoEmail,
        NOT: { id: usuarioId }
      }
    });
    if (conflicto) {
      throw new AppError('Ese correo electrónico ya está asociado a otra cuenta', 409);
    }

    const actualizado = await prisma.usuario.update({
      where: { id: usuarioId },
      data: { email: validated.nuevoEmail }
    });

    return serializeUsuario(actualizado);
  }

  /**
   * Inicio de sesión con Google OAuth 2.0 (si la cuenta no existe, solicita completar datos académicos)
   */
  async autenticarConGoogle(dto: unknown) {
    const validated = googleAuthSchema.parse(dto);
    const googleUser = await this.verifyGoogleIdToken(validated.idToken);

    let usuario = await prisma.usuario.findFirst({
      where: {
        OR: [
          { googleId: googleUser.sub },
          { email: googleUser.email }
        ]
      }
    });

    if (!usuario) {
      return {
        needsRegistration: true as const,
        googleProfile: {
          email: googleUser.email,
          nombre: googleUser.nombre,
          apellido: googleUser.apellido
        }
      };
    }

    if (!usuario.activo) {
      throw new AppError('Cuenta institucional deshabilitada. Contacte con la Dirección de Biblioteca', 403);
    }

    if (!usuario.googleId) {
      usuario = await prisma.usuario.update({
        where: { id: usuario.id },
        data: { googleId: googleUser.sub }
      });
    }

    const token = generateToken({
      id: usuario.id,
      codigo: usuario.codigo,
      email: usuario.email,
      rol: usuario.rol
    });

    return {
      needsRegistration: false as const,
      usuario: serializeUsuario(usuario),
      token
    };
  }

  /**
   * Completa el registro de estudiante nuevo autenticado mediante Google OAuth
   */
  async completarRegistroGoogle(dto: unknown) {
    const validated = googleCompleteSchema.parse(dto);
    const googleUser = await this.verifyGoogleIdToken(validated.idToken);

    const codigoExiste = await prisma.usuario.findUnique({
      where: { codigo: validated.codigo }
    });
    if (codigoExiste) {
      throw new AppError('El código de estudiante ya se encuentra registrado en el sistema', 409);
    }

    const cuentaExiste = await prisma.usuario.findFirst({
      where: {
        OR: [
          { googleId: googleUser.sub },
          { email: googleUser.email }
        ]
      }
    });
    if (cuentaExiste) {
      throw new AppError('Esta cuenta o correo de Google ya se encuentra registrada', 409);
    }

    const randomPassword = crypto.randomBytes(32).toString('hex');
    const hashedPassword = await hashPassword(randomPassword);

    const nuevoEstudiante = await prisma.usuario.create({
      data: {
        codigo: validated.codigo,
        password: hashedPassword,
        nombre: validated.nombre,
        apellido: validated.apellido,
        carrera: validated.carrera,
        telefono: validated.telefono,
        email: googleUser.email,
        googleId: googleUser.sub,
        debeCambiarPassword: false,
        rol: RolUsuario.ESTUDIANTE,
        activo: true
      }
    });

    const token = generateToken({
      id: nuevoEstudiante.id,
      codigo: nuevoEstudiante.codigo,
      email: nuevoEstudiante.email,
      rol: nuevoEstudiante.rol
    });

    return {
      needsRegistration: false as const,
      usuario: serializeUsuario(nuevoEstudiante),
      token
    };
  }
}
