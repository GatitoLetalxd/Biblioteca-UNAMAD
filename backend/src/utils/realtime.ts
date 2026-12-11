import { Request, Response } from 'express';
import { RolUsuario } from '@prisma/client';

export type RealtimeScope = 'libros' | 'solicitudes' | 'prestamos' | 'multas' | 'all';

export interface RealtimeEventPayload {
  scope: RealtimeScope;
  action: string;
  entityId?: number;
  timestamp: string;
}

interface SseClient {
  id: number;
  res: Response;
  userId: number;
  rol: RolUsuario;
  heartbeat: NodeJS.Timeout;
}

export class RealtimeBroker {
  private readonly clients = new Map<number, SseClient>();
  private nextClientId = 1;
  private static readonly HEARTBEAT_INTERVAL_MS = 25_000;

  private isStaff(rol: RolUsuario): boolean {
    return rol === RolUsuario.ADMIN || rol === RolUsuario.BIBLIOTECARIO;
  }

  private safeWrite(client: SseClient, chunk: string): void {
    if (client.res.writableEnded || client.res.destroyed) {
      this.removeClient(client.id);
      return;
    }
    try {
      client.res.write(chunk);
    } catch {
      this.removeClient(client.id);
    }
  }

  private removeClient(clientId: number): void {
    const client = this.clients.get(clientId);
    if (!client) return;
    clearInterval(client.heartbeat);
    this.clients.delete(clientId);
  }

  private sendSync(client: SseClient, payload: RealtimeEventPayload): void {
    this.safeWrite(client, `event: sync\ndata: ${JSON.stringify(payload)}\n\n`);
  }

  /**
   * Registra una conexión SSE autenticada y envía heartbeat periódico para Nginx/proxies.
   */
  addClient(req: Request, res: Response): void {
    const user = req.user;
    if (!user) {
      res.status(401).json({
        success: false,
        message: 'Acceso no autorizado: Token Bearer requerido'
      });
      return;
    }

    res.setHeader('Content-Type', 'text/event-stream; charset=utf-8');
    res.setHeader('Cache-Control', 'no-cache, no-transform');
    res.setHeader('Connection', 'keep-alive');
    res.setHeader('X-Accel-Buffering', 'no');
    res.status(200);
    if (typeof res.flushHeaders === 'function') {
      res.flushHeaders();
    }

    const clientId = this.nextClientId++;
    const heartbeat = setInterval(() => {
      const active = this.clients.get(clientId);
      if (active) {
        this.safeWrite(active, `: ping\n\n`);
      }
    }, RealtimeBroker.HEARTBEAT_INTERVAL_MS);

    const client: SseClient = {
      id: clientId,
      res,
      userId: user.id,
      rol: user.rol,
      heartbeat
    };
    this.clients.set(clientId, client);

    this.safeWrite(client, 'retry: 3000\n');
    this.safeWrite(
      client,
      `event: connected\ndata: ${JSON.stringify({
        status: 'connected',
        timestamp: new Date().toISOString()
      })}\n\n`
    );

    const onClose = () => this.removeClient(clientId);
    req.on('close', onClose);
    res.on('close', onClose);
  }

  emitToAll(scope: RealtimeScope, action: string, entityId?: number): void {
    const payload: RealtimeEventPayload = {
      scope,
      action,
      entityId,
      timestamp: new Date().toISOString()
    };
    for (const client of Array.from(this.clients.values())) {
      this.sendSync(client, payload);
    }
  }

  emitToStaffAndUser(targetUserId: number, scope: RealtimeScope, action: string, entityId?: number): void {
    const payload: RealtimeEventPayload = {
      scope,
      action,
      entityId,
      timestamp: new Date().toISOString()
    };
    for (const client of Array.from(this.clients.values())) {
      if (this.isStaff(client.rol) || client.userId === targetUserId) {
        this.sendSync(client, payload);
      }
    }
  }

  emitStockAndOperational(targetUserId: number, action: string, entityId?: number): void {
    const timestamp = new Date().toISOString();
    const staffAndOwnerPayload: RealtimeEventPayload = {
      scope: 'all',
      action,
      entityId,
      timestamp
    };
    const publicCatalogPayload: RealtimeEventPayload = {
      scope: 'libros',
      action,
      entityId,
      timestamp
    };
    for (const client of Array.from(this.clients.values())) {
      if (this.isStaff(client.rol) || client.userId === targetUserId) {
        this.sendSync(client, staffAndOwnerPayload);
      } else {
        this.sendSync(client, publicCatalogPayload);
      }
    }
  }

  getClientCount(): number {
    return this.clients.size;
  }

  closeAll(): void {
    for (const client of Array.from(this.clients.values())) {
      clearInterval(client.heartbeat);
      try {
        if (!client.res.writableEnded) {
          client.res.end();
        }
      } catch {
        // Ignore socket teardown errors during shutdown
      }
    }
    this.clients.clear();
  }
}

export const realtimeBroker = new RealtimeBroker();
