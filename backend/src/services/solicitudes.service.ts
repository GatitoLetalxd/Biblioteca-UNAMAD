import { prisma } from '../config/prisma';
import { EstadoSolicitud, EstadoPrestamo, FormatoLibro } from '@prisma/client';
import { AppError } from '../middlewares/error.middleware';
import { realtimeBroker } from '../utils/realtime';
import { z } from 'zod';

export const crearSolicitudSchema = z.object({
  libroId: z.number().int().positive('El ID del libro es obligatorio'),
  diasSolicitados: z.number().int().refine((val) => [3, 7, 14].includes(val), {
    message: 'El plazo de préstamo debe ser de 3, 7 o 14 días'
  }),
  notas: z.string().optional()
});

export type CrearSolicitudDTO = z.infer<typeof crearSolicitudSchema>;

export class SolicitudesService {
  /**
   * Estudiante emite solicitud de préstamo de libro físico
   * Incluye CANDADO DE SOLVENCIA (Bloqueo por multas pendientes o libros vencidos)
   */
  async crearSolicitud(usuarioId: number, dto: CrearSolicitudDTO) {
    const validated = crearSolicitudSchema.parse(dto);

    // 1. Candado de Solvencia: Verificar si el alumno tiene multas impagas
    const multasPendientes = await prisma.multa.count({
      where: {
        usuarioId,
        estado: 'PENDIENTE'
      }
    });

    if (multasPendientes > 0) {
      throw new AppError(
        'Cuenta no solvente: Tienes multas pendientes de pago por mora. Acércate a la ventanilla de biblioteca para cancelar y reactivar tus servicios.',
        403
      );
    }

    // 2. Candado de Solvencia: Verificar si tiene libros físicos vencidos en su poder
    const now = new Date();
    const prestamosVencidos = await prisma.prestamo.count({
      where: {
        usuarioId,
        OR: [
          { estado: EstadoPrestamo.VENCIDO },
          {
            estado: EstadoPrestamo.ACTIVO,
            fechaDevolucionEstimada: { lt: now }
          }
        ]
      }
    });

    if (prestamosVencidos > 0) {
      throw new AppError(
        'Cuenta no solvente: Tienes libros físicos vencidos pendientes de devolución. Entrega los ejemplares antes de solicitar nuevos préstamos.',
        403
      );
    }

    // 3. Validar libro y disponibilidad
    const libro = await prisma.libro.findUnique({
      where: { id: validated.libroId }
    });

    if (!libro) {
      throw new AppError('El libro solicitado no existe', 404);
    }

    if (libro.formato === FormatoLibro.DIGITAL) {
      throw new AppError('Este libro es 100% digital y no requiere solicitud física. Puedes leerlo y descargarlo directamente.', 400);
    }

    if (libro.ejemplaresDisponibles <= 0) {
      throw new AppError('No hay ejemplares físicos disponibles en estante actualmente', 400);
    }

    const solicitudDuplicada = await prisma.solicitudPrestamo.count({
      where: {
        usuarioId,
        libroId: validated.libroId,
        estado: EstadoSolicitud.PENDIENTE
      }
    });
    if (solicitudDuplicada > 0) {
      throw new AppError('Ya tienes una solicitud pendiente para este libro.', 409);
    }

    const prestamoActivoMismoLibro = await prisma.prestamo.count({
      where: {
        usuarioId,
        libroId: validated.libroId,
        estado: { in: [EstadoPrestamo.ACTIVO, EstadoPrestamo.VENCIDO] }
      }
    });
    if (prestamoActivoMismoLibro > 0) {
      throw new AppError('Ya tienes un ejemplar de este libro en préstamo activo.', 409);
    }

    // 4. Obtener datos del estudiante
    const estudiante = await prisma.usuario.findUnique({
      where: { id: usuarioId }
    });

    if (!estudiante) {
      throw new AppError('Estudiante no encontrado', 404);
    }

    // 5. Crear la solicitud en estado PENDIENTE
    const created = await prisma.solicitudPrestamo.create({
      data: {
        usuarioId,
        libroId: validated.libroId,
        codigoEstudiante: estudiante.codigo,
        nombreEstudiante: `${estudiante.nombre} ${estudiante.apellido}`,
        carreraEstudiante: estudiante.carrera || 'Pregrado UNAMAD',
        telefonoEstudiante: estudiante.telefono || 'Sin teléfono',
        diasSolicitados: validated.diasSolicitados,
        notas: validated.notas?.trim() || null,
        estado: EstadoSolicitud.PENDIENTE
      },
      include: {
        libro: {
          select: {
            id: true,
            titulo: true,
            autor: true,
            categoria: true,
            portadaUrl: true,
            ubicacion: true
          }
        }
      }
    });
    realtimeBroker.emitToStaffAndUser(usuarioId, 'solicitudes', 'created', created.id);
    return created;
  }

