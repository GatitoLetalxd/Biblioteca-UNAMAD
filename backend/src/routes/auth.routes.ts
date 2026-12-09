import { Router } from 'express';
import { AuthController } from '../controllers/auth.controller';
import { authMiddleware } from '../middlewares/auth.middleware';

const router = Router();
const authController = new AuthController();

// POST /api/v1/auth/register -> Registro público de estudiantes (código 8 dígitos, rol automático ESTUDIANTE)
router.post('/register', authController.register);

// POST /api/v1/auth/login -> Inicio de sesión institucional para cualquier rol (código o correo)
router.post('/login', authController.login);

// POST /api/v1/auth/forgot-password -> Solicita código OTP de recuperación por correo
router.post('/forgot-password', authController.forgotPassword);

// POST /api/v1/auth/reset-password -> Verifica OTP y restablece la contraseña
router.post('/reset-password', authController.resetPassword);

// POST /api/v1/auth/google -> Autenticación con Google OAuth (o detección de registro incompleto)
router.post('/google', authController.googleAuth);

// POST /api/v1/auth/google/complete -> Completa registro de estudiante autenticado con Google
router.post('/google/complete', authController.googleComplete);

// GET /api/v1/auth/me -> Datos del usuario autenticado actual
router.get('/me', authMiddleware, authController.me);

// PUT /api/v1/auth/change-password -> Cambio de contraseña autenticado
router.put('/change-password', authMiddleware, authController.changePassword);

// PUT /api/v1/auth/me/email -> Actualización del correo del usuario autenticado
router.put('/me/email', authMiddleware, authController.updateEmail);

export default router;
