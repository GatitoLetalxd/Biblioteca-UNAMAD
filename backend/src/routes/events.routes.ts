import { Router } from 'express';
import { authMiddleware } from '../middlewares/auth.middleware';
import { realtimeBroker } from '../utils/realtime';

const router = Router();

// Canal Server-Sent Events (SSE) para sincronización en tiempo real autenticada por JWT
router.get('/', authMiddleware, (req, res) => {
  realtimeBroker.addClient(req, res);
});

export default router;
