import axios from 'axios';

const api = axios.create({
  baseURL: '/api',
  timeout: 10000,
  headers: { 'Content-Type': 'application/json' },
});

// ── Response interceptor: unwrap {code, message, data} ──────────
api.interceptors.response.use(
  (response) => {
    const res = response.data;
    if (res.code !== 0) {
      console.error(`API error: [${res.code}] ${res.message}`);
      return Promise.reject(new Error(res.message || 'Unknown error'));
    }
    return res.data;
  },
  (error) => {
    console.error('API network error:', error);
    return Promise.reject(error);
  }
);

// ── Types ────────────────────────────────────────────────────────

export interface ClientInfo {
  clientId: string;
  host: string;
  port: number;
  hostname: string;
  status: 'ONLINE' | 'OFFLINE' | 'BUSY';
  currentTaskId: string | null;
  registerTime: number;
  lastHeartbeat: number;
}

export interface TaskDef {
  taskId: string;
  name: string;
  config: string;
  targetUrl: string;
  cron: string | null;
  priority: number;
  status: 'PENDING' | 'RUNNING' | 'SUCCESS' | 'FAILED' | 'CANCELLED' | 'TIMEOUT';
  createTime: number;
  updateTime: number;
  assignedClientId: string | null;
}

export interface TaskExecution {
  executionId: string;
  taskId: string;
  clientId: string;
  startTime: number;
  endTime: number;
  status: string;
  result: string | null;
  errorMsg: string | null;
}

export interface CreateTaskReq {
  name: string;
  config: string;
  targetUrl: string;
  cron: string | null;
  priority: number;
}

export interface TaskTemplate {
  id: string;
  name: string;
  description: string;
  defaultName: string;
  targetUrl: string;
  config: string;
  cron: string | null;
  priority: number;
}

export interface Stats {
  onlineCount: number;
  busyCount: number;
  totalTasks: number;
  pendingTasks: number;
  runningTasks: number;
  successCount: number;
  failedCount: number;
}

export interface PaginatedList<T> {
  items: T[];
  total: number;
}

// ── Client API ───────────────────────────────────────────────────

export const getClients = (): Promise<ClientInfo[]> =>
  api.get('/clients');

export const getClient = (clientId: string): Promise<ClientInfo> =>
  api.get(`/clients/${clientId}`);

export const stopClient = (clientId: string): Promise<void> =>
  api.post(`/clients/${clientId}/stop`);

// ── Task API ─────────────────────────────────────────────────────

export const getTasks = (params?: {
  status?: string;
  page?: number;
  size?: number;
}): Promise<PaginatedList<TaskDef>> =>
  api.get('/tasks', { params });

export const createTask = (data: CreateTaskReq): Promise<TaskDef> =>
  api.post('/tasks', data);

export const getTaskTemplates = (): Promise<TaskTemplate[]> =>
  api.get('/task-templates');

export const startTask = (taskId: string): Promise<void> =>
  api.post(`/tasks/${taskId}/start`);

export const stopTask = (taskId: string): Promise<void> =>
  api.post(`/tasks/${taskId}/stop`);

export const getTaskLogs = (taskId: string): Promise<TaskExecution[]> =>
  api.get(`/tasks/${taskId}/logs`);

export const getStats = (): Promise<Stats> =>
  api.get('/stats');

export default api;
