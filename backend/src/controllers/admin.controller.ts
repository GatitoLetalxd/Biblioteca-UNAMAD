import { Request, Response, NextFunction } from 'express';
import { AdminService } from '../services/admin.service';
import { AppError } from '../middlewares/error.middleware';

const adminService = new AdminService();

export class AdminController {
  async crearPersonal(req: Request, res: Response, next: NextFunction) {
    try {
      const result = await adminService.crearPersonal(req.body);
      res.status(201).json({
        success: true,
        message: `Usuario creado exitosamente con rol ${result.rol}`,
        data: result
      });
    } catch (error) {
      next(error);
    }
  }

  async listarPersonal(_req: Request, res: Response, next: NextFunction) {
    try {
      const result = await adminService.listarPersonal();
      res.status(200).json({
        success: true,
        total: result.length,
        data: result
      });
    } catch (error) {
      next(error);
    }
  }

  async buscarUsuarios(req: Request, res: Response, next: NextFunction) {
    try {
      const q = typeof req.query.q === 'string' ? req.query.q : undefined;
      const result = await adminService.buscarUsuarios(q);
      res.status(200).json({
        success: true,
        total: result.length,
        data: result
      });
    } catch (error) {
      next(error);
    }
  }

  async restablecerPassword(req: Request, res: Response, next: NextFunction) {
    try {
      const targetId = Number(req.params.id);
      if (!Number.isInteger(targetId) || targetId <= 0) {
        throw new AppError('ID de usuario inválido', 400);
      }
      const result = await adminService.restablecerPasswordUsuario(targetId, req.user!.id);
      res.status(200).json({
        success: true,
        message: `Contraseña temporal generada para ${result.codigo}`,
        data: result
      });
    } catch (error) {
      next(error);
    }
  }

  async actualizarEmailUsuario(req: Request, res: Response, next: NextFunction) {
    try {
      const targetId = Number(req.params.id);
      if (!Number.isInteger(targetId) || targetId <= 0) {
        throw new AppError('ID de usuario inválido', 400);
      }
      const result = await adminService.actualizarEmailUsuario(targetId, req.body);
      res.status(200).json({
        success: true,
        message: 'Correo del usuario actualizado correctamente',
        data: result
      });
    } catch (error) {
      next(error);
    }
  }
}
