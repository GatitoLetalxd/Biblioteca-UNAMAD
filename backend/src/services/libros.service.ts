import { prisma } from '../config/prisma';
import { FormatoLibro } from '@prisma/client';
import { AppError } from '../middlewares/error.middleware';
import { realtimeBroker } from '../utils/realtime';
import { z } from 'zod';

export const libroFiltrosSchema = z.object({
  search: z.string().optional(),
  categoria: z.string().optional(),
  formato: z.enum([FormatoLibro.FISICO, FormatoLibro.DIGITAL, FormatoLibro.HIBRIDO]).optional(),
  soloDisponibles: z.enum(['true', 'false']).optional(),
  page: z.coerce.number().int().min(1).default(1),
  limit: z.coerce.number().int().min(1).max(200).default(20)
});

export type LibroFiltrosDTO = z.infer<typeof libroFiltrosSchema>;

export const crearLibroManualSchema = z.object({
  titulo: z.string().min(2, 'El título es obligatorio'),
  autor: z.string().min(2, 'El autor es obligatorio'),
  categoria: z.string().min(2, 'La categoría académica es obligatoria'),
  isbn: z.string().min(3, 'El ISBN o código bibliográfico es obligatorio'),
  formato: z.enum([FormatoLibro.FISICO, FormatoLibro.DIGITAL, FormatoLibro.HIBRIDO]).default(FormatoLibro.FISICO),
  ejemplaresTotales: z.coerce.number().int().min(1).default(1),
  ejemplaresDisponibles: z.coerce.number().int().min(0).optional(),
  ubicacion: z.string().default('Estante General UNAMAD'),
  archivoUrl: z.string().optional(),
  archivoNombre: z.string().optional(),
  sha256: z.string().optional(),
  tamanoMb: z.coerce.number().optional(),
  portadaUrl: z.string().optional(),
  resumen: z.string().optional(),
  year: z.string().optional()
});

export type CrearLibroManualDTO = z.infer<typeof crearLibroManualSchema>;

export const registrarLibroArchivoSchema = z.object({
  titulo: z.string().min(2, 'El título es obligatorio'),
  autor: z.string().min(2, 'El autor es obligatorio'),
  categoria: z.string().min(2, 'La categoría académica es obligatoria'),
  isbn: z.string().min(3, 'El ISBN o código bibliográfico es obligatorio'),
  formato: z.enum([FormatoLibro.FISICO, FormatoLibro.DIGITAL, FormatoLibro.HIBRIDO]).optional(),
  ejemplaresTotales: z.coerce.number().int().min(1).optional(),
  ubicacion: z.string().optional(),
  resumen: z.string().optional(),
  year: z.string().optional()
});

export const actualizarLibroSchema = crearLibroManualSchema.partial();

export class LibrosService {
  /**
   * Catálogo con búsqueda textual, filtros por categoría/formato y paginación
   */
  async listarLibros(filtros: unknown) {
    const parsed = libroFiltrosSchema.parse(filtros);
    const { search, categoria, formato, soloDisponibles, page, limit } = parsed;
    const skip = (page - 1) * limit;

    const conditions: any[] = [];

    if (search && search.trim().length > 0) {
      const q = search.trim();
      conditions.push({
        OR: [
          { titulo: { contains: q, mode: 'insensitive' } },
          { autor: { contains: q, mode: 'insensitive' } },
          { categoria: { contains: q, mode: 'insensitive' } },
          { isbn: { contains: q, mode: 'insensitive' } }
        ]
      });
    }

    if (categoria && categoria.trim().length > 0) {
      conditions.push({
        categoria: { equals: categoria.trim(), mode: 'insensitive' }
      });
    }

    if (formato) {
      conditions.push({ formato });
    }

    if (soloDisponibles === 'true') {
      conditions.push({
        OR: [
          { formato: FormatoLibro.DIGITAL },
          { ejemplaresDisponibles: { gt: 0 } }
        ]
      });
    }

    const where = conditions.length > 0 ? { AND: conditions } : {};

    const [total, libros] = await Promise.all([
      prisma.libro.count({ where }),
      prisma.libro.findMany({
        where,
        skip,
        take: limit,
        orderBy: { id: 'asc' }
      })
    ]);

    return {
      total,
      pagina: page,
      limite: limit,
      totalPaginas: Math.ceil(total / limit),
      libros
    };
  }

  /**
   * Obtener detalle completo de un libro por su ID
   */
  async obtenerPorId(id: number) {
    const libro = await prisma.libro.findUnique({
      where: { id },
      include: {
        prestamos: {
          where: { estado: { in: ['ACTIVO', 'VENCIDO'] } },
          select: {
            id: true,
            nombreLector: true,
            codigoLector: true,
            carreraOArea: true,
            fechaDevolucionEstimada: true,
            estado: true
          }
        }
      }
    });

    if (!libro) {
      throw new AppError('Libro no encontrado en el acervo bibliográfico', 404);
    }

    return libro;
  }

