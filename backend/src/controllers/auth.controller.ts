import { Request, Response, NextFunction } from 'express';
import { AuthService } from '../services/auth.service';

const authService = new AuthService();

export class AuthController {
  async register(req: Request, res: Response, next: NextFunction) {
    try {
      const result = await authService.registrarEstudiante(req.body);
      res.status(201).json({
        success: true,
        message: 'Estudiante registrado exitosamente con rol ESTUDIANTE',
        data: result
      });
    } catch (error) {
      next(error);
    }
  }

  async login(req: Request, res: Response, next: NextFunction) {
    try {
      const result = await authService.login(req.body);
      res.status(200).json({
        success: true,
        message: 'Autenticación exitosa',
        data: result
      });
    } catch (error) {
      next(error);
    }
  }

  async me(req: Request, res: Response, next: NextFunction) {
    try {
      const usuarioId = req.user!.id;
      const result = await authService.obtenerPerfil(usuarioId);
      res.status(200).json({
        success: true,
        data: result
      });
    } catch (error) {
      next(error);
    }
  }

  async forgotPassword(req: Request, res: Response, next: NextFunction) {
    try {
      const result = await authService.solicitarRecuperacionPassword(req.body);
      const message = result.correoEnmascarado
        ? `Si la cuenta existe, enviamos un código de verificación a ${result.correoEnmascarado}.`
        : 'Si la cuenta existe y está activa, enviamos un código de verificación a su correo registrado.';
      res.status(200).json({
        success: true,
        message,
        data: result
      });
    } catch (error) {
      next(error);
    }
  }

  async resetPassword(req: Request, res: Response, next: NextFunction) {
    try {
      await authService.restablecerPasswordConOtp(req.body);
      res.status(200).json({
        success: true,
        message: 'Contraseña restablecida exitosamente. Ya puedes iniciar sesión.'
      });
    } catch (error) {
      next(error);
    }
  }

  async changePassword(req: Request, res: Response, next: NextFunction) {
    try {
      const usuarioId = req.user!.id;
      const result = await authService.cambiarPassword(usuarioId, req.body);
      res.status(200).json({
        success: true,
        message: 'Contraseña actualizada correctamente',
        data: result
      });
    } catch (error) {
      next(error);
    }
  }

  async updateEmail(req: Request, res: Response, next: NextFunction) {
    try {
      const usuarioId = req.user!.id;
      const result = await authService.actualizarEmail(usuarioId, req.body);
      res.status(200).json({
        success: true,
        message: 'Correo electrónico actualizado correctamente',
        data: result
      });
    } catch (error) {
      next(error);
    }
  }

  async googleAuth(req: Request, res: Response, next: NextFunction) {
    try {
      const result = await authService.autenticarConGoogle(req.body);
      res.status(200).json({
        success: true,
        message: result.needsRegistration
          ? 'Cuenta de Google verificada. Completa tus datos académicos para finalizar.'
          : 'Autenticación con Google exitosa',
        data: result
      });
    } catch (error) {
      next(error);
    }
  }

  async googleComplete(req: Request, res: Response, next: NextFunction) {
    try {
      const result = await authService.completarRegistroGoogle(req.body);
      res.status(201).json({
        success: true,
        message: 'Registro completado exitosamente con Google',
        data: result
      });
    } catch (error) {
      next(error);
    }
  }
}
