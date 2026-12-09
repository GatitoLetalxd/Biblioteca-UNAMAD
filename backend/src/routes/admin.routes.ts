import { Router } from 'express';
import { AdminController } from '../controllers/admin.controller';
import { authMiddleware } from '../middlewares/auth.middleware';
import { roleMiddleware } from '../middlewares/role.middleware';
import { RolUsuario } from '@prisma/client';

const router = Router();
const adminController = new AdminController();

// Todas las rutas de administración requieren estar autenticado y tener rol ADMIN
router.use(authMiddleware, roleMiddleware(RolUsuario.ADMIN));

// POST /api/v1/admin/usuarios -> Crear usuario con rol BIBLIOTECARIO o ADMIN únicamente
router.post('/usuarios', adminController.crearPersonal);

// GET /api/v1/admin/usuarios -> Listar usuarios de administración y biblioteca
router.get('/usuarios', adminController.listarPersonal);

// GET /api/v1/admin/usuarios/buscar?q=... -> Buscar usuarios de todos los roles
router.get('/usuarios/buscar', adminController.buscarUsuarios);

// PUT /api/v1/admin/usuarios/:id/reset-password -> Genera contraseña temporal y exige cambio al ingresar
router.put('/usuarios/:id/reset-password', adminController.restablecerPassword);

// PUT /api/v1/admin/usuarios/:id/email -> Corrige el correo registrado de un usuario
router.put('/usuarios/:id/email', adminController.actualizarEmailUsuario);

export default router;