  /**
   * Estudiante consulta sus propias solicitudes
   */
  async listarMisSolicitudes(usuarioId: number) {
    return prisma.solicitudPrestamo.findMany({
      where: { usuarioId },
      include: {
        libro: {
          select: {
            id: true,
            titulo: true,
            autor: true,
            categoria: true,
            portadaUrl: true,
            ubicacion: true
          }
        }
      },
      orderBy: { fechaSolicitud: 'desc' }
    });
  }

  /**
   * Bibliotecario lista solicitudes generales (Pendientes o Historial)
   */
  async listarSolicitudes(estado?: EstadoSolicitud) {
    const where: any = {};
    if (estado) {
      where.estado = estado;
    }

    return prisma.solicitudPrestamo.findMany({
      where,
      include: {
        libro: {
          select: {
            id: true,
            titulo: true,
            autor: true,
            categoria: true,
            portadaUrl: true,
            ubicacion: true,
            ejemplaresDisponibles: true,
            ejemplaresTotales: true
          }
        },
        usuario: {
          select: {
            id: true,
            codigo: true,
            nombre: true,
            apellido: true,
            carrera: true,
            telefono: true,
            email: true
          }
        }
      },
      orderBy: { fechaSolicitud: 'desc' }
    });
  }

  /**
   * Bibliotecario aprueba la solicitud:
   * 1. Cambia estado a APROBADA
   * 2. Descuenta stock físico disponible del libro
   * 3. Crea automáticamente el préstamo activo en la tabla `prestamos`
   */
  async aprobarSolicitud(solicitudId: number) {
    const solicitud = await prisma.solicitudPrestamo.findUnique({
      where: { id: solicitudId },
      include: { libro: true, usuario: true }
    });

    if (!solicitud) {
      throw new AppError('Solicitud de préstamo no encontrada', 404);
    }

    if (solicitud.estado !== EstadoSolicitud.PENDIENTE) {
      throw new AppError(`La solicitud ya fue procesada anteriormente (Estado: ${solicitud.estado})`, 400);
    }

    if (solicitud.libro.formato === FormatoLibro.DIGITAL) {
      throw new AppError('Este libro es 100% digital y no requiere préstamo físico.', 400);
    }

    const multasPendientes = await prisma.multa.count({
      where: {
        usuarioId: solicitud.usuarioId,
        estado: 'PENDIENTE'
      }
    });
    if (multasPendientes > 0) {
      throw new AppError('No se puede aprobar: el estudiante tiene multas pendientes de pago.', 403);
    }

    const now = new Date();
    const prestamosVencidos = await prisma.prestamo.count({
      where: {
        usuarioId: solicitud.usuarioId,
        OR: [
          { estado: EstadoPrestamo.VENCIDO },
          {
            estado: EstadoPrestamo.ACTIVO,
            fechaDevolucionEstimada: { lt: now }
          }
        ]
      }
    });
    if (prestamosVencidos > 0) {
      throw new AppError('No se puede aprobar: el estudiante tiene préstamos vencidos sin devolver.', 403);
    }

    if (solicitud.libro.ejemplaresDisponibles <= 0) {
      throw new AppError('No hay ejemplares disponibles en estante para aprobar este préstamo', 400);
    }

    const dayMillis = 24 * 60 * 60 * 1000;
    const fechaEstimada = new Date(now.getTime() + solicitud.diasSolicitados * dayMillis);

    // Transacción atómica
    const result = await prisma.$transaction(async (tx) => {
      // 1. Actualizar solicitud de forma condicional evitando doble aprobación
      const solicitudUpdate = await tx.solicitudPrestamo.updateMany({
        where: { id: solicitudId, estado: EstadoSolicitud.PENDIENTE },
        data: {
          estado: EstadoSolicitud.APROBADA,
          fechaRespuesta: now
        }
      });
      if (solicitudUpdate.count === 0) {
        throw new AppError('La solicitud ya fue procesada anteriormente', 400);
      }

      // 2. Decrementar stock físico disponible de forma atómica
      const stockResult = await tx.libro.updateMany({
        where: { id: solicitud.libroId, ejemplaresDisponibles: { gt: 0 } },
        data: { ejemplaresDisponibles: { decrement: 1 } }
      });
      if (stockResult.count === 0) {
        throw new AppError('No hay ejemplares disponibles en estante para aprobar este préstamo', 400);
      }

      const solicitudActualizada = await tx.solicitudPrestamo.findUniqueOrThrow({
        where: { id: solicitudId }
      });

      // 3. Crear el préstamo formal
      const nuevoPrestamo = await tx.prestamo.create({
        data: {
          solicitudId: solicitud.id,
          usuarioId: solicitud.usuarioId,
          libroId: solicitud.libroId,
          nombreLector: `${solicitud.usuario.nombre} ${solicitud.usuario.apellido}`,
          codigoLector: solicitud.usuario.codigo,
          carreraOArea: solicitud.usuario.carrera || 'Pregrado',
          telefonoLector: solicitud.usuario.telefono || 'Sin teléfono',
          fechaPrestamo: now,
          fechaDevolucionEstimada: fechaEstimada,
          estado: EstadoPrestamo.ACTIVO,
          notas: solicitud.notas || 'Préstamo aprobado vía solicitud web/móvil.'
        }
      });

      return {
        solicitud: solicitudActualizada,
        prestamo: nuevoPrestamo
      };
    });
    realtimeBroker.emitStockAndOperational(solicitud.usuarioId, 'solicitud_aprobada', solicitudId);
    return result;
  }