  /**
   * Registrar libro con archivo PDF referenciado y metadatos
   */
  async registrarLibroConArchivo(
    datos: unknown,
    archivo: {
      filename: string;
      sha256: string;
      tamanoMb: number;
    }
  ) {
    const parsed = registrarLibroArchivoSchema.parse(datos);

    const isbnExiste = await prisma.libro.findUnique({
      where: { isbn: parsed.isbn.trim() }
    });
    if (isbnExiste) {
      throw new AppError('El ISBN o código de libro ya existe en el catálogo', 409);
    }

    const formato = parsed.formato || FormatoLibro.DIGITAL;
    const ejemplaresTotales = parsed.ejemplaresTotales ?? 1;

    const created = await prisma.libro.create({
      data: {
        titulo: parsed.titulo.trim(),
        autor: parsed.autor.trim(),
        categoria: parsed.categoria.trim(),
        isbn: parsed.isbn.trim(),
        formato,
        ejemplaresTotales,
        ejemplaresDisponibles: ejemplaresTotales,
        ubicacion: parsed.ubicacion?.trim() || 'Repositorio Digital UNAMAD',
        archivoUrl: `/storage/libros/${archivo.filename}`,
        archivoNombre: archivo.filename,
        sha256: archivo.sha256,
        tamanoMb: archivo.tamanoMb,
        resumen: parsed.resumen?.trim() || 'Recurso bibliográfico digital.',
        year: parsed.year?.trim() || '2024'
      }
    });
    realtimeBroker.emitToAll('libros', 'created', created.id);
    return created;
  }

  /**
   * Crear libro manual (para libros físicos)
   */
  async crearLibroManual(dto: CrearLibroManualDTO) {
    const validated = crearLibroManualSchema.parse(dto);
    const disponibles = validated.ejemplaresDisponibles ?? validated.ejemplaresTotales;

    if (disponibles > validated.ejemplaresTotales) {
      throw new AppError('Los ejemplares disponibles no pueden superar a los ejemplares totales', 400);
    }

    const isbnExiste = await prisma.libro.findUnique({
      where: { isbn: validated.isbn.trim() }
    });
    if (isbnExiste) {
      throw new AppError('El ISBN ya existe en el catálogo', 409);
    }

    const archivoUrl = validated.archivoUrl?.trim() || '';
    const archivoNombre = validated.archivoNombre?.trim() || '';

    const created = await prisma.libro.create({
      data: {
        titulo: validated.titulo.trim(),
        autor: validated.autor.trim(),
        categoria: validated.categoria.trim(),
        isbn: validated.isbn.trim(),
        formato: validated.formato,
        ejemplaresTotales: validated.ejemplaresTotales,
        ejemplaresDisponibles: disponibles,
        ubicacion: validated.ubicacion.trim(),
        archivoUrl,
        archivoNombre,
        sha256: validated.sha256 || '0000000000000000000000000000000000000000000000000000000000000000',
        tamanoMb: validated.tamanoMb || 0,
        portadaUrl: validated.portadaUrl,
        resumen: validated.resumen,
        year: validated.year || '2024'
      }
    });
    realtimeBroker.emitToAll('libros', 'created', created.id);
    return created;
  }

  /**
   * Modificar datos o inventario de un libro existente
   */
  async actualizarLibro(id: number, rawDatos: unknown) {
    const libro = await prisma.libro.findUnique({ where: { id } });
    if (!libro) {
      throw new AppError('Libro no encontrado', 404);
    }

    const datos = actualizarLibroSchema.parse(rawDatos);
    const nuevoTotal = datos.ejemplaresTotales ?? libro.ejemplaresTotales;
    const nuevoDisponible = datos.ejemplaresDisponibles ?? libro.ejemplaresDisponibles;

    if (nuevoDisponible > nuevoTotal) {
      throw new AppError('Los ejemplares disponibles no pueden superar a los ejemplares totales', 400);
    }

    const nuevoIsbn = datos.isbn?.trim();
    if (nuevoIsbn && nuevoIsbn !== libro.isbn) {
      const isbnDuplicado = await prisma.libro.findUnique({ where: { isbn: nuevoIsbn } });
      if (isbnDuplicado) {
        throw new AppError('El ISBN ya pertenece a otro libro en el catálogo', 409);
      }
    }

    const updated = await prisma.libro.update({
      where: { id },
      data: {
        titulo: datos.titulo?.trim(),
        autor: datos.autor?.trim(),
        categoria: datos.categoria?.trim(),
        isbn: nuevoIsbn,
        formato: datos.formato,
        ejemplaresTotales: datos.ejemplaresTotales,
        ejemplaresDisponibles: datos.ejemplaresDisponibles,
        ubicacion: datos.ubicacion?.trim(),
        archivoUrl: datos.archivoUrl?.trim(),
        archivoNombre: datos.archivoNombre?.trim(),
        sha256: datos.sha256?.trim(),
        tamanoMb: datos.tamanoMb,
        portadaUrl: datos.portadaUrl?.trim(),
        resumen: datos.resumen?.trim(),
        year: datos.year?.trim()
      }
    });
    realtimeBroker.emitToAll('libros', 'updated', updated.id);
    return updated;
  }

  /**
   * Eliminar un libro del acervo bibliográfico
   */
  async eliminarLibro(id: number) {
    const libro = await prisma.libro.findUnique({ where: { id } });
    if (!libro) {
      throw new AppError('Libro no encontrado', 404);
    }

    // Verificar si tiene préstamos activos
    const prestamosActivos = await prisma.prestamo.count({
      where: { libroId: id, estado: { in: ['ACTIVO', 'VENCIDO'] } }
    });

    if (prestamosActivos > 0) {
      throw new AppError('No se puede eliminar el libro: Existen ejemplares físicos prestados a estudiantes actualmente', 400);
    }

    const deleted = await prisma.libro.delete({ where: { id } });
    realtimeBroker.emitToAll('libros', 'deleted', deleted.id);
    return deleted;
  }

  /**
   * Listar todas las categorías disponibles en el acervo
   */
  async obtenerCategorias() {
    const categorias = await prisma.libro.findMany({
      select: { categoria: true },
      distinct: ['categoria'],
      orderBy: { categoria: 'asc' }
    });
    return categorias.map((c) => c.categoria);
  }
}