  /**
   * Bibliotecario rechaza la solicitud registrando motivo obligatorio
   */
  async rechazarSolicitud(solicitudId: number, motivoRechazo: string) {
    if (!motivoRechazo || motivoRechazo.trim().length < 3) {
      throw new AppError('El motivo de rechazo es obligatorio para conocimiento del estudiante', 400);
    }

    const solicitud = await prisma.solicitudPrestamo.findUnique({
      where: { id: solicitudId }
    });

    if (!solicitud) {
      throw new AppError('Solicitud de préstamo no encontrada', 404);
    }

    if (solicitud.estado !== EstadoSolicitud.PENDIENTE) {
      throw new AppError(`La solicitud ya fue procesada anteriormente (Estado: ${solicitud.estado})`, 400);
    }

    const updated = await prisma.solicitudPrestamo.update({
      where: { id: solicitudId },
      data: {
        estado: EstadoSolicitud.RECHAZADA,
        fechaRespuesta: new Date(),
        motivoRechazo: motivoRechazo.trim()
      }
    });
    realtimeBroker.emitToStaffAndUser(updated.usuarioId, 'solicitudes', 'rechazada', updated.id);
    return updated;
  }

  /**
   * Estudiante cancela su propia solicitud si aún está pendiente
   */
  async cancelarSolicitud(solicitudId: number, usuarioId: number) {
    const solicitud = await prisma.solicitudPrestamo.findUnique({
      where: { id: solicitudId }
    });

    if (!solicitud) {
      throw new AppError('Solicitud no encontrada', 404);
    }

    if (solicitud.usuarioId !== usuarioId) {
      throw new AppError('No tienes permisos para cancelar esta solicitud', 403);
    }

    if (solicitud.estado !== EstadoSolicitud.PENDIENTE) {
      throw new AppError('Solo se pueden cancelar solicitudes en estado PENDIENTE', 400);
    }

    const updated = await prisma.solicitudPrestamo.update({
      where: { id: solicitudId },
      data: {
        estado: EstadoSolicitud.CANCELADA,
        fechaRespuesta: new Date()
      }
    });
    realtimeBroker.emitToStaffAndUser(usuarioId, 'solicitudes', 'cancelada', updated.id);
    return updated;
  }
}
